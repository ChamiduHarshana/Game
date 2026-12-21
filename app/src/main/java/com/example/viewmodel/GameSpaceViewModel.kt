package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.view.View
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.adb.AdbEngineController
import com.example.adb.AnimationScales
import com.example.adb.BoostReport
import com.example.adb.FocusSessionSnapshot
import com.example.adb.GameDownscalePreset
import com.example.adb.GameHardwareProfile
import com.example.adb.GraphicsDriverPipeline
import com.example.adb.LaunchFocusRunner
import com.example.adb.OrientationLock
import com.example.adb.PostSessionSummary
import com.example.adb.ResolutionPreset
import com.example.adb.StutterMarker
import com.example.bridge.NativeTelemetryBridge
import com.example.bridge.TelemetryWorker
import org.json.JSONArray
import org.json.JSONObject
import com.example.model.CpuFocusMode
import com.example.model.GameBoostPreset
import com.example.model.GameItem
import com.example.model.GameSensitivityPreset
import com.example.model.GameSpaceUiState
import com.example.model.LauncherPreferences
import com.example.model.LibraryFilter
import com.example.model.LibraryViewMode
import com.example.model.NavTab
import com.example.model.RamOptimizeResult
import com.example.service.GameShadeBus
import com.example.service.GameShadeService
import com.example.service.LaunchOutcome
import com.example.service.LauncherService
import com.example.service.LauncherStorage
import com.example.service.ShadeAction
import com.example.ui.theme.NeonThemeId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GameSpaceViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = LauncherStorage(application)
    private val service = LauncherService(application)
    private val bridge = NativeTelemetryBridge(application)
    val adbEngine = AdbEngineController(
        context = application,
        loadSavedSnapshot = { storage.loadAnimationSnapshot() },
        saveSnapshot = { storage.saveAnimationSnapshot(it) },
    )
    val macroController = com.example.macro.PracticeMacroController(application)
    private val launchRunner = LaunchFocusRunner(
        service = service,
        bridge = bridge,
        adbEngine = adbEngine,
        saveSessionSnapshot = { storage.saveFocusSessionSnapshot(it) },
    )
    private var launchJob: Job? = null
    @Volatile
    private var skipLaunchPipeline: Boolean = false

    private var selectedPackages = storage.loadSelectedPackages().toMutableSet()
    private var favoritePackages = storage.loadFavoritePackages().toMutableSet()
    private var hiddenPackages = storage.loadHiddenPackages().toMutableSet()
    private var gamePresets = storage.loadGamePresets().toMutableMap()
    private var gameThermalCeilings = storage.loadGameThermalCeilings().toMutableMap()
    private var customCoverPaths = storage.loadCustomCovers().toMutableMap()
    private var sensitivityPresets = storage.loadSensitivityPresets().toMutableMap()
    private var hardwareProfiles = storage.loadHardwareProfiles().toMutableMap()
    private var recentRamDeltas = storage.loadRecentRamDeltas().toMutableList()
    private val telemetryWorker = TelemetryWorker(bridge) { snap, display ->
        if (!_uiState.value.isPausedForGame) {
            val capC = _uiState.value.preferences.thermalCapCelsius.toFloat()
            if (snap.temperatureCelsius > sessionPeakTempC) sessionPeakTempC = snap.temperatureCelsius
            if (snap.temperatureCelsius >= capC) {
                sessionThermalCapHit = true
                recordStutterMarker("Temp Spike", String.format(Locale.US, "%.1f°C", snap.temperatureCelsius))
            }
            _uiState.update {
                it.copy(
                    telemetry = snap,
                    displayProfile = display,
                    stutterMarkers = sessionStutterMarkers.toList(),
                    currentClockText = clockFmt.format(Date()),
                )
            }
        }
    }
    private val clockFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var cooldownJob: Job? = null
    private var lastPingMs: Int? = null
    private var lastJitterMs: Int? = null
    private var lastLagSpike: Boolean = false
    private var isPinging = false
    private var sessionPeakTempC: Float = 0f
    private var sessionMaxPingMs: Int? = null
    private var sessionLagSpikes: Int = 0
    private var sessionThermalCapHit: Boolean = false
    private var lastObservedNetworkLabel: String? = null
    private val sessionStutterMarkers = mutableListOf<StutterMarker>()

    private val _uiState = MutableStateFlow(
        GameSpaceUiState(
            preferences = storage.loadPreferences(),
            libraryViewMode = storage.loadLibraryViewMode(),
            lastPlayedPackageName = storage.loadLastPlayedPackage(),
            telemetry = bridge.readSnapshot(),
            displayProfile = bridge.readDisplayGraphicsProfile(),
            adb = adbEngine.state.value,
            recentRamDeltas = recentRamDeltas.toList(),
            sensitivityPresets = sensitivityPresets.toMap(),
            hardwareProfiles = hardwareProfiles.toMap(),
            hasVaultPin = storage.hasVaultPin(),
            isVaultUnlocked = !storage.hasVaultPin(),
            currentClockText = clockFmt.format(Date()),
            greetingText = computeGreeting(),
        ),
    )
    val uiState: StateFlow<GameSpaceUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            adbEngine.state.collect { adbState -> _uiState.update { it.copy(adb = adbState) } }
        }
        viewModelScope.launch {
            telemetryWorker.workerStatus.collect { status -> _uiState.update { it.copy(telemetryWorkerStatus = status) } }
        }
        viewModelScope.launch {
            GameShadeBus.actions.collect { action -> handleShadeAction(action) }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                if (!_uiState.value.isPausedForGame) {
                    _uiState.update { it.copy(currentClockText = clockFmt.format(Date()), greetingText = computeGreeting()) }
                }
            }
        }
        checkRebootRecoveryOnStartup()
        viewModelScope.launch {
            bridge.readDriverInfo()
            _uiState.update {
                it.copy(
                    telemetry = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike),
                    displayProfile = bridge.readDisplayGraphicsProfile(),
                )
            }
            runPingJitterTest()
        }
        telemetryWorker.start(
            intervalMs = 3500L,
            pingProvider = { Triple(lastPingMs, lastJitterMs, lastLagSpike) },
            isPingingProvider = { isPinging },
        )
        rescanApps()
    }

    private fun checkRebootRecoveryOnStartup() {
        val pending = storage.loadFocusSessionSnapshot() ?: return
        val rebooted = SystemClock.elapsedRealtime() < pending.savedAtUptimeMillis
        storage.saveFocusSessionSnapshot(null)
        viewModelScope.launch {
            adbEngine.restoreAllDefaults(reason = if (rebooted) "Reboot recovery guard" else "Auto-restore previous session")
            _uiState.update {
                it.copy(
                    rebootRecoveredNotice = if (rebooted) "Device rebooted during focus session — defaults restored safely."
                    else "Previous focus session restored to defaults.",
                    showPostRebootRepairGuide = rebooted,
                )
            }
        }
    }

    override fun onCleared() {
        launchJob?.cancel()
        cooldownJob?.cancel()
        macroController.shutdown()
        telemetryWorker.destroy()
        adbEngine.stopDaemon(silent = true)
        super.onCleared()
    }

    private fun computeGreeting(): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h < 12 -> "Good morning"
            h < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun onAppPaused() {
        macroController.onAppPaused()
        telemetryWorker.pauseAndTerminate()
        adbEngine.stopDaemon(silent = true)
        if (_uiState.value.launchOverlay?.isComplete == true) {
            _uiState.update { it.copy(isPausedForGame = true, launchOverlay = null) }
        } else {
            _uiState.update { it.copy(isPausedForGame = true) }
        }
    }

    fun onAppResumed() {
        val wasPaused = _uiState.value.isPausedForGame
        _uiState.update { it.copy(isPausedForGame = false) }
        telemetryWorker.start(
            intervalMs = 3500L,
            pingProvider = { Triple(lastPingMs, lastJitterMs, lastLagSpike) },
            isPingingProvider = { isPinging },
        )
        if (wasPaused) {
            val activeSnap = storage.loadFocusSessionSnapshot()
            if (activeSnap != null) {
                storage.saveFocusSessionSnapshot(null)
                viewModelScope.launch {
                    val after = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike)
                    val ramNowMb = (after.ramUsedGb * 1024f).toInt()
                    val ramDelta = (activeSnap.preBoostRamUsedMb - ramNowMb)
                    if (ramDelta > 0) recordRamDelta(ramDelta)
                    val capC = (gameThermalCeilings[activeSnap.activeForPackage]
                        ?: _uiState.value.preferences.thermalCapCelsius).toFloat()
                    val peakTemp = maxOf(sessionPeakTempC, after.temperatureCelsius, activeSnap.preBoostTempC)
                    val hitCap = sessionThermalCapHit || peakTemp >= capC
                    GameShadeService.stop(getApplication())
                    adbEngine.restoreAllDefaults(reason = "Returned from ${activeSnap.activeForPackage}", activePackage = activeSnap.activeForPackage)
                    val gfxStats = adbEngine.sampleGfxInfo(activeSnap.activeForPackage)
                    setOrientationLock(activeSnap.originalOrientation)
                    if (_uiState.value.preferences.audioFocusDuckEnabled) {
                        bridge.requestAudioFocusDuck(false)
                    }
                    val syncNote = if (activeSnap.originalSyncEnabled != after.autoSyncEnabled) {
                        " • Sync changed (tap Sync to restore)"
                    } else ""
                    val integrity = adbEngine.state.value.snapshotIntegrityStatus
                    val elapsedSec = ((SystemClock.elapsedRealtime() - activeSnap.savedAtUptimeMillis) / 1000L).coerceAtLeast(0L)
                    val durationText = when {
                        elapsedSec >= 3600L -> String.format(Locale.US, "%dh %dm", elapsedSec / 3600L, (elapsedSec % 3600L) / 60L)
                        elapsedSec >= 60L -> String.format(Locale.US, "%dm %02ds", elapsedSec / 60L, elapsedSec % 60L)
                        else -> "${elapsedSec}s"
                    }
                    val postSummary = PostSessionSummary(
                        packageName = activeSnap.activeForPackage,
                        timestampLabel = clockFmt.format(Date()),
                        peakTempC = peakTemp,
                        maxPingMs = sessionMaxPingMs ?: lastPingMs,
                        lagSpikeCount = sessionLagSpikes,
                        rollbackStatus = "Restored • $integrity$syncNote",
                        thermalCapTriggered = hitCap,
                        durationLabel = durationText,
                        ramDeltaMb = ramDelta,
                        stutterMarkers = sessionStutterMarkers.toList(),
                        gfxFrameStats = gfxStats,
                        rollbackProof = adbEngine.state.value.lastRollbackProof,
                    )
                    sessionPeakTempC = 0f
                    sessionMaxPingMs = null
                    sessionLagSpikes = 0
                    sessionThermalCapHit = false
                    sessionStutterMarkers.clear()
                    _uiState.update {
                        it.copy(
                            postSessionSummary = postSummary,
                            recentRamDeltas = recentRamDeltas.toList(),
                            stutterMarkers = emptyList(),
                        )
                    }
                }
            }
            refreshTelemetry()
        }
    }

    private fun recordRamDelta(deltaMb: Int) {
        val safeDelta = deltaMb.coerceAtLeast(0)
        recentRamDeltas = (recentRamDeltas + safeDelta).takeLast(5).toMutableList()
        storage.saveRecentRamDeltas(recentRamDeltas)
    }

    private fun recordStutterMarker(cause: String, detail: String) {
        val stamp = clockFmt.format(Date())
        val last = sessionStutterMarkers.lastOrNull()
        if (last != null && last.cause == cause && last.timestampLabel == stamp) return
        sessionStutterMarkers.add(StutterMarker(stamp, cause, detail))
        if (sessionStutterMarkers.size > 8) {
            sessionStutterMarkers.removeAt(0)
        }
    }

    fun refreshTelemetry() {
        if (_uiState.value.isPausedForGame) return
        val rawSnap = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike)
        val prevNet = lastObservedNetworkLabel
        val routeChanged = prevNet != null && prevNet != rawSnap.networkLabel
        lastObservedNetworkLabel = rawSnap.networkLabel
        val snap = if (routeChanged) {
            recordStutterMarker("Route Change", "$prevNet → ${rawSnap.networkLabel}")
            rawSnap.copy(networkRouteChanged = true, previousNetworkLabel = prevNet)
        } else {
            rawSnap
        }

        val prefs = _uiState.value.preferences
        val capC = prefs.thermalCapCelsius.toFloat()
        if (snap.temperatureCelsius > sessionPeakTempC) sessionPeakTempC = snap.temperatureCelsius
        if (snap.temperatureCelsius >= capC) {
            sessionThermalCapHit = true
            recordStutterMarker("Temp Spike", String.format(Locale.US, "%.1f°C", snap.temperatureCelsius))
        }

        var stepdownNotice: String? = null
        if (prefs.thermalStepdownEnabled &&
            snap.temperatureCelsius >= prefs.thermalStepdownTargetC.toFloat() &&
            !_uiState.value.thermalStepdownActive
        ) {
            val prevCpu = prefs.cpuFocusMode
            val prevHz = prefs.preferredRefreshRateHz
            val nextCpu = when {
                snap.temperatureCelsius >= 42f -> CpuFocusMode.ECO
                prevCpu == CpuFocusMode.PERFORMANCE -> CpuFocusMode.BALANCED
                else -> prevCpu
            }
            val nextHz = if (snap.temperatureCelsius >= 42f && (prevHz ?: snap.refreshRateHz) > 60) 60 else prevHz
            if (nextCpu != prevCpu || nextHz != prevHz) {
                updatePrefs { it.copy(cpuFocusMode = nextCpu, preferredRefreshRateHz = nextHz) }
                recordStutterMarker(
                    "Thermal Stepdown",
                    String.format(Locale.US, "%.1f°C → %s%s", snap.temperatureCelsius, nextCpu.label, nextHz?.let { " • ${it}Hz" } ?: ""),
                )
                _uiState.update {
                    it.copy(
                        thermalStepdownActive = true,
                        preStepdownCpuMode = prevCpu,
                        preStepdownHz = prevHz,
                    )
                }
                stepdownNotice = String.format(
                    Locale.US,
                    "Thermal stepdown at %.1f°C (%s%s) — rollback reverts",
                    snap.temperatureCelsius,
                    nextCpu.label,
                    nextHz?.let { " / ${it}Hz" } ?: "",
                )
            }
        }

        val routeNotice = if (routeChanged) "Network route changed: $prevNet → ${rawSnap.networkLabel}" else null
        _uiState.update {
            it.copy(
                telemetry = snap,
                displayProfile = bridge.readDisplayGraphicsProfile(),
                stutterMarkers = sessionStutterMarkers.toList(),
                currentClockText = clockFmt.format(Date()),
                statusMessage = stepdownNotice ?: routeNotice ?: it.statusMessage,
            )
        }
    }

    fun runPingJitterTest(showNotice: Boolean = false) {
        if (isPinging) return
        viewModelScope.launch {
            isPinging = true
            _uiState.update { it.copy(telemetry = bridge.readSnapshot(lastPingMs, true, lastJitterMs, lastLagSpike)) }
            val result = bridge.measurePingAndJitter()
            lastPingMs = result.avgMs
            lastJitterMs = result.jitterMs
            lastLagSpike = result.hasLagSpike
            adbEngine.recordPacketLoss(result.packetLossPercent)
            if (result.maxMs != null) {
                sessionMaxPingMs = maxOf(sessionMaxPingMs ?: 0, result.maxMs)
            }
            if (result.hasLagSpike) {
                sessionLagSpikes += 1
                recordStutterMarker("Ping Spike", result.badgeText)
            }
            isPinging = false
            _uiState.update {
                it.copy(
                    telemetry = bridge.readSnapshot(result.avgMs, false, result.jitterMs, result.hasLagSpike),
                    stutterMarkers = sessionStutterMarkers.toList(),
                    statusMessage = if (showNotice) {
                        when {
                            result.avgMs == null -> "Offline / 1.1.1.1 unreachable"
                            result.hasLagSpike -> "Lag spike detected! ${result.badgeText}"
                            else -> "DNS & Ping: ${result.badgeText}"
                        }
                    } else it.statusMessage,
                )
            }
        }
    }

    fun rescanApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val scanned = service.scanApps(selectedPackages, favoritePackages)
            val attachPreset: (GameItem) -> GameItem = { item ->
                val customPath = customCoverPaths[item.packageName]
                item.copy(
                    boostPreset = gamePresets[item.packageName] ?: item.boostPreset,
                    thermalCeilingC = gameThermalCeilings[item.packageName] ?: item.thermalCeilingC,
                    customCoverBitmap = service.loadCoverBitmap(customPath),
                    isHidden = hiddenPackages.contains(item.packageName),
                )
            }
            val games = scanned.homeGames.map(attachPreset)
            val apps = scanned.allApps.map(attachPreset)
            _uiState.update { s ->
                val focus = s.focusedPackageName?.takeIf { f -> games.any { it.packageName == f } }
                    ?: games.firstOrNull()?.packageName
                s.copy(games = games, detectedApps = apps, focusedPackageName = focus, isScanning = false)
            }
        }
    }

    fun selectTab(tab: NavTab) = _uiState.update { it.copy(selectedTab = tab) }
    fun selectLibraryFilter(filter: LibraryFilter) = _uiState.update { it.copy(libraryFilter = filter) }
    fun selectLibraryViewMode(mode: LibraryViewMode) {
        storage.saveLibraryViewMode(mode)
        _uiState.update { it.copy(libraryViewMode = mode) }
    }
    fun setCustomCover(pkg: String, uri: Uri) {
        viewModelScope.launch {
            val savedPath = service.saveCustomCoverFromUri(pkg, uri)
            if (savedPath != null) {
                val old = customCoverPaths.put(pkg, savedPath)
                if (old != null && old != savedPath) service.removeCustomCover(old)
                storage.saveCustomCovers(customCoverPaths)
                val bmp = service.loadCoverBitmap(savedPath)
                _uiState.update { s ->
                    s.copy(
                        games = s.games.map { if (it.packageName == pkg) it.copy(customCoverBitmap = bmp) else it },
                        detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(customCoverBitmap = bmp) else it },
                        statusMessage = "Custom cover updated",
                    )
                }
            } else {
                _uiState.update { it.copy(statusMessage = "Could not load selected image") }
            }
        }
    }
    fun clearCustomCover(pkg: String) {
        val old = customCoverPaths.remove(pkg)
        if (old != null) {
            service.removeCustomCover(old)
            storage.saveCustomCovers(customCoverPaths)
            _uiState.update { s ->
                s.copy(
                    games = s.games.map { if (it.packageName == pkg) it.copy(customCoverBitmap = null) else it },
                    detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(customCoverBitmap = null) else it },
                    statusMessage = "Custom cover removed",
                )
            }
        }
    }
    fun updateLibrarySearch(query: String) = _uiState.update { it.copy(librarySearch = query) }
    fun setFocusedPackage(pkg: String) {
        macroController.selectPackage(pkg)
        _uiState.update { it.copy(focusedPackageName = pkg) }
    }
    fun dismissRebootNotice() = _uiState.update { it.copy(rebootRecoveredNotice = null) }
    fun dismissPostRebootGuide() = _uiState.update { it.copy(showPostRebootRepairGuide = false) }
    fun dismissReturnSummary() = _uiState.update { it.copy(returnSummaryNotice = null) }
    fun dismissPostSessionSummary() = _uiState.update { it.copy(postSessionSummary = null) }
    fun consumeStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    fun setTheme(themeId: NeonThemeId) = updatePrefs { it.copy(themeId = themeId, customAccentHex = null) }
    fun setCustomAccent(hex: Long?) = updatePrefs { it.copy(customAccentHex = hex) }

    /** Extra addition #10: Auto-trim ImageCache/heap when toggling Lite Glass Mode ON. */
    fun toggleLiteGlassMode() {
        val turningOn = !_uiState.value.preferences.isLiteGlassMode
        updatePrefs { it.copy(isLiteGlassMode = turningOn) }
        if (turningOn) {
            val trimmed = service.trimMemoryCaches(_uiState.value.preferences.preserveShaderCache)
            _uiState.update {
                it.copy(statusMessage = String.format(Locale.US, "Lite Mode ON • trimmed %.1f MB cache", trimmed))
            }
        } else {
            _uiState.update { it.copy(statusMessage = "Full Blue Neon Glass restored") }
        }
    }

    fun toggleAdaptiveGlass() {
        val next = !_uiState.value.preferences.adaptiveGlassEnabled
        updatePrefs { it.copy(adaptiveGlassEnabled = next) }
        _uiState.update {
            it.copy(
                statusMessage = if (next) {
                    "Adaptive Thermal Glass ON (<38°C Full • 38–41°C Lite • ≥42°C Flat)"
                } else {
                    "Adaptive Thermal Glass OFF"
                },
            )
        }
    }

    fun setLanguage(language: com.example.model.AppLanguage) {
        updatePrefs { it.copy(language = language) }
        _uiState.update { it.copy(statusMessage = "Language: ${language.label}") }
    }

    fun togglePreserveShaderCache() {
        val next = !_uiState.value.preferences.preserveShaderCache
        updatePrefs { it.copy(preserveShaderCache = next) }
        _uiState.update {
            it.copy(
                statusMessage = if (next) "Shader & ART cache preservation LOCKED" else "Shader cache lock OFF (temp cleanup only)",
            )
        }
    }

    fun toggleThermalStepdown() {
        val next = !_uiState.value.preferences.thermalStepdownEnabled
        val targetC = _uiState.value.preferences.thermalStepdownTargetC
        updatePrefs { it.copy(thermalStepdownEnabled = next) }
        _uiState.update {
            it.copy(
                statusMessage = if (next) "Thermal auto-stepdown ARMED (${targetC}°C)" else "Thermal auto-stepdown OFF",
            )
        }
    }

    fun setThermalStepdownTarget(tempC: Int) {
        val clamped = tempC.coerceIn(40, 42)
        updatePrefs { it.copy(thermalStepdownTargetC = clamped) }
        _uiState.update { it.copy(statusMessage = "Thermal stepdown target set to ${clamped}°C") }
    }

    fun clearLauncherCacheOnly() {
        val keepShaders = _uiState.value.preferences.preserveShaderCache
        val freed = service.trimMemoryCaches(keepShaders)
        _uiState.update {
            it.copy(
                statusMessage = String.format(
                    Locale.US,
                    "Cleared %.1f MB temp cache%s",
                    freed,
                    if (keepShaders) " (shaders preserved)" else "",
                ),
            )
        }
    }

    fun setThermalCap(tempC: Int) {
        val clamped = tempC.coerceIn(38, 46)
        updatePrefs { it.copy(thermalCapCelsius = clamped) }
        _uiState.update { it.copy(statusMessage = "Thermal cooldown alert set to ${clamped}°C") }
    }

    fun toggleAudioFocusDuck() {
        val enable = !_uiState.value.preferences.audioFocusDuckEnabled
        updatePrefs { it.copy(audioFocusDuckEnabled = enable) }
        val ok = bridge.requestAudioFocusDuck(enable)
        _uiState.update {
            it.copy(
                statusMessage = when {
                    !enable -> "Audio focus ducking disabled"
                    ok -> "Audio focus ducking active (may soften alerts)"
                    else -> "Audio focus request declined by OS"
                },
            )
        }
    }

    fun toggleKeepScreenOn() = updatePrefs { it.copy(keepScreenOn = !it.keepScreenOn) }
    fun toggleHaptics() = updatePrefs { it.copy(tactileHaptics = !it.tactileHaptics) }
    fun toggleSfx() = updatePrefs { it.copy(softClickSounds = !it.softClickSounds) }
    fun setOrientationLock(lock: OrientationLock) = updatePrefs { it.copy(orientationLock = lock) }

    fun setCpuFocusMode(mode: CpuFocusMode) {
        updatePrefs { it.copy(cpuFocusMode = mode) }
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
        viewModelScope.launch {
            if (mode == CpuFocusMode.PERFORMANCE) {
                service.trimMemoryCaches(_uiState.value.preferences.preserveShaderCache)
            }
            if (pkg != null) {
                adbEngine.syncOsGameMode(pkg, mode.gameManagerMode)
            }
            _uiState.update {
                it.copy(
                    statusMessage = "CPU Focus: ${mode.label} (${mode.hint})",
                )
            }
        }
    }

    fun freeUpRamNow() {
        viewModelScope.launch {
            val beforeSnap = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike)
            val beforeMb = (beforeSnap.ramUsedGb * 1024f).toInt()
            val cacheFreedMb = service.trimMemoryCaches(_uiState.value.preferences.preserveShaderCache)
            delay(120L)
            val afterSnap = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike)
            val afterMb = (afterSnap.ramUsedGb * 1024f).toInt()
            val sysFreed = (beforeMb - afterMb).coerceAtLeast(0)
            val deltaForChart = if (sysFreed > 0) sysFreed else cacheFreedMb.toInt().coerceAtLeast(1)
            recordRamDelta(deltaForChart)
            val result = RamOptimizeResult(
                beforeMb = beforeMb,
                afterMb = afterMb,
                systemFreedMb = sysFreed,
                cacheTrimmedMb = cacheFreedMb,
                timestampLabel = clockFmt.format(Date()),
            )
            _uiState.update {
                it.copy(
                    telemetry = afterSnap,
                    lastRamOptimize = result,
                    recentRamDeltas = recentRamDeltas.toList(),
                    statusMessage = String.format(
                        Locale.US,
                        "Freed %.1f MB cache (RAM Δ %d MB)",
                        cacheFreedMb,
                        sysFreed,
                    ),
                )
            }
        }
    }

    fun toggleAutoDisableBlurOnLaunch() {
        val next = !_uiState.value.preferences.autoDisableBlurOnLaunch
        updatePrefs { it.copy(autoDisableBlurOnLaunch = next) }
        _uiState.update {
            it.copy(
                statusMessage = if (next) "Auto-drop live blur before launch: ON"
                else "Auto-drop live blur before launch: OFF",
            )
        }
    }

    fun setPreferredRefreshRate(hz: Int?) {
        updatePrefs { it.copy(preferredRefreshRateHz = hz) }
        _uiState.update {
            it.copy(
                statusMessage = if (hz == null) "Preferred refresh rate: Auto"
                else "Preferred window rate: ${hz}Hz (open Display for system-wide)",
            )
        }
    }

    fun updateSensitivityPreset(pkg: String, preset: GameSensitivityPreset) {
        sensitivityPresets[pkg] = preset
        storage.saveSensitivityPresets(sensitivityPresets)
        _uiState.update { it.copy(sensitivityPresets = sensitivityPresets.toMap()) }
    }

    fun toggleFavorite(pkg: String) {
        if (favoritePackages.contains(pkg)) favoritePackages.remove(pkg) else favoritePackages.add(pkg)
        storage.saveFavoritePackages(favoritePackages)
        rescanApps()
    }

    fun toggleSelectedGame(pkg: String) {
        if (selectedPackages.contains(pkg)) selectedPackages.remove(pkg) else selectedPackages.add(pkg)
        storage.saveSelectedPackages(selectedPackages)
        rescanApps()
    }

    /** Extra addition #3: Per-game boost preset cycling (BAT / BAL / MAX). */
    fun cycleGameBoostPreset(pkg: String) {
        val current = gamePresets[pkg] ?: GameBoostPreset.BALANCED
        val next = current.next()
        gamePresets[pkg] = next
        storage.saveGamePresets(gamePresets)
        _uiState.update { s ->
            s.copy(
                games = s.games.map { if (it.packageName == pkg) it.copy(boostPreset = next) else it },
                detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(boostPreset = next) else it },
                statusMessage = "Profile set to ${next.label}",
            )
        }
    }

    /** Per-game thermal ceiling tag cycling (38° / 40° / 42° / 44°). */
    fun cycleGameThermalCeiling(pkg: String) {
        val current = gameThermalCeilings[pkg] ?: _uiState.value.preferences.thermalCapCelsius
        val next = when {
            current < 40 -> 40
            current < 42 -> 42
            current < 44 -> 44
            else -> 38
        }
        setGameThermalCeiling(pkg, next)
    }

    fun setGameBoostPreset(pkg: String, preset: GameBoostPreset) {
        gamePresets[pkg] = preset
        storage.saveGamePresets(gamePresets)
        _uiState.update { s ->
            s.copy(
                games = s.games.map { if (it.packageName == pkg) it.copy(boostPreset = preset) else it },
                detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(boostPreset = preset) else it },
                statusMessage = "Profile set to ${preset.label}",
            )
        }
    }

    fun setGameThermalCeiling(pkg: String, ceilingC: Int) {
        val safe = ceilingC.coerceIn(38, 44)
        gameThermalCeilings[pkg] = safe
        storage.saveGameThermalCeilings(gameThermalCeilings)
        _uiState.update { s ->
            s.copy(
                games = s.games.map { if (it.packageName == pkg) it.copy(thermalCeilingC = safe) else it },
                detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(thermalCeilingC = safe) else it },
                statusMessage = "Thermal ceiling set to ${safe}°C",
            )
        }
    }

    fun toggleHiddenGame(pkg: String) {
        val nowHidden = if (hiddenPackages.contains(pkg)) {
            hiddenPackages.remove(pkg); false
        } else {
            hiddenPackages.add(pkg); true
        }
        storage.saveHiddenPackages(hiddenPackages)
        _uiState.update { s ->
            s.copy(
                games = s.games.map { if (it.packageName == pkg) it.copy(isHidden = nowHidden) else it },
                detectedApps = s.detectedApps.map { if (it.packageName == pkg) it.copy(isHidden = nowHidden) else it },
                statusMessage = if (nowHidden) "Moved to Hidden Vault" else "Restored from Hidden Vault",
            )
        }
    }

    fun saveVaultPin(pin: String) {
        storage.setVaultPin(pin)
        _uiState.update { it.copy(hasVaultPin = storage.hasVaultPin(), isVaultUnlocked = true, statusMessage = "Hidden Vault PIN saved") }
    }

    fun unlockVaultWithPin(pin: String): Boolean {
        val ok = storage.verifyVaultPin(pin)
        if (ok) {
            _uiState.update { it.copy(isVaultUnlocked = true, statusMessage = "Hidden Vault unlocked") }
        }
        return ok
    }

    fun clearVaultPin() {
        storage.clearVaultPin()
        _uiState.update { it.copy(hasVaultPin = false, isVaultUnlocked = true, statusMessage = "Hidden Vault PIN removed") }
    }

    fun lockVault() {
        if (storage.hasVaultPin()) {
            _uiState.update { it.copy(isVaultUnlocked = false, statusMessage = "Hidden Vault locked") }
        }
    }

    /** Extra addition #6: Quick whitelist category presets for App Stopper. */
    fun selectWhitelistCategory(category: String) {
        val keywords = when (category) {
            "Social" -> listOf("instagram", "facebook", "twitter", "tiktok", "snapchat", "whatsapp", "telegram", "discord", "reddit")
            "Media" -> listOf("youtube", "spotify", "netflix", "twitch", "tiktok", "vlc", "music")
            "Shop" -> listOf("amazon", "shopee", "ebay", "aliexpress", "walmart", "daraz", "flipkart")
            else -> emptyList()
        }
        if (keywords.isEmpty()) {
            _uiState.value.adb.selectedPackagesToStop.forEach { adbEngine.togglePackageSelection(it) }
            _uiState.update { it.copy(statusMessage = "Cleared stop whitelist") }
            return
        }
        val matches = _uiState.value.detectedApps
            .filterNot { it.isSystemProtected }
            .filter { app ->
                val l = (app.packageName + app.title).lowercase()
                keywords.any { l.contains(it) }
            }
        matches.forEach { app ->
            if (!_uiState.value.adb.selectedPackagesToStop.contains(app.packageName)) {
                adbEngine.togglePackageSelection(app.packageName)
            }
        }
        _uiState.update {
            it.copy(
                statusMessage = if (matches.isEmpty()) "No $category apps matched"
                else "Selected ${matches.size} $category app(s)",
            )
        }
    }

    fun focusBoostAndLaunch(item: GameItem) {
        if (launchJob?.isActive == true) return
        storage.saveLastPlayedPackage(item.packageName)
        skipLaunchPipeline = false
        _uiState.update { it.copy(lastPlayedPackageName = item.packageName, focusedPackageName = item.packageName) }
        launchJob = viewModelScope.launch {
            launchRunner.runPipeline(
                game = item,
                prefs = _uiState.value.preferences,
                lastPingMs = lastPingMs,
                lastJitterMs = lastJitterMs,
                lastLagSpike = lastLagSpike,
                hardwareProfile = hardwareProfiles[item.packageName],
                skipToLaunch = { skipLaunchPipeline },
                callbacks = LaunchFocusRunner.PipelineCallbacks(
                    onStateUpdate = { overlay ->
                        _uiState.update { it.copy(launchOverlay = overlay) }
                    },
                    onSnapshotCreated = { _, tempBefore ->
                        sessionPeakTempC = tempBefore
                        sessionMaxPingMs = lastPingMs
                        sessionLagSpikes = if (lastLagSpike) 1 else 0
                        sessionThermalCapHit = tempBefore >= _uiState.value.preferences.thermalCapCelsius.toFloat()
                    },
                    onBeforeLaunchPause = { report ->
                        telemetryWorker.pauseAndTerminate()
                        _uiState.update {
                            it.copy(
                                lastBoostReport = report,
                                isPausedForGame = it.preferences.autoDisableBlurOnLaunch || it.isPausedForGame,
                            )
                        }
                    },
                    onOutcome = { out, report ->
                        if (out is LaunchOutcome.Launched) {
                            GameShadeService.start(
                                context = getApplication(),
                                gameTitle = out.title,
                                packageName = item.packageName,
                                tempC = report.tempAfterC,
                                pingMs = lastPingMs,
                            )
                        }
                        _uiState.update {
                            it.copy(
                                isPausedForGame = out is LaunchOutcome.Launched,
                                statusMessage = when (out) {
                                    is LaunchOutcome.Launched -> "Launched ${out.title} — shade active"
                                    is LaunchOutcome.DemoSimulated -> "Focus ready for ${out.title} (${report.animationSummary})"
                                    is LaunchOutcome.Failed -> "Could not launch ${out.title}"
                                },
                            )
                        }
                    },
                ),
            )
        }
    }

    fun launchNowSkipPipeline() {
        skipLaunchPipeline = true
    }

    fun cancelLaunchAndRestore() {
        val wasRunning = launchJob?.isActive == true
        launchJob?.cancel()
        launchJob = null
        skipLaunchPipeline = false
        if (wasRunning || _uiState.value.launchOverlay != null) {
            GameShadeService.stop(getApplication())
            storage.saveFocusSessionSnapshot(null)
            _uiState.update { it.copy(launchOverlay = null, isPausedForGame = false, statusMessage = "Launch cancelled — defaults restored") }
            viewModelScope.launch {
                adbEngine.restoreAllDefaults(reason = "Launch aborted by user")
                if (_uiState.value.preferences.audioFocusDuckEnabled) {
                    bridge.requestAudioFocusDuck(false)
                }
            }
        }
    }

    fun dismissLaunchOverlay() {
        _uiState.update { it.copy(launchOverlay = null) }
    }

    fun runStandaloneFocusBoost() {
        viewModelScope.launch {
            val report = runFocusBoostInternal(targetPackage = null, saveSessionSnapshot = false)
            _uiState.update {
                it.copy(
                    lastBoostReport = report,
                    statusMessage = "Boost Report: ${report.ramFreedMb} MB Δ, ${report.stoppedAppsCount} stopped",
                )
            }
        }
    }

    private suspend fun runFocusBoostInternal(targetPackage: String?, saveSessionSnapshot: Boolean): BoostReport {
        val beforeSnap = bridge.readSnapshot(lastPingMs, false, lastJitterMs, lastLagSpike)
        val ramBeforeMb = (beforeSnap.ramUsedGb * 1024f).toInt()
        val tempBefore = beforeSnap.temperatureCelsius

        if (saveSessionSnapshot && targetPackage != null) {
            sessionPeakTempC = tempBefore
            sessionMaxPingMs = lastPingMs
            sessionLagSpikes = if (lastLagSpike) 1 else 0
            sessionThermalCapHit = tempBefore >= _uiState.value.preferences.thermalCapCelsius.toFloat()
            if (_uiState.value.preferences.audioFocusDuckEnabled) {
                bridge.requestAudioFocusDuck(true)
            }
            storage.saveFocusSessionSnapshot(
                FocusSessionSnapshot(
                    activeForPackage = targetPackage,
                    savedAtUptimeMillis = SystemClock.elapsedRealtime(),
                    originalScales = adbEngine.state.value.originalScalesSnapshot ?: adbEngine.readSystemAnimationScales(),
                    originalResolution = adbEngine.state.value.currentResolution,
                    originalOrientation = _uiState.value.preferences.orientationLock,
                    preBoostRamUsedMb = ramBeforeMb,
                    preBoostTempC = tempBefore,
                    originalSyncEnabled = beforeSnap.autoSyncEnabled,
                ),
            )
        }
        val heapTrimmed = service.trimMemoryCaches(_uiState.value.preferences.preserveShaderCache)
        val stoppedCount = adbEngine.stopSelectedApps()
        val afterSnap = bridge.readSnapshot(lastPingMs, false, lastJitterMs, lastLagSpike)
        val ramAfterMb = (afterSnap.ramUsedGb * 1024f).toInt()
        return BoostReport(
            timestampLabel = clockFmt.format(Date()),
            ramBeforeMb = ramBeforeMb,
            ramAfterMb = ramAfterMb,
            ramFreedMb = (ramBeforeMb - ramAfterMb).coerceAtLeast(0),
            stoppedAppsCount = stoppedCount,
            heapTrimmedMb = heapTrimmed,
            pingAvgMs = lastPingMs,
            jitterMs = lastJitterMs,
            tempBeforeC = tempBefore,
            tempAfterC = afterSnap.temperatureCelsius,
            animationSummary = adbEngine.state.value.currentScales.summary(),
            resolutionLabel = adbEngine.state.value.currentResolution.label,
            isDryRun = adbEngine.state.value.dryRunMode,
        )
    }

    fun startAdbDaemon() = viewModelScope.launch { adbEngine.startOnDemandDaemon() }
    fun stopAdbDaemon() = adbEngine.stopDaemon()
    fun submitAdbPairing() = viewModelScope.launch { adbEngine.submitPairing() }
    fun applyAnimationPreset(scales: AnimationScales) = viewModelScope.launch {
        adbEngine.applyAnimationScales(scales)
        _uiState.update { it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: ${scales.summary()}" else "Staged ${scales.summary()}") }
    }
    fun applyResolutionPreset(preset: ResolutionPreset) = viewModelScope.launch {
        adbEngine.applyResolutionPreset(preset)
        _uiState.update { it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: ${preset.wmCommand}" else "Staged ${preset.label}") }
    }
    fun stopSelectedBackgroundApps() = viewModelScope.launch {
        val count = adbEngine.stopSelectedApps()
        if (count > 0) _uiState.update { it.copy(statusMessage = "Processed $count whitelisted app(s)") }
    }
    fun runDisplayDiagnostics() = viewModelScope.launch { adbEngine.runReadOnlyDiagnostics() }
    fun inspectDexoptStatus() = viewModelScope.launch {
        adbEngine.inspectDexoptStatus()
        val adbState = adbEngine.state.value
        val badge = when {
            adbState.dryRunMode -> "Dry-run preview logged"
            adbState.mode == com.example.adb.AdbConnectionMode.BOUND_REAL -> "Verified (UID 2000) • ${clockFmt.format(Date())}"
            else -> "UID 2000 req. (read-only)"
        }
        _uiState.update {
            it.copy(
                dexoptStatusBadge = badge,
                statusMessage = "ART/Dexopt check logged ($badge)",
            )
        }
    }
    fun runDexoptSpeedProfile() = viewModelScope.launch {
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
            ?: return@launch
        adbEngine.triggerDexoptSpeedProfile(pkg)
        _uiState.update { it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: speed-profile $pkg" else "Staged speed-profile for $pkg") }
    }
    fun syncGameModeForFocused() = viewModelScope.launch {
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
            ?: return@launch
        val preset = gamePresets[pkg] ?: GameBoostPreset.BALANCED
        val mode = when (preset) {
            GameBoostPreset.MAX_FOCUS -> "performance"
            GameBoostPreset.BALANCED -> "standard"
            GameBoostPreset.BATTERY -> "battery"
        }
        adbEngine.syncOsGameMode(pkg, mode)
        _uiState.update { it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: game mode $mode" else "Synced OS game mode: $mode") }
    }
    fun updateGameHardwareProfile(pkg: String, transform: (GameHardwareProfile) -> GameHardwareProfile) {
        val current = hardwareProfiles[pkg] ?: GameHardwareProfile()
        val updated = transform(current)
        hardwareProfiles[pkg] = updated
        storage.saveHardwareProfiles(hardwareProfiles)
        _uiState.update {
            it.copy(
                hardwareProfiles = hardwareProfiles.toMap(),
                statusMessage = "Profile matrix updated (${updated.gameMode.label} • ${updated.downscale.label} • ${updated.driver.label})",
            )
        }
    }
    fun applyGameDownscaleNow(preset: GameDownscalePreset) = viewModelScope.launch {
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
            ?: return@launch
        adbEngine.applyGameDownscale(pkg, preset)
        _uiState.update { it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: cmd game downscale ${preset.ratio}" else "Staged downscale ${preset.label}") }
    }
    fun applyDriverPipelineNow(pipeline: GraphicsDriverPipeline) = viewModelScope.launch {
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
            ?: return@launch
        adbEngine.applyDriverPipeline(pkg, pipeline)
        _uiState.update { it.copy(statusMessage = "Graphics pipeline: ${pipeline.label}") }
    }
    fun inspectDriverPipeline() = viewModelScope.launch {
        adbEngine.inspectDriverPipelineSettings()
        _uiState.update { it.copy(statusMessage = "Inspected driver / ANGLE settings keys") }
    }
    fun sampleGfxInfoNow() = viewModelScope.launch {
        val pkg = _uiState.value.focusedPackageName
            ?: _uiState.value.lastPlayedPackageName
            ?: _uiState.value.games.firstOrNull()?.packageName
            ?: return@launch
        val stats = adbEngine.sampleGfxInfo(pkg)
        _uiState.update {
            it.copy(
                statusMessage = if (stats.isLiveAdb) "gfxinfo parsed (${stats.totalFrames} frames)"
                else "gfxinfo requires UID 2000 ADB binder",
            )
        }
    }
    fun toggleNetPolicyIsolate() = viewModelScope.launch {
        val enable = !_uiState.value.adb.netPolicyIsolateEnabled
        adbEngine.setNetPolicyRestrictBackground(enable)
        _uiState.update {
            it.copy(statusMessage = if (enable) "NetPolicy isolator enabled (revert on exit)" else "NetPolicy background data restored")
        }
    }
    fun restoreAllDefaults() = viewModelScope.launch {
        val snap = storage.loadFocusSessionSnapshot()
        val activePkg = snap?.activeForPackage ?: _uiState.value.focusedPackageName
        val rollbackCpu = _uiState.value.preStepdownCpuMode ?: snap?.originalCpuFocusModeId?.let { CpuFocusMode.fromId(it) }
        val rollbackHz = if (_uiState.value.thermalStepdownActive) _uiState.value.preStepdownHz else snap?.originalPreferredHz
        storage.saveFocusSessionSnapshot(null)
        adbEngine.restoreAllDefaults(activePackage = activePkg)
        updatePrefs {
            it.copy(
                orientationLock = OrientationLock.AUTO,
                cpuFocusMode = rollbackCpu ?: it.cpuFocusMode,
                preferredRefreshRateHz = rollbackHz,
            )
        }
        _uiState.update {
            it.copy(
                thermalStepdownActive = false,
                preStepdownCpuMode = null,
                preStepdownHz = null,
                statusMessage = "Verified rollback complete",
            )
        }
    }
    fun panicRestoreAll() {
        macroController.killNow("Global Panic Restore")
        GameShadeService.stop(getApplication())
        launchJob?.cancel()
        launchJob = null
        skipLaunchPipeline = false
        cooldownJob?.cancel()
        cooldownJob = null
        val snap = storage.loadFocusSessionSnapshot()
        val rollbackCpu = _uiState.value.preStepdownCpuMode ?: snap?.originalCpuFocusModeId?.let { CpuFocusMode.fromId(it) }
        val rollbackHz = if (_uiState.value.thermalStepdownActive) _uiState.value.preStepdownHz else snap?.originalPreferredHz
        storage.saveFocusSessionSnapshot(null)
        if (_uiState.value.preferences.audioFocusDuckEnabled) {
            bridge.requestAudioFocusDuck(false)
        }
        updatePrefs {
            it.copy(
                orientationLock = OrientationLock.AUTO,
                cpuFocusMode = rollbackCpu ?: it.cpuFocusMode,
                preferredRefreshRateHz = rollbackHz,
            )
        }
        _uiState.update {
            it.copy(
                launchOverlay = null,
                isPausedForGame = false,
                cooldownRemainingSeconds = 0,
                thermalStepdownActive = false,
                preStepdownCpuMode = null,
                preStepdownHz = null,
                statusMessage = "Panic Restore complete — defaults reverted",
            )
        }
        viewModelScope.launch {
            adbEngine.restoreAllDefaults(reason = "Global Panic Restore")
        }
    }
    fun recheckGpuDrivers() {
        viewModelScope.launch {
            bridge.readDriverInfo(forceRefresh = true)
            _uiState.update {
                it.copy(
                    telemetry = bridge.readSnapshot(lastPingMs, isPinging, lastJitterMs, lastLagSpike),
                    displayProfile = bridge.readDisplayGraphicsProfile(),
                    statusMessage = "GPU driver cache refreshed",
                )
            }
        }
    }
    fun startCooldownTimer(minutes: Int) {
        val total = (minutes * 60).coerceAtLeast(60)
        cooldownJob?.cancel()
        _uiState.update { it.copy(cooldownRemainingSeconds = total, statusMessage = "Cooldown timer started (${minutes}m)") }
        cooldownJob = viewModelScope.launch {
            var remaining = total
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(cooldownRemainingSeconds = remaining) }
            }
            if (remaining == 0) {
                _uiState.update { it.copy(statusMessage = "Cooldown rest complete — ready to play") }
            }
        }
    }
    fun cancelCooldownTimer() {
        cooldownJob?.cancel()
        cooldownJob = null
        _uiState.update { it.copy(cooldownRemainingSeconds = 0, statusMessage = "Cooldown timer cancelled") }
    }
    fun setDpiOptIn(enabled: Boolean) = adbEngine.setDpiOptIn(enabled)
    fun applyDensityOptIn(dpi: Int) = viewModelScope.launch {
        adbEngine.applyDensityOptIn(dpi)
        _uiState.update {
            it.copy(statusMessage = if (it.adb.dryRunMode) "Dry-run: wm density $dpi" else "Staged DPI $dpi")
        }
    }
    fun resetDensity() = viewModelScope.launch {
        adbEngine.resetDensity()
        _uiState.update { it.copy(statusMessage = "DPI reset staged (wm density reset)") }
    }
    fun copyAdbLogs() {
        if (adbEngine.copyConsoleLogs()) _uiState.update { it.copy(statusMessage = "Diagnostics log copied") }
    }
    fun copyDiagnosticsBundleJson() {
        val s = _uiState.value
        val t = s.telemetry
        val obj = JSONObject().apply {
            put("app", "xCHAMi GameSpace")
            put("timestamp", s.currentClockText)
            put("device", JSONObject().apply {
                put("manufacturer", t.identity.manufacturer)
                put("model", t.identity.model)
                put("android", t.identity.androidVersion)
                put("soc", t.identity.socName)
            })
            put("drivers", JSONObject().apply {
                put("family", t.drivers.driverFamily)
                put("renderer", t.drivers.glRenderer)
                put("vulkan", t.drivers.vulkanLabel)
                put("cachedAt", t.drivers.cachedAtLabel)
            })
            put("telemetry", JSONObject().apply {
                put("ramPercent", t.ramPercent)
                put("ramUsedGb", t.ramUsedGb)
                put("tempC", t.temperatureCelsius)
                put("batteryPercent", t.batteryPercent)
                put("isCharging", t.isCharging)
                put("cachedAppPressure", t.cachedAppPressureLabel)
                put("pingMs", t.pingMs ?: JSONObject.NULL)
                put("jitterMs", t.jitterMs ?: JSONObject.NULL)
            })
            put("recentRamDeltasMb", JSONArray(s.recentRamDeltas))
            put("snapshotIntegrity", s.adb.snapshotIntegrityStatus)
            put("stutterMarkers", JSONArray().apply {
                s.stutterMarkers.forEach { m ->
                    put(JSONObject().apply {
                        put("time", m.timestampLabel)
                        put("cause", m.cause)
                        put("detail", m.detail)
                    })
                }
            })
            put("logs", JSONArray().apply {
                s.adb.consoleLogs.takeLast(15).forEach { l ->
                    put("[${l.timestamp}] [${l.tag}] ${l.message}")
                }
            })
        }
        if (adbEngine.copyTextBundle("xCHAMi Diagnostics JSON", obj.toString(2))) {
            _uiState.update { it.copy(statusMessage = "JSON diagnostics bundle copied") }
        }
    }
    fun exportMacroJsonToClipboard() {
        val json = macroController.exportActiveProfileJson()
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("xCHAMi Practice Macro JSON", json))
        _uiState.update { it.copy(statusMessage = "Practice Macro JSON copied to clipboard") }
    }

    fun importMacroJsonFromClipboard() {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
        if (raw.isNullOrBlank()) {
            _uiState.update { it.copy(statusMessage = "Clipboard empty — copy a macro JSON first") }
            return
        }
        val ok = macroController.importProfileJson(raw)
        _uiState.update {
            it.copy(
                statusMessage = if (ok) "Macro imported (confirm Anti-Cheat gate before run)" else "Invalid Practice Macro JSON",
            )
        }
    }

    fun exportBackupJsonToClipboard() {
        val json = storage.exportBackupJson()
        if (adbEngine.copyTextBundle("xCHAMi Backup JSON", json)) {
            _uiState.update { it.copy(statusMessage = "Backup JSON copied to clipboard") }
        }
    }
    fun importBackupJsonFromClipboard() {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
        if (raw.isNullOrBlank()) {
            _uiState.update { it.copy(statusMessage = "Clipboard is empty — copy backup JSON first") }
            return
        }
        val ok = storage.importBackupJson(raw)
        if (!ok) {
            _uiState.update { it.copy(statusMessage = "Invalid backup JSON format") }
            return
        }
        selectedPackages = storage.loadSelectedPackages().toMutableSet()
        favoritePackages = storage.loadFavoritePackages().toMutableSet()
        hiddenPackages = storage.loadHiddenPackages().toMutableSet()
        gamePresets = storage.loadGamePresets().toMutableMap()
        gameThermalCeilings = storage.loadGameThermalCeilings().toMutableMap()
        sensitivityPresets = storage.loadSensitivityPresets().toMutableMap()
        hardwareProfiles = storage.loadHardwareProfiles().toMutableMap()
        _uiState.update {
            it.copy(
                preferences = storage.loadPreferences(),
                libraryViewMode = storage.loadLibraryViewMode(),
                sensitivityPresets = sensitivityPresets.toMap(),
                hardwareProfiles = hardwareProfiles.toMap(),
                statusMessage = "Backup restored cleanly",
            )
        }
        rescanApps()
    }

    fun filteredLibrary(state: GameSpaceUiState): List<GameItem> {
        val q = state.librarySearch.trim().lowercase()
        val src = if (state.libraryFilter == LibraryFilter.DEVICE) state.detectedApps else state.games
        return src.filter { item ->
            when (state.libraryFilter) {
                LibraryFilter.DEVICE -> true
                LibraryFilter.ALL -> !item.isHidden
                LibraryFilter.FAVORITES -> !item.isHidden && item.isFavorite
                LibraryFilter.INSTALLED -> !item.isHidden && item.isInstalled
                LibraryFilter.HIDDEN -> item.isHidden && (!state.hasVaultPin || state.isVaultUnlocked)
            }
        }.filter { item ->
            if (q.isEmpty()) true
            else item.title.lowercase().contains(q) || item.packageName.lowercase().contains(q)
        }
    }

    fun toggleGameShadeNotification() {
        val ctx = getApplication<Application>()
        if (GameShadeBus.snapshot.value.isActive) {
            GameShadeService.stop(ctx)
            _uiState.update { it.copy(statusMessage = "In-Game Control Shade dismissed") }
        } else {
            val game = _uiState.value.games.firstOrNull { it.packageName == _uiState.value.focusedPackageName }
                ?: _uiState.value.games.firstOrNull()
            GameShadeService.start(
                context = ctx,
                gameTitle = game?.title ?: "Active Session",
                packageName = game?.packageName ?: ctx.packageName,
                tempC = _uiState.value.telemetry.temperatureCelsius,
                pingMs = lastPingMs,
            )
            _uiState.update { it.copy(statusMessage = "Ongoing Control Shade posted") }
        }
    }

    fun handleShadeAction(action: ShadeAction) {
        val ctx = getApplication<Application>()
        when (action) {
            ShadeAction.RECORD_TOGGLE -> {
                val rec = GameShadeBus.snapshot.value.isRecording
                _uiState.update {
                    it.copy(statusMessage = if (rec) "Recording timer active (confirm OS MediaProjection prompt)" else "Recording stopped")
                }
            }
            ShadeAction.SCREENSHOT -> {
                GameShadeBus.update { it.copy(statusLine = "Use Power+Vol Down or QS tile to capture screenshot") }
                GameShadeService.refresh(ctx)
                _uiState.update { it.copy(statusMessage = "Screenshot trigger noted (Android restricts silent capture)") }
            }
            ShadeAction.RAM_TRIM -> {
                viewModelScope.launch {
                    val freed = service.trimMemoryCaches()
                    val label = String.format(Locale.US, "Freed %.1f MB", freed)
                    GameShadeBus.update { it.copy(ramFreedText = label, statusLine = "RAM trimmed ($label)") }
                    GameShadeService.refresh(ctx)
                    _uiState.update { it.copy(statusMessage = "Shade RAM Trim: $label") }
                }
            }
            ShadeAction.BG_KILLER -> {
                viewModelScope.launch {
                    val count = adbEngine.stopSelectedApps()
                    GameShadeBus.update { it.copy(statusLine = "BG Killer processed $count app(s)") }
                    GameShadeService.refresh(ctx)
                    _uiState.update { it.copy(statusMessage = "BG Killer processed $count whitelisted app(s)") }
                }
            }
            ShadeAction.FPS_READOUT -> {
                viewModelScope.launch {
                    val pkg = _uiState.value.focusedPackageName ?: _uiState.value.lastPlayedPackageName ?: return@launch
                    val stats = adbEngine.sampleGfxInfo(pkg)
                    val summary = if (stats.avgFps != null) String.format(Locale.US, "%.0f FPS (1%% %.0f)", stats.avgFps, stats.low1PercentFps ?: 0f)
                    else "UID 2000 req."
                    GameShadeBus.update { it.copy(fpsSummary = summary, statusLine = "Frame-pacing: $summary") }
                    GameShadeService.refresh(ctx)
                    _uiState.update { it.copy(statusMessage = "Frame-pacing: $summary") }
                }
            }
            ShadeAction.COOLDOWN_5M -> {
                startCooldownTimer(5)
                val hot = _uiState.value.telemetry.temperatureCelsius >= 42f
                GameShadeBus.update {
                    it.copy(
                        cooldownActive = true,
                        tempC = _uiState.value.telemetry.temperatureCelsius,
                        statusLine = if (hot) "Thermal alert ≥42°C • 5m cooldown running" else "5m cooldown timer started",
                    )
                }
                GameShadeService.refresh(ctx)
            }
            ShadeAction.DND_TOGGLE -> {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                if (nm.isNotificationPolicyAccessGranted) {
                    val nextOn = nm.currentInterruptionFilter == android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                    nm.setInterruptionFilter(
                        if (nextOn) android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        else android.app.NotificationManager.INTERRUPTION_FILTER_ALL,
                    )
                    GameShadeBus.update { it.copy(isDndOn = nextOn, statusLine = if (nextOn) "DND enabled" else "DND disabled") }
                    GameShadeService.refresh(ctx)
                } else {
                    bridge.openDndSettings()
                    _uiState.update { it.copy(statusMessage = "Grant Do Not Disturb access to toggle directly") }
                }
            }
            ShadeAction.BRIGHTNESS_LOCK -> {
                bridge.openDisplaySettings()
                _uiState.update { it.copy(statusMessage = "Opened Display & Timeout settings") }
            }
            ShadeAction.ORIENTATION_TOGGLE -> {
                val next = when (_uiState.value.preferences.orientationLock) {
                    OrientationLock.AUTO -> OrientationLock.LANDSCAPE
                    OrientationLock.LANDSCAPE -> OrientationLock.PORTRAIT
                    OrientationLock.PORTRAIT -> OrientationLock.AUTO
                }
                setOrientationLock(next)
                GameShadeBus.update { it.copy(orientationLabel = next.label, statusLine = "Orientation lock: ${next.label}") }
                GameShadeService.refresh(ctx)
            }
            ShadeAction.PING_CLOUDFLARE -> {
                runPingJitterTest(showNotice = true)
                GameShadeBus.update { it.copy(pingMs = lastPingMs, statusLine = "Probing 1.1.1.1 latency…") }
                GameShadeService.refresh(ctx)
            }
            ShadeAction.ANIM_FLIP -> {
                val cur = adbEngine.state.value.currentScales.windowScale
                val target = if (cur == 0f) AnimationScales(1f, 1f, 1f) else AnimationScales(0f, 0f, 0f)
                val label = if (target.windowScale == 0f) "0x" else "1.0x"
                applyAnimationPreset(target)
                GameShadeBus.update { it.copy(animScaleLabel = label, statusLine = "Animation scale: $label") }
                GameShadeService.refresh(ctx)
            }
            ShadeAction.PANIC_RESTORE -> panicRestoreAll()
        }
    }

    fun openDndSettings() = bridge.openDndSettings()
    fun openDisplaySettings() = bridge.openDisplaySettings()
    fun openDnsSettings() = bridge.openDnsSettings()
    fun openBatteryOptSettings() = bridge.openBatteryOptSettings()
    fun openGameBatteryOptimization(pkg: String?) = bridge.openAppBatteryOptSettings(pkg)
    fun openPointerSpeedSettings() = bridge.openPointerSpeedSettings()
    fun openDataSaverSettings() = bridge.openDataSaverSettings()
    fun openSyncSettings() = bridge.openSyncSettings()
    fun openStorageSettings() = bridge.openStorageSettings()
    fun openAccessibilitySettings() = bridge.openAccessibilitySettings()
    fun openOverlaySettings() = bridge.openOverlaySettings()
    fun openGestureNavSettings() = bridge.openGestureNavSettings()
    fun openWirelessDebugging() = adbEngine.openWirelessDebuggingSettings()
    fun playClickSound(view: View?) = service.playSoftClick(view, _uiState.value.preferences.softClickSounds)

    private fun updatePrefs(transform: (LauncherPreferences) -> LauncherPreferences) {
        _uiState.update { s ->
            val next = transform(s.preferences)
            storage.savePreferences(next)
            s.copy(preferences = next)
        }
    }
}
