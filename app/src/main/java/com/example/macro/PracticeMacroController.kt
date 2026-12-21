package com.example.macro

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Strictly Offline / Single-Player Practice Macro Engine.
 * - Executes honest Dry-Run Simulation Previews by default (stock Android safe — never bypasses
 *   AccessibilityService consent or weakens AdbSafetyGuard).
 * - Includes mandatory anti-cheat acknowledgement gate, loop + max-runtime auto-stop guard,
 *   optional ±15% timing jitter, Volume+/Volume- trigger bindings, per-game JSON persistence,
 *   and instant kill-switch on manual stop, onPause, or ACTION_SCREEN_OFF.
 */
class PracticeMacroController(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var runJob: Job? = null
    private var profilesMap: MutableMap<String, MacroProfile> = loadAllProfiles().toMutableMap()

    private val _activeProfile = MutableStateFlow(profilesMap[DEFAULT_PKG] ?: MacroProfile(packageName = DEFAULT_PKG))
    val activeProfile: StateFlow<MacroProfile> = _activeProfile.asStateFlow()

    private val _runtime = MutableStateFlow(MacroRuntimeState())
    val runtime: StateFlow<MacroRuntimeState> = _runtime.asStateFlow()

    fun selectPackage(packageName: String?) {
        val pkg = packageName?.takeIf { it.isNotBlank() } ?: DEFAULT_PKG
        if (_activeProfile.value.packageName == pkg) return
        if (_runtime.value.isRunning) killNow("Switched game profile")
        val next = profilesMap[pkg] ?: MacroProfile(packageName = pkg, name = "Practice • ${pkg.substringAfterLast('.')}")
        _activeProfile.value = next
    }

    fun updateProfile(transform: (MacroProfile) -> MacroProfile) {
        val updated = transform(_activeProfile.value)
        _activeProfile.value = updated
        profilesMap[updated.packageName] = updated
        persistAllProfiles()
    }

    fun addStep(type: MacroStepType) {
        updateProfile { profile ->
            if (profile.steps.size >= 12) return@updateProfile profile
            val idx = profile.steps.size + 1
            val defaultDelay = profile.delayPreset.defaultDelayMs
            val step = when (type) {
                MacroStepType.TAP -> MacroStep(
                    type = MacroStepType.TAP,
                    xPercent = (20f + (idx * 13f) % 60f),
                    yPercent = (25f + (idx * 11f) % 52f),
                    delayMs = defaultDelay,
                    holdDurationMs = 80L,
                    label = "Tap $idx",
                )
                MacroStepType.HOLD_RELEASE -> MacroStep(
                    type = MacroStepType.HOLD_RELEASE,
                    xPercent = 50f,
                    yPercent = 50f,
                    delayMs = defaultDelay,
                    holdDurationMs = 650L,
                    label = "Hold $idx",
                )
                MacroStepType.SWIPE -> MacroStep(
                    type = MacroStepType.SWIPE,
                    xPercent = 28f,
                    yPercent = 60f,
                    endXPercent = 76f,
                    endYPercent = 36f,
                    delayMs = defaultDelay,
                    holdDurationMs = 360L,
                    label = "Swipe $idx",
                )
            }
            profile.copy(steps = profile.steps + step)
        }
    }

    fun updateStep(stepId: String, transform: (MacroStep) -> MacroStep) {
        updateProfile { profile ->
            profile.copy(steps = profile.steps.map { if (it.id == stepId) transform(it) else it })
        }
    }

    fun removeStep(stepId: String) {
        updateProfile { profile ->
            if (profile.steps.size <= 1) return@updateProfile profile
            profile.copy(steps = profile.steps.filterNot { it.id == stepId })
        }
    }

    fun setDelayPreset(preset: MacroDelayPreset) {
        updateProfile { profile ->
            profile.copy(
                delayPreset = preset,
                steps = profile.steps.map { it.copy(delayMs = preset.defaultDelayMs) },
            )
        }
        appendEvent("Preset: ${preset.label} (${preset.defaultDelayMs}ms base)")
    }

    fun toggleArmed(): Boolean {
        val profile = _activeProfile.value
        if (!profile.antiCheatAccepted) {
            appendEvent("Confirm Single-Player / Practice notice first")
            _runtime.update { it.copy(lastStopReason = "Anti-cheat confirmation required") }
            return false
        }
        val next = !_runtime.value.isArmed
        _runtime.update {
            it.copy(
                isArmed = next,
                lastStopReason = if (next) null else it.lastStopReason,
            )
        }
        appendEvent(if (next) "Volume trigger ARMED (${profile.volumeTrigger.label})" else "Trigger disarmed")
        return next
    }

    fun onVolumeKeyPressed(isVolumeUp: Boolean): Boolean {
        val rt = _runtime.value
        if (!rt.isArmed && !rt.isRunning) return false
        val trigger = _activeProfile.value.volumeTrigger
        val matches = when (trigger) {
            MacroVolumeTrigger.NONE -> false
            MacroVolumeTrigger.VOLUME_UP -> isVolumeUp
            MacroVolumeTrigger.VOLUME_DOWN -> !isVolumeUp
            MacroVolumeTrigger.BOTH -> true
        }
        if (!matches) return false
        if (rt.isRunning) {
            killNow("Volume key kill-switch")
        } else {
            startDryRun()
        }
        return true
    }

    fun startDryRun() {
        val profile = _activeProfile.value
        if (!profile.antiCheatAccepted) {
            _runtime.update { it.copy(lastStopReason = "Confirm Single-Player / Practice notice first") }
            appendEvent("Blocked: Anti-cheat practice gate not accepted")
            return
        }
        if (profile.steps.isEmpty()) {
            _runtime.update { it.copy(lastStopReason = "Add at least one step") }
            return
        }

        runJob?.cancel()
        val startRealtimeMs = SystemClock.elapsedRealtime()
        val maxRuntimeMs = profile.maxRuntimeSeconds.coerceIn(5, 120) * 1000L
        val targetLoops = profile.loopCount.coerceIn(1, 50)

        _runtime.update {
            it.copy(
                isRunning = true,
                activeStepIndex = -1,
                currentLoop = 1,
                elapsedSeconds = 0,
                lastStopReason = null,
            )
        }
        appendEvent("Started dry-run (${targetLoops}× • max ${profile.maxRuntimeSeconds}s)")

        runJob = scope.launch {
            var completedReason = "Completed $targetLoops loop(s)"
            try {
                for (loop in 1..targetLoops) {
                    if (!isActive) break
                    _runtime.update { it.copy(currentLoop = loop) }

                    for ((index, step) in profile.steps.withIndex()) {
                        if (!isActive) break
                        val elapsedMs = SystemClock.elapsedRealtime() - startRealtimeMs
                        if (elapsedMs >= maxRuntimeMs) {
                            completedReason = "Auto-stopped: max runtime (${profile.maxRuntimeSeconds}s)"
                            throw CancellationException(completedReason)
                        }
                        _runtime.update {
                            it.copy(
                                activeStepIndex = index,
                                elapsedSeconds = (elapsedMs / 1000L).toInt(),
                            )
                        }
                        val stepSummary = when (step.type) {
                            MacroStepType.TAP -> "L$loop • Tap (${step.xPercent.toInt()}%, ${step.yPercent.toInt()}%)"
                            MacroStepType.HOLD_RELEASE -> "L$loop • Hold ${step.holdDurationMs}ms (${step.xPercent.toInt()}%, ${step.yPercent.toInt()}%)"
                            MacroStepType.SWIPE -> "L$loop • Swipe (${step.xPercent.toInt()}%,${step.yPercent.toInt()}%)→(${step.endXPercent.toInt()}%,${step.endYPercent.toInt()}%)"
                        }
                        appendEvent(stepSummary)

                        val activeDuration = computeTimingMs(
                            baseMs = if (step.type == MacroStepType.TAP) 120L else step.holdDurationMs,
                            multiplier = profile.delayPreset.multiplier,
                            jitter = profile.jitterEnabled,
                        )
                        delay(activeDuration)

                        val waitAfter = computeTimingMs(
                            baseMs = step.delayMs,
                            multiplier = profile.delayPreset.multiplier,
                            jitter = profile.jitterEnabled,
                        )
                        val remainingMs = maxRuntimeMs - (SystemClock.elapsedRealtime() - startRealtimeMs)
                        if (remainingMs <= 0L) {
                            completedReason = "Auto-stopped: max runtime (${profile.maxRuntimeSeconds}s)"
                            throw CancellationException(completedReason)
                        }
                        delay(waitAfter.coerceAtMost(remainingMs))
                    }
                }
            } catch (ce: CancellationException) {
                completedReason = ce.message?.takeIf { it.isNotBlank() } ?: "Killed immediately"
            } finally {
                val finalSec = ((SystemClock.elapsedRealtime() - startRealtimeMs) / 1000L).toInt()
                _runtime.update {
                    it.copy(
                        isRunning = false,
                        activeStepIndex = -1,
                        elapsedSeconds = finalSec,
                        lastStopReason = completedReason,
                    )
                }
                appendEvent(completedReason)
            }
        }
    }

    fun killNow(reason: String = "Manual instant kill-switch") {
        val wasActive = _runtime.value.isRunning || _runtime.value.isArmed
        runJob?.cancel(CancellationException(reason))
        runJob = null
        _runtime.update {
            it.copy(
                isArmed = false,
                isRunning = false,
                activeStepIndex = -1,
                lastStopReason = reason,
            )
        }
        if (wasActive) appendEvent("STOP: $reason")
    }

    fun onAppPaused() {
        if (_runtime.value.isRunning || _runtime.value.isArmed) {
            killNow("Auto-stopped on app pause")
        }
    }

    fun onScreenOff() {
        if (_runtime.value.isRunning || _runtime.value.isArmed) {
            killNow("Auto-stopped on screen off")
        }
    }

    fun exportActiveProfileJson(): String = MacroJsonCodec.toJson(_activeProfile.value)

    fun importProfileJson(raw: String): Boolean {
        val pkg = _activeProfile.value.packageName
        val parsed = MacroJsonCodec.fromJson(raw, pkg) ?: return false
        val attached = parsed.copy(packageName = pkg)
        _activeProfile.value = attached
        profilesMap[pkg] = attached
        persistAllProfiles()
        appendEvent("Imported '${attached.name}' (${attached.steps.size} steps)")
        return true
    }

    fun shutdown() {
        killNow("Controller shutdown")
        scope.cancel()
    }

    private fun computeTimingMs(baseMs: Long, multiplier: Float, jitter: Boolean): Long {
        val scaled = (baseMs * multiplier).toLong().coerceAtLeast(50L)
        if (!jitter) return scaled
        val variance = (scaled * 0.15f).toLong().coerceAtLeast(10L)
        val delta = Random.nextLong(-variance, variance + 1L)
        return (scaled + delta).coerceAtLeast(45L)
    }

    private fun appendEvent(msg: String) {
        val stamp = timeFmt.format(Date())
        _runtime.update { state ->
            val next = (state.recentEvents + "[$stamp] $msg").takeLast(6)
            state.copy(recentEvents = next)
        }
    }

    private fun loadAllProfiles(): Map<String, MacroProfile> {
        val raw = prefs.getString(KEY_PROFILES_JSON, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { pkg ->
                    val parsed = MacroJsonCodec.fromJson(root.optString(pkg), pkg)
                    if (parsed != null) put(pkg, parsed)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistAllProfiles() {
        val root = JSONObject()
        profilesMap.forEach { (pkg, prof) ->
            root.put(pkg, MacroJsonCodec.toJson(prof))
        }
        prefs.edit().putString(KEY_PROFILES_JSON, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "xchami_practice_macros"
        private const val KEY_PROFILES_JSON = "practice_macro_profiles_json"
        private const val DEFAULT_PKG = "practice.default"
    }
}
