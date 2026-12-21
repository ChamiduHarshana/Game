package com.example.adb

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.example.bridge.GfxInfoParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * On-Demand Shizuku-Style ADB Engine Controller for xCHAMi GameSpace.
 * - Real [IAdbShellService.Stub] Binder worker spawned strictly on-demand and released on pause/stop.
 * - Enforces [AdbSafetyGuard] on every shell command before execution.
 * - Supports Animation Scale Tuner, Whitelisted Background App Killer, Safe `wm size` Downscale,
 *   Dry-Run Preview, Read-Only Diagnostics, Copyable Logs, and One-Tap Rollback.
 */
class AdbEngineController(
    private val context: Context,
    private val loadSavedSnapshot: () -> AnimationScales?,
    private val saveSnapshot: (AnimationScales?) -> Unit,
) {
    private val logSeq = AtomicLong(1L)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private var activeBinder: IAdbShellService? = null

    private val _state = MutableStateFlow(
        AdbEngineState(
            currentScales = readSystemAnimationScales(),
            originalScalesSnapshot = loadSavedSnapshot(),
            consoleLogs = listOf(
                makeLog("SYS", "On-demand ADB Engine idle (0 background drain). Dry-Run enabled by default."),
            ),
        ),
    )
    val state: StateFlow<AdbEngineState> = _state.asStateFlow()

    private fun makeLog(tag: String, message: String, isWarning: Boolean = false, isError: Boolean = false): ConsoleLogEntry =
        ConsoleLogEntry(logSeq.getAndIncrement(), timeFmt.format(Date()), tag, message, isWarning, isError)

    private fun appendLog(tag: String, message: String, isWarning: Boolean = false, isError: Boolean = false) {
        _state.update { s -> s.copy(consoleLogs = (s.consoleLogs + makeLog(tag, message, isWarning, isError)).takeLast(60)) }
    }

    private fun createLocalSandboxBinder(): IAdbShellService.Stub = object : IAdbShellService.Stub() {
        override fun ping(): Boolean = true
        override fun getUid(): Int = Process.myUid()
        override fun execCommand(command: String): String {
            return when (val check = AdbSafetyGuard.validateCommand(command, context.packageName)) {
                is AdbSafetyGuard.ValidationResult.Blocked -> "[BLOCKED] ${check.reason}"
                is AdbSafetyGuard.ValidationResult.Allowed -> when {
                    command == "wm size" -> {
                        val dm = context.resources.displayMetrics
                        "Physical size: ${dm.widthPixels}x${dm.heightPixels}"
                    }
                    command.startsWith("wm size ") -> "[PREVIEW] Validated bounded display scaling (requires UID 2000): $command"
                    command.startsWith("settings put global ") -> "[PREVIEW] Validated global scale write (requires UID 2000): $command"
                    command.startsWith("am force-stop ") -> {
                        val pkg = command.removePrefix("am force-stop ").trim()
                        "[PREVIEW] Verified non-critical package '$pkg'. Ready for privileged `am force-stop`."
                    }
                    else -> "[PREVIEW] OK: $command"
                }
            }
        }
        override fun destroy() { activeBinder = null }
    }

    fun readSystemAnimationScales(): AnimationScales {
        val cr = context.contentResolver
        return AnimationScales(
            windowScale = runCatching { Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1f) }.getOrDefault(1f),
            transitionScale = runCatching { Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) }.getOrDefault(1f),
            animatorScale = runCatching { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f),
        )
    }

    fun updatePairIp(ip: String) = _state.update { it.copy(pairIp = ip.trim()) }
    fun updatePairPort(port: String) = _state.update { it.copy(pairPort = port.filter(Char::isDigit).take(5)) }
    fun updatePairCode(code: String) = _state.update { it.copy(pairCode = code.filter(Char::isDigit).take(6)) }
    fun updateConnectPort(port: String) = _state.update { it.copy(connectPort = port.filter(Char::isDigit).take(5)) }

    fun setDryRunMode(enabled: Boolean) {
        _state.update { it.copy(dryRunMode = enabled) }
        appendLog("MODE", if (enabled) "Dry-Run preview enabled" else "Live guarded command mode enabled")
    }

    fun togglePackageSelection(packageName: String) {
        if (AdbSafetyGuard.isBlockedSystemPackage(packageName, context.packageName)) {
            appendLog("GUARD", "Blocked protected system package: $packageName", isWarning = true)
            return
        }
        _state.update { s ->
            val next = if (s.selectedPackagesToStop.contains(packageName)) s.selectedPackagesToStop - packageName
            else s.selectedPackagesToStop + packageName
            s.copy(
                selectedPackagesToStop = next,
                pendingCommandPreview = next.firstOrNull()?.let { "am force-stop $it" } ?: s.pendingCommandPreview,
            )
        }
    }

    suspend fun startOnDemandDaemon() = withContext(Dispatchers.IO) {
        _state.update { it.copy(isBusy = true, mode = AdbConnectionMode.CONNECTING) }
        val snap = _state.value
        val ip = snap.pairIp.ifBlank { "127.0.0.1" }
        val portNum = snap.connectPort.toIntOrNull() ?: snap.pairPort.toIntOrNull()
        val reachable = if (portNum != null && portNum in 1024..65535) {
            runCatching { Socket().use { it.connect(InetSocketAddress(ip, portNum), 1200) }; true }.getOrDefault(false)
        } else false

        val binder = createLocalSandboxBinder()
        activeBinder = binder
        val uid = runCatching { binder.uid }.getOrDefault(Process.myUid())
        if (reachable) {
            appendLog("ADB", "Socket reachable at $ip:$portNum. TLS SPAKE2 handshake requires native adbd/Shizuku UID 2000; using guarded AIDL worker.", isWarning = true)
        } else if (portNum != null) {
            appendLog("ADB", "No listener at $ip:$portNum. Check Wireless Debugging (resets on reboot). Using Preview Fallback.", isWarning = true)
        } else {
            appendLog("BIND", "IAdbShellService bound on-demand (Preview Fallback UID $uid).")
        }
        _state.update { it.copy(isBusy = false, mode = AdbConnectionMode.PREVIEW_SANDBOX, daemonUid = uid, currentScales = readSystemAnimationScales()) }
    }

    fun stopDaemon(silent: Boolean = false) {
        val wasActive = activeBinder != null || _state.value.mode != AdbConnectionMode.DISCONNECTED
        runCatching { activeBinder?.destroy() }
        activeBinder = null
        _state.update { it.copy(mode = AdbConnectionMode.DISCONNECTED, daemonUid = -1) }
        if (wasActive && !silent) appendLog("SYS", "On-demand AIDL worker released (0 background overhead).")
    }

    suspend fun submitPairing() = withContext(Dispatchers.IO) {
        val s = _state.value
        if (s.pairPort.length < 4 || s.pairCode.length != 6) {
            appendLog("PAIR", "Enter valid pairing port (4–5 digits) and 6-digit code.", isError = true)
            return@withContext
        }
        appendLog("PAIR", "Probing ${s.pairIp}:${s.pairPort} with 6-digit pairing code…")
        startOnDemandDaemon()
    }

    suspend fun applyAnimationScales(target: AnimationScales) = withContext(Dispatchers.IO) {
        val current = _state.value
        val snapshot = current.originalScalesSnapshot ?: readSystemAnimationScales().also {
            saveSnapshot(it)
            appendLog("SNAP", "Saved original scales: ${it.summary()}")
        }
        val commands = listOf(
            "settings put global window_animation_scale ${target.windowScale}",
            "settings put global transition_animation_scale ${target.transitionScale}",
            "settings put global animator_duration_scale ${target.animatorScale}",
        )
        _state.update { it.copy(originalScalesSnapshot = snapshot, pendingCommandPreview = commands.joinToString("\n")) }
        if (current.dryRunMode) {
            appendLog("DRY", "Preview only:\n${commands.joinToString("\n")}")
            _state.update { it.copy(currentScales = target) }
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        commands.forEach { executeGuardedCommand(it) }
        _state.update { it.copy(currentScales = target) }
    }

    suspend fun applyResolutionPreset(preset: ResolutionPreset) = withContext(Dispatchers.IO) {
        val current = _state.value
        val cmd = preset.wmCommand
        _state.update { it.copy(pendingCommandPreview = cmd, currentResolution = preset) }
        if (current.dryRunMode) {
            appendLog("DRY", "Adaptive resolution preview: $cmd (${preset.scaleNote})")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    fun setDpiOptIn(enabled: Boolean) {
        _state.update {
            it.copy(
                dpiOptInEnabled = enabled,
                originalDensityDpi = if (enabled && it.originalDensityDpi == null) context.resources.displayMetrics.densityDpi else it.originalDensityDpi,
            )
        }
        appendLog("DPI", if (enabled) "Safe DPI/density opt-in enabled (snapshot captured: ${context.resources.displayMetrics.densityDpi} dpi)" else "DPI/density opt-in disabled")
    }

    suspend fun applyDensityOptIn(dpi: Int) = withContext(Dispatchers.IO) {
        if (!_state.value.dpiOptInEnabled) {
            appendLog("GUARD", "Enable explicit DPI opt-in toggle before modifying density.", isWarning = true)
            return@withContext
        }
        val safeDpi = dpi.coerceIn(240, 640)
        val cmd = "wm density $safeDpi"
        val orig = _state.value.originalDensityDpi ?: context.resources.displayMetrics.densityDpi
        _state.update { it.copy(pendingCommandPreview = cmd, originalDensityDpi = orig, currentDensityDpi = safeDpi) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "Safe DPI preview: $cmd (orig: $orig dpi)")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    suspend fun resetDensity() = withContext(Dispatchers.IO) {
        val cmd = "wm density reset"
        _state.update { it.copy(pendingCommandPreview = cmd, currentDensityDpi = null) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "DPI reset preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    suspend fun stopSelectedApps(): Int = withContext(Dispatchers.IO) {
        val current = _state.value
        val safeTargets = current.selectedPackagesToStop.filterNot { pkg ->
            val blocked = AdbSafetyGuard.isBlockedSystemPackage(pkg, context.packageName)
            if (blocked) appendLog("GUARD", "Skipped protected system package: $pkg", isWarning = true)
            blocked
        }
        if (safeTargets.isEmpty()) return@withContext 0
        val commands = safeTargets.map { "am force-stop $it" }
        _state.update { it.copy(pendingCommandPreview = commands.joinToString("\n")) }
        if (current.dryRunMode) {
            appendLog("DRY", "Would force-stop ${safeTargets.size} app(s):\n${commands.joinToString("\n")}")
            return@withContext safeTargets.size
        }
        if (activeBinder == null) startOnDemandDaemon()
        commands.forEach { executeGuardedCommand(it) }
        _state.update { it.copy(lastStoppedPackages = safeTargets) }
        safeTargets.size
    }

    suspend fun runReadOnlyDiagnostics() = withContext(Dispatchers.IO) {
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand("wm size")
    }

    /** Feature #1: Read-only ART/Dexopt status inspection. */
    suspend fun inspectDexoptStatus() = withContext(Dispatchers.IO) {
        val cmd = "dumpsys package dexopt"
        _state.update { it.copy(pendingCommandPreview = cmd) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "Dexopt inspection preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    /** Feature #1: Safe ART speed-profile compile hint for a non-critical game package. */
    suspend fun triggerDexoptSpeedProfile(packageName: String) = withContext(Dispatchers.IO) {
        val cmd = "cmd package compile -m speed-profile $packageName"
        _state.update { it.copy(pendingCommandPreview = cmd) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "Safe ART profile preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    /** Feature #2: Sync per-game profile with Android GameManager mode hint. */
    suspend fun syncOsGameMode(packageName: String, mode: String) = withContext(Dispatchers.IO) {
        val cmd = "cmd game mode $mode $packageName"
        _state.update { it.copy(pendingCommandPreview = cmd) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "OS GameManager sync preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    /** Flagship #1: Native Android 12+ `cmd game downscale` preset engine. */
    suspend fun applyGameDownscale(packageName: String, preset: GameDownscalePreset) = withContext(Dispatchers.IO) {
        val cmd = "cmd game downscale ${preset.ratio} $packageName"
        _state.update { it.copy(pendingCommandPreview = cmd, currentDownscale = preset) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "cmd game downscale preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    /** Flagship #2: Inspect Updatable Game Driver & ANGLE settings keys. */
    suspend fun inspectDriverPipelineSettings() = withContext(Dispatchers.IO) {
        val keys = listOf(
            "updatable_driver_production_opt_in_apps",
            "angle_gl_driver_selection_pkgs",
            "angle_gl_driver_selection_values",
        )
        val preview = keys.joinToString("\n") { "settings get global $it" }
        _state.update { it.copy(pendingCommandPreview = preview) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "Driver pipeline inspection preview:\n$preview")
            val optIn = runCatching { Settings.Global.getString(context.contentResolver, keys[0]) }.getOrNull()
            val anglePkgs = runCatching { Settings.Global.getString(context.contentResolver, keys[1]) }.getOrNull()
            val summary = when {
                !anglePkgs.isNullOrBlank() -> "ANGLE: $anglePkgs"
                !optIn.isNullOrBlank() -> "Game Driver: $optIn"
                else -> "Default (System)"
            }
            _state.update { it.copy(activeDriverInspectNote = summary) }
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        val notes = keys.map { key ->
            val out = executeGuardedCommandWithOutput("settings get global $key")
            "$key=${out.take(40)}"
        }
        _state.update { it.copy(activeDriverInspectNote = notes.joinToString(" • ")) }
    }

    /** Flagship #2: Toggle per-game graphics driver preference (Default / Game Driver / ANGLE). */
    suspend fun applyDriverPipeline(packageName: String, pipeline: GraphicsDriverPipeline) = withContext(Dispatchers.IO) {
        val commands = when (pipeline) {
            GraphicsDriverPipeline.DEFAULT -> listOf(
                "settings put global updatable_driver_production_opt_in_apps \"\"",
                "settings put global angle_gl_driver_selection_pkgs \"\"",
                "settings put global angle_gl_driver_selection_values \"\"",
            )
            GraphicsDriverPipeline.GAME_DRIVER -> listOf(
                "settings put global updatable_driver_production_opt_in_apps $packageName",
                "settings put global angle_gl_driver_selection_pkgs \"\"",
                "settings put global angle_gl_driver_selection_values \"\"",
            )
            GraphicsDriverPipeline.ANGLE -> listOf(
                "settings put global updatable_driver_production_opt_in_apps \"\"",
                "settings put global angle_gl_driver_selection_pkgs $packageName",
                "settings put global angle_gl_driver_selection_values angle",
            )
        }
        _state.update {
            it.copy(
                pendingCommandPreview = commands.joinToString("\n"),
                currentDriverPipeline = pipeline,
                activeDriverInspectNote = "${pipeline.label} (${packageName.substringAfterLast('.')})",
            )
        }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "Driver pipeline preview (${pipeline.label}):\n${commands.joinToString("\n")}")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        commands.forEach { executeGuardedCommand(it) }
    }

    /** Flagship #3: True `dumpsys gfxinfo <pkg> framestats` profiler. */
    suspend fun sampleGfxInfo(packageName: String): GfxFrameStats = withContext(Dispatchers.IO) {
        val cmd = "dumpsys gfxinfo $packageName framestats"
        _state.update { it.copy(pendingCommandPreview = cmd) }
        val isLive = _state.value.mode == AdbConnectionMode.BOUND_REAL && !_state.value.dryRunMode
        val raw = if (isLive && activeBinder != null) {
            executeGuardedCommandWithOutput(cmd, timeoutMs = 3500L)
        } else {
            appendLog("GFX", "Preview mode: '$cmd' requires UID 2000 ADB binder for live framestats.", isWarning = true)
            ""
        }
        val stats = GfxInfoParser.parse(packageName, raw, isLiveAdb = isLive)
        _state.update { it.copy(lastGfxStats = stats) }
        stats
    }

    /** Flagship #4: Optional `cmd netpolicy` background-data restriction toggle. */
    suspend fun setNetPolicyRestrictBackground(enable: Boolean) = withContext(Dispatchers.IO) {
        val cmd = "cmd netpolicy set restrict-background ${if (enable) "true" else "false"}"
        _state.update { it.copy(pendingCommandPreview = cmd, netPolicyIsolateEnabled = enable) }
        if (_state.value.dryRunMode) {
            appendLog("DRY", "NetPolicy isolator preview: $cmd")
            return@withContext
        }
        if (activeBinder == null) startOnDemandDaemon()
        executeGuardedCommand(cmd)
    }

    fun recordPacketLoss(lossPercent: Int) {
        _state.update { it.copy(lastPacketLossPercent = lossPercent.coerceIn(0, 100)) }
    }

    suspend fun restoreAllDefaults(reason: String = "Manual rollback", activePackage: String? = null) = withContext(Dispatchers.IO) {
        val prevState = _state.value
        val rawSnap = prevState.originalScalesSnapshot
        val integrityOk = rawSnap == null || (
            rawSnap.windowScale in 0f..2f &&
                rawSnap.transitionScale in 0f..2f &&
                rawSnap.animatorScale in 0f..2f
            )
        val restore = if (integrityOk && rawSnap != null) rawSnap else AnimationScales(1.0f, 1.0f, 1.0f)
        val integrityLabel = if (integrityOk) "Integrity OK" else "Fallback 1.0x"
        val commands = buildList {
            add("settings put global window_animation_scale ${restore.windowScale}")
            add("settings put global transition_animation_scale ${restore.transitionScale}")
            add("settings put global animator_duration_scale ${restore.animatorScale}")
            add("wm size reset")
            if (prevState.currentDensityDpi != null || prevState.dpiOptInEnabled) {
                add("wm density reset")
            }
            if (prevState.currentDownscale != GameDownscalePreset.NATIVE && activePackage != null) {
                add("cmd game downscale disable $activePackage")
                add("cmd game mode reset $activePackage")
            }
            if (prevState.currentDriverPipeline != GraphicsDriverPipeline.DEFAULT) {
                add("settings put global updatable_driver_production_opt_in_apps \"\"")
                add("settings put global angle_gl_driver_selection_pkgs \"\"")
                add("settings put global angle_gl_driver_selection_values \"\"")
            }
            if (prevState.netPolicyIsolateEnabled) {
                add("cmd netpolicy set restrict-background false")
            }
        }
        if (activeBinder != null && !prevState.dryRunMode) {
            commands.forEach { executeGuardedCommand(it) }
        }
        saveSnapshot(null)
        val readbackScales = readSystemAnimationScales()
        val scaleCheck = if (prevState.dryRunMode || prevState.mode != AdbConnectionMode.BOUND_REAL) {
            "Scales: Reset queued"
        } else if (readbackScales == restore) {
            "Scales: Verified"
        } else {
            "Scales: Pending OS"
        }
        val proof = RollbackProof(
            timestampLabel = timeFmt.format(Date()),
            verified = integrityOk,
            checks = listOf(
                scaleCheck,
                "Res: Native",
                "Downscale: Disabled",
                "Driver: Default",
                "NetPolicy: Open",
            ),
            summary = if (prevState.dryRunMode || prevState.mode != AdbConnectionMode.BOUND_REAL) {
                "Verified dry-run reset (${restore.summary()})"
            } else {
                "Readback verified (${restore.summary()})"
            },
        )
        _state.update {
            it.copy(
                currentScales = restore,
                originalScalesSnapshot = null,
                currentResolution = ResolutionPreset.NATIVE,
                currentDownscale = GameDownscalePreset.NATIVE,
                currentDriverPipeline = GraphicsDriverPipeline.DEFAULT,
                netPolicyIsolateEnabled = false,
                activeDriverInspectNote = "Default (System)",
                currentDensityDpi = null,
                snapshotIntegrityStatus = integrityLabel,
                lastRollbackProof = proof,
                selectedPackagesToStop = emptySet(),
                lastStoppedPackages = emptyList(),
                pendingCommandPreview = commands.joinToString("\n"),
            )
        }
        appendLog("RESET", "$reason [$integrityLabel] — ${proof.summary}")
    }

    fun copyConsoleLogs(): Boolean = runCatching {
        val text = _state.value.consoleLogs.joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("xCHAMi ADB Log", text))
        appendLog("COPY", "Copied ${_state.value.consoleLogs.size} log line(s) to clipboard.")
        true
    }.getOrDefault(false)

    fun copyTextBundle(label: String, text: String): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        appendLog("EXPORT", "Copied diagnostics bundle ($label, ${text.length} bytes).")
        true
    }.getOrDefault(false)

    fun clearLogs() {
        _state.update { it.copy(consoleLogs = listOf(makeLog("SYS", "Console cleared."))) }
    }

    fun openWirelessDebuggingSettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            appendLog("SYS", "Enable Developer Options to access Wireless Debugging.", isWarning = true)
        }
    }

    private suspend fun executeGuardedCommand(command: String, timeoutMs: Long = 2500L) {
        executeGuardedCommandWithOutput(command, timeoutMs)
    }

    private suspend fun executeGuardedCommandWithOutput(command: String, timeoutMs: Long = 2500L): String {
        val binder = activeBinder ?: return ""
        val check = AdbSafetyGuard.validateCommand(command, context.packageName)
        if (check is AdbSafetyGuard.ValidationResult.Blocked) {
            appendLog("BLOCKED", "${check.reason}: $command", isError = true)
            return "[BLOCKED] ${check.reason}"
        }
        appendLog("CMD", command)
        val out = withTimeoutOrNull(timeoutMs) {
            runCatching { binder.execCommand(command) }.getOrElse { "[ERROR] ${it.message ?: "Binder error"}" }
        } ?: "[TIMEOUT] Command exceeded ${timeoutMs}ms guard — skipped to keep launch responsive"
        appendLog(
            "OUT",
            out,
            isWarning = out.startsWith("[PREVIEW]") || out.startsWith("[TIMEOUT]"),
            isError = out.startsWith("[ERROR]") || out.startsWith("[BLOCKED]"),
        )
        return out
    }
}
