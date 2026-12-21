package com.example.adb

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import com.example.bridge.NativeTelemetryBridge
import com.example.model.CpuFocusMode
import com.example.model.GameBoostPreset
import com.example.model.GameItem
import com.example.model.LauncherPreferences
import com.example.service.LaunchOutcome
import com.example.service.LauncherService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LaunchPhaseId(val stepNumber: Int, val title: String) {
    SNAPSHOT(1, "Save Snapshot"),
    FREE_RAM(2, "Free RAM"),
    STOP_BG_TASKS(3, "Stop Background Tasks"),
    FOCUS_HELPERS(4, "Apply Focus Helpers"),
    LAUNCH_AND_PAUSE(5, "Launch & Pause Engine"),
}

enum class LaunchPhaseStatus {
    PENDING,
    RUNNING,
    DONE,
    FALLBACK,
    SKIPPED,
    FAILED,
}

@Immutable
data class LaunchPhaseState(
    val id: LaunchPhaseId,
    val status: LaunchPhaseStatus = LaunchPhaseStatus.PENDING,
    val detail: String = "Queued",
)

@Immutable
data class LaunchOverlayState(
    val game: GameItem,
    val phases: List<LaunchPhaseState> = defaultLaunchPhases(),
    val progress: Float = 0f,
    val freedCacheMb: Float = 0f,
    val ramFreedMb: Int = 0,
    val stoppedCount: Int = 0,
    val isComplete: Boolean = false,
    val isCancelled: Boolean = false,
    val statusHeadline: String = "Preparing focus pipeline…",
    val outcomeNote: String? = null,
    val driverBadge: String = "OpenGL ES",
    val canAbort: Boolean = true,
) {
    companion object {
        fun defaultLaunchPhases(): List<LaunchPhaseState> = LaunchPhaseId.entries.map {
            LaunchPhaseState(id = it, status = LaunchPhaseStatus.PENDING, detail = "Queued")
        }
    }
}

/**
 * Low-overhead, cancellable 5-step launch focus pipeline runner for xCHAMi GameSpace.
 * Equivalent to `LaunchFocusRunner` — handles:
 *  1. Snapshot save (scales, resolution, orientation, sync, profile)
 *  2. Safe launcher-only RAM/cache trim
 *  3. Guarded whitelisted ADB/AIDL `am force-stop` (with clear fallback if disconnected/dry-run)
 *  4. Focus helpers (DND check, brightness/timeout, GameManager hint, refresh rate & GPU driver badge)
 *  5. Launch intent + zero-overhead pause cleanup
 *
 * Strictly safe on unrooted Android: no fake overclocking, no `pm uninstall`, timeout-guarded.
 */
class LaunchFocusRunner(
    private val service: LauncherService,
    private val bridge: NativeTelemetryBridge,
    private val adbEngine: AdbEngineController,
    private val saveSessionSnapshot: (FocusSessionSnapshot?) -> Unit,
) {
    private val clockFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    data class PipelineCallbacks(
        val onStateUpdate: (LaunchOverlayState) -> Unit,
        val onSnapshotCreated: (ramBeforeMb: Int, tempBeforeC: Float) -> Unit,
        val onBeforeLaunchPause: (BoostReport) -> Unit,
        val onOutcome: (LaunchOutcome, BoostReport) -> Unit,
    )

    suspend fun runPipeline(
        game: GameItem,
        prefs: LauncherPreferences,
        lastPingMs: Int?,
        lastJitterMs: Int?,
        lastLagSpike: Boolean,
        hardwareProfile: GameHardwareProfile? = null,
        skipToLaunch: () -> Boolean,
        callbacks: PipelineCallbacks,
    ) {
        val drivers = bridge.readDriverInfo()
        val driverBadge = "${drivers.driverFamily} • ${drivers.vulkanLabel}"
        var current = LaunchOverlayState(
            game = game,
            driverBadge = driverBadge,
            statusHeadline = "Initializing ${game.title}…",
        )
        fun emit(next: LaunchOverlayState) {
            current = next
            callbacks.onStateUpdate(next)
        }
        fun updatePhase(id: LaunchPhaseId, status: LaunchPhaseStatus, detail: String, progress: Float, headline: String = current.statusHeadline) {
            val nextPhases = current.phases.map { if (it.id == id) it.copy(status = status, detail = detail) else it }
            emit(current.copy(phases = nextPhases, progress = progress, statusHeadline = headline))
        }

        val stepDelayMs = if (prefs.isLiteGlassMode) 110L else 220L
        val beforeSnap = bridge.readSnapshot(lastPingMs, false, lastJitterMs, lastLagSpike)
        val lowBatteryGuard = beforeSnap.batteryPercent < 15 && !beforeSnap.isCharging
        val ramBeforeMb = (beforeSnap.ramUsedGb * 1024f).toInt()
        val tempBefore = beforeSnap.temperatureCelsius
        var cacheFreedMb = 0f
        var stoppedCount = 0

        emit(current)

        try {
            // PHASE 1: Save Snapshot
            updatePhase(LaunchPhaseId.SNAPSHOT, LaunchPhaseStatus.RUNNING, "Capturing system scales & profile…", 0.12f, "Saving rollback snapshot…")
            val snapSaved = withTimeoutOrNull(2500L) {
                val origScales = adbEngine.state.value.originalScalesSnapshot ?: adbEngine.readSystemAnimationScales()
                saveSessionSnapshot(
                    FocusSessionSnapshot(
                        activeForPackage = game.packageName,
                        savedAtUptimeMillis = SystemClock.elapsedRealtime(),
                        originalScales = origScales,
                        originalResolution = adbEngine.state.value.currentResolution,
                        originalOrientation = prefs.orientationLock,
                        preBoostRamUsedMb = ramBeforeMb,
                        preBoostTempC = tempBefore,
                        originalSyncEnabled = beforeSnap.autoSyncEnabled,
                        originalDensityDpi = adbEngine.state.value.originalDensityDpi,
                        originalNetPolicyRestricted = adbEngine.state.value.netPolicyIsolateEnabled,
                        originalDriverPipeline = adbEngine.state.value.currentDriverPipeline,
                        originalDownscaleApplied = (hardwareProfile?.downscale ?: GameDownscalePreset.NATIVE) != GameDownscalePreset.NATIVE,
                        originalCpuFocusModeId = prefs.cpuFocusMode.id,
                        originalPreferredHz = prefs.preferredRefreshRateHz,
                    ),
                )
                callbacks.onSnapshotCreated(ramBeforeMb, tempBefore)
                true
            } ?: false
            updatePhase(
                LaunchPhaseId.SNAPSHOT,
                if (snapSaved) LaunchPhaseStatus.DONE else LaunchPhaseStatus.FALLBACK,
                if (snapSaved) "Saved • ${game.boostPreset.label} • Cap ${game.thermalCeilingC}°C" else "Timed out — defaults protected",
                0.24f,
            )
            if (!skipToLaunch()) delay(stepDelayMs)

            // PHASE 2: Pre-Launch Texture / Buffer Flush Queue & Free RAM
            if (skipToLaunch()) {
                updatePhase(LaunchPhaseId.FREE_RAM, LaunchPhaseStatus.SKIPPED, "Skipped by Launch Now", 0.40f)
            } else {
                updatePhase(
                    LaunchPhaseId.FREE_RAM,
                    LaunchPhaseStatus.RUNNING,
                    if (prefs.preserveShaderCache) "Trimming temp buffers (shader cache locked)…" else "Flushing texture cache & temp buffers…",
                    0.34f,
                    "Flushing launcher buffers…",
                )
                cacheFreedMb = withTimeoutOrNull(3000L) { service.trimMemoryCaches(prefs.preserveShaderCache) } ?: 0f
                val midSnap = bridge.readSnapshot(lastPingMs, false, lastJitterMs, lastLagSpike)
                val midRamMb = (midSnap.ramUsedGb * 1024f).toInt()
                val sysFreed = (ramBeforeMb - midRamMb).coerceAtLeast(0)
                current = current.copy(freedCacheMb = cacheFreedMb, ramFreedMb = sysFreed)
                updatePhase(
                    LaunchPhaseId.FREE_RAM,
                    LaunchPhaseStatus.DONE,
                    String.format(
                        Locale.US,
                        "Flushed %.1f MB • %d MB RAM Δ%s",
                        cacheFreedMb,
                        sysFreed,
                        if (prefs.preserveShaderCache) " • Shaders kept" else "",
                    ),
                    0.46f,
                )
                if (!skipToLaunch()) delay(stepDelayMs)
            }

            // PHASE 3: Stop Background Tasks (with Low-Battery <15% Safe-Skip Guard)
            if (skipToLaunch()) {
                updatePhase(LaunchPhaseId.STOP_BG_TASKS, LaunchPhaseStatus.SKIPPED, "Skipped by Launch Now", 0.62f)
            } else if (lowBatteryGuard) {
                updatePhase(
                    LaunchPhaseId.STOP_BG_TASKS,
                    LaunchPhaseStatus.FALLBACK,
                    "Low battery (<15%) safe-skip active",
                    0.66f,
                )
                if (!skipToLaunch()) delay(stepDelayMs)
            } else {
                val selectedCount = adbEngine.state.value.selectedPackagesToStop.size
                val adbMode = adbEngine.state.value.mode
                val dryRun = adbEngine.state.value.dryRunMode
                updatePhase(LaunchPhaseId.STOP_BG_TASKS, LaunchPhaseStatus.RUNNING, "Checking whitelist & safety guard…", 0.56f, "Quieting background tasks…")
                if (selectedCount == 0) {
                    updatePhase(
                        LaunchPhaseId.STOP_BG_TASKS,
                        LaunchPhaseStatus.FALLBACK,
                        "No background apps whitelisted",
                        0.66f,
                    )
                } else {
                    stoppedCount = withTimeoutOrNull(4000L) { adbEngine.stopSelectedApps() } ?: 0
                    current = current.copy(stoppedCount = stoppedCount)
                    val isFallback = dryRun || adbMode != AdbConnectionMode.BOUND_REAL
                    updatePhase(
                        LaunchPhaseId.STOP_BG_TASKS,
                        if (isFallback) LaunchPhaseStatus.FALLBACK else LaunchPhaseStatus.DONE,
                        when {
                            dryRun -> "Dry-run preview: $stoppedCount app(s) checked"
                            adbMode != AdbConnectionMode.BOUND_REAL -> "ADB unbound — previewed $stoppedCount app(s)"
                            else -> "Force-stopped $stoppedCount non-critical app(s)"
                        },
                        0.66f,
                    )
                }
                if (!skipToLaunch()) delay(stepDelayMs)
            }

            // PHASE 4: Apply Focus Helpers
            if (skipToLaunch()) {
                updatePhase(LaunchPhaseId.FOCUS_HELPERS, LaunchPhaseStatus.SKIPPED, "Skipped by Launch Now", 0.82f)
            } else {
                updatePhase(LaunchPhaseId.FOCUS_HELPERS, LaunchPhaseStatus.RUNNING, "Staging scales, DND & GameManager hint…", 0.76f, "Applying focus helpers…")
                val thermalStepdownHit = prefs.thermalStepdownEnabled && tempBefore >= prefs.thermalStepdownTargetC.toFloat()
                withTimeoutOrNull(3500L) {
                    if (!lowBatteryGuard) {
                        val targetScales = hardwareProfile?.animScales ?: when (game.boostPreset) {
                            GameBoostPreset.MAX_FOCUS -> AnimationScales(0f, 0f, 0f)
                            GameBoostPreset.BALANCED -> AnimationScales(0.5f, 0.5f, 0.5f)
                            GameBoostPreset.BATTERY -> null
                        }
                        targetScales?.let { adbEngine.applyAnimationScales(it) }
                    }
                    val gmMode = when {
                        lowBatteryGuard || prefs.cpuFocusMode == CpuFocusMode.ECO -> "battery"
                        thermalStepdownHit -> if (tempBefore >= 42f) "battery" else "standard"
                        hardwareProfile != null -> hardwareProfile.gameMode.id
                        game.boostPreset == GameBoostPreset.MAX_FOCUS -> "performance"
                        game.boostPreset == GameBoostPreset.BATTERY -> "battery"
                        else -> "standard"
                    }
                    adbEngine.syncOsGameMode(game.packageName, gmMode)
                    if (!lowBatteryGuard && hardwareProfile != null) {
                        if (hardwareProfile.downscale != GameDownscalePreset.NATIVE) {
                            adbEngine.applyGameDownscale(game.packageName, hardwareProfile.downscale)
                        }
                        if (hardwareProfile.driver != GraphicsDriverPipeline.DEFAULT) {
                            adbEngine.applyDriverPipeline(game.packageName, hardwareProfile.driver)
                        }
                    }
                    if (prefs.audioFocusDuckEnabled) {
                        bridge.requestAudioFocusDuck(true)
                    }
                }
                val contentionIssues = buildList {
                    if (beforeSnap.autoSyncEnabled) add("Sync ON")
                    if (beforeSnap.activeAccessibilityCount > 0) add("${beforeSnap.activeAccessibilityCount} a11y")
                    if (!beforeSnap.batteryOptIgnored) add("Doze active")
                    if (beforeSnap.isChargingHeatRisk) add("Charge+Heat")
                }
                val contentionNote = if (contentionIssues.isEmpty()) "Contention: Clear" else contentionIssues.joinToString("/")
                val stepdownTag = if (thermalStepdownHit) " • Stepdown ${prefs.thermalStepdownTargetC}°C" else ""
                val dndNote = if (beforeSnap.isDndActive) "DND On" else "DND Off"
                val hzNote = prefs.preferredRefreshRateHz?.let { "${it}Hz" } ?: "${beforeSnap.refreshRateHz}Hz"
                updatePhase(
                    LaunchPhaseId.FOCUS_HELPERS,
                    if (lowBatteryGuard || thermalStepdownHit || contentionIssues.isNotEmpty()) LaunchPhaseStatus.FALLBACK else LaunchPhaseStatus.DONE,
                    when {
                        lowBatteryGuard -> "Battery (<15%) • $dndNote • $contentionNote"
                        else -> "$dndNote • $hzNote • $contentionNote$stepdownTag"
                    },
                    0.86f,
                )
                if (!skipToLaunch()) delay(stepDelayMs)
            }

            // PHASE 5: Launch & Zero-Overhead Pause
            val afterSnap = bridge.readSnapshot(lastPingMs, false, lastJitterMs, lastLagSpike)
            val ramAfterMb = (afterSnap.ramUsedGb * 1024f).toInt()
            val report = BoostReport(
                timestampLabel = clockFmt.format(Date()),
                ramBeforeMb = ramBeforeMb,
                ramAfterMb = ramAfterMb,
                ramFreedMb = (ramBeforeMb - ramAfterMb).coerceAtLeast(0),
                stoppedAppsCount = stoppedCount,
                heapTrimmedMb = cacheFreedMb,
                pingAvgMs = lastPingMs,
                jitterMs = lastJitterMs,
                tempBeforeC = tempBefore,
                tempAfterC = afterSnap.temperatureCelsius,
                animationSummary = adbEngine.state.value.currentScales.summary(),
                resolutionLabel = adbEngine.state.value.currentResolution.label,
                isDryRun = adbEngine.state.value.dryRunMode,
            )

            emit(current.copy(canAbort = false))
            updatePhase(LaunchPhaseId.LAUNCH_AND_PAUSE, LaunchPhaseStatus.RUNNING, "Firing intent & pausing engine…", 0.96f, "Launching ${game.title}…")
            callbacks.onBeforeLaunchPause(report)
            adbEngine.stopDaemon(silent = true)

            val outcome = service.launchApp(game)
            val outcomeDetail = when (outcome) {
                is LaunchOutcome.Launched -> "Intent fired • engine paused cleanly"
                is LaunchOutcome.DemoSimulated -> "Preview fallback (app not installed)"
                is LaunchOutcome.Failed -> "Could not launch package"
            }
            updatePhase(
                LaunchPhaseId.LAUNCH_AND_PAUSE,
                when (outcome) {
                    is LaunchOutcome.Launched -> LaunchPhaseStatus.DONE
                    is LaunchOutcome.DemoSimulated -> LaunchPhaseStatus.FALLBACK
                    is LaunchOutcome.Failed -> LaunchPhaseStatus.FAILED
                },
                outcomeDetail,
                1f,
                when (outcome) {
                    is LaunchOutcome.Launched -> "In Game — Engine Paused"
                    is LaunchOutcome.DemoSimulated -> "Focus Ready (Demo Preview)"
                    is LaunchOutcome.Failed -> "Launch Failed"
                },
            )
            emit(current.copy(isComplete = true, outcomeNote = outcomeDetail))
            callbacks.onOutcome(outcome, report)
        } catch (ce: CancellationException) {
            emit(
                current.copy(
                    isCancelled = true,
                    canAbort = false,
                    statusHeadline = "Launch cancelled — restoring defaults…",
                ),
            )
            throw ce
        }
    }
}
