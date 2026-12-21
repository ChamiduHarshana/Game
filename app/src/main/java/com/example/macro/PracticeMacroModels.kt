package com.example.macro

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class MacroStepType(val id: String, val label: String) {
    TAP("tap", "Tap"),
    HOLD_RELEASE("hold_release", "Hold"),
    SWIPE("swipe", "Swipe");

    companion object {
        fun fromId(id: String): MacroStepType = entries.firstOrNull { it.id == id } ?: TAP
    }
}

enum class MacroDelayPreset(
    val id: String,
    val label: String,
    val multiplier: Float,
    val defaultDelayMs: Long,
) {
    FAST("fast", "Fast", 0.7f, 160L),
    BALANCED("balanced", "Balanced", 1.0f, 320L),
    SAFE("safe", "Safe", 1.5f, 520L);

    companion object {
        fun fromId(id: String): MacroDelayPreset = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class MacroVolumeTrigger(val id: String, val label: String) {
    NONE("none", "Off"),
    VOLUME_UP("vol_up", "Vol +"),
    VOLUME_DOWN("vol_down", "Vol -"),
    BOTH("both", "Both");

    companion object {
        fun fromId(id: String): MacroVolumeTrigger = entries.firstOrNull { it.id == id } ?: NONE
    }
}

@Immutable
data class MacroStep(
    val id: String = UUID.randomUUID().toString(),
    val type: MacroStepType = MacroStepType.TAP,
    val xPercent: Float = 50f,
    val yPercent: Float = 50f,
    val endXPercent: Float = 75f,
    val endYPercent: Float = 50f,
    val delayMs: Long = 320L,
    val holdDurationMs: Long = 450L,
    val label: String = "Step",
)

@Immutable
data class MacroProfile(
    val packageName: String = "practice.default",
    val name: String = "Practice Sequence",
    val steps: List<MacroStep> = defaultSteps(),
    val loopCount: Int = 3,
    val maxRuntimeSeconds: Int = 30,
    val jitterEnabled: Boolean = false,
    val delayPreset: MacroDelayPreset = MacroDelayPreset.BALANCED,
    val volumeTrigger: MacroVolumeTrigger = MacroVolumeTrigger.NONE,
    val dryRunPreview: Boolean = true,
    val antiCheatAccepted: Boolean = false,
) {
    companion object {
        fun defaultSteps(): List<MacroStep> = listOf(
            MacroStep(
                type = MacroStepType.TAP,
                xPercent = 24f,
                yPercent = 66f,
                delayMs = 280L,
                holdDurationMs = 80L,
                label = "Tap A",
            ),
            MacroStep(
                type = MacroStepType.HOLD_RELEASE,
                xPercent = 52f,
                yPercent = 48f,
                delayMs = 340L,
                holdDurationMs = 600L,
                label = "Charge",
            ),
            MacroStep(
                type = MacroStepType.SWIPE,
                xPercent = 30f,
                yPercent = 30f,
                endXPercent = 78f,
                endYPercent = 36f,
                delayMs = 300L,
                holdDurationMs = 360L,
                label = "Sweep",
            ),
        )
    }
}

@Immutable
data class MacroRuntimeState(
    val isArmed: Boolean = false,
    val isRunning: Boolean = false,
    val activeStepIndex: Int = -1,
    val currentLoop: Int = 0,
    val elapsedSeconds: Int = 0,
    val lastStopReason: String? = null,
    val executionModeNote: String = "Dry-Run Practice Preview (Safe Fallback)",
    val recentEvents: List<String> = emptyList(),
)

object MacroJsonCodec {
    fun toJson(profile: MacroProfile): String {
        val stepsArr = JSONArray()
        profile.steps.forEach { s ->
            stepsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("type", s.type.id)
                    put("xPercent", s.xPercent.toDouble())
                    put("yPercent", s.yPercent.toDouble())
                    put("endXPercent", s.endXPercent.toDouble())
                    put("endYPercent", s.endYPercent.toDouble())
                    put("delayMs", s.delayMs)
                    put("holdDurationMs", s.holdDurationMs)
                    put("label", s.label)
                },
            )
        }
        return JSONObject().apply {
            put("schema", "xchami_practice_macro_v1")
            put("packageName", profile.packageName)
            put("name", profile.name)
            put("loopCount", profile.loopCount)
            put("maxRuntimeSeconds", profile.maxRuntimeSeconds)
            put("jitterEnabled", profile.jitterEnabled)
            put("delayPreset", profile.delayPreset.id)
            put("volumeTrigger", profile.volumeTrigger.id)
            put("dryRunPreview", true)
            put("steps", stepsArr)
        }.toString(2)
    }

    fun fromJson(raw: String, fallbackPackage: String): MacroProfile? {
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("steps") ?: JSONArray()
            val parsedSteps = buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    add(
                        MacroStep(
                            id = s.optString("id").ifBlank { UUID.randomUUID().toString() },
                            type = MacroStepType.fromId(s.optString("type", "tap")),
                            xPercent = s.optDouble("xPercent", 50.0).toFloat().coerceIn(2f, 98f),
                            yPercent = s.optDouble("yPercent", 50.0).toFloat().coerceIn(2f, 98f),
                            endXPercent = s.optDouble("endXPercent", 75.0).toFloat().coerceIn(2f, 98f),
                            endYPercent = s.optDouble("endYPercent", 50.0).toFloat().coerceIn(2f, 98f),
                            delayMs = s.optLong("delayMs", 320L).coerceIn(40L, 5000L),
                            holdDurationMs = s.optLong("holdDurationMs", 450L).coerceIn(50L, 4000L),
                            label = s.optString("label", "Step ${i + 1}").take(20),
                        ),
                    )
                }
            }
            MacroProfile(
                packageName = obj.optString("packageName").ifBlank { fallbackPackage },
                name = obj.optString("name", "Imported Practice Macro").take(36),
                steps = parsedSteps.ifEmpty { MacroProfile.defaultSteps() },
                loopCount = obj.optInt("loopCount", 3).coerceIn(1, 50),
                maxRuntimeSeconds = obj.optInt("maxRuntimeSeconds", 30).coerceIn(5, 120),
                jitterEnabled = obj.optBoolean("jitterEnabled", false),
                delayPreset = MacroDelayPreset.fromId(obj.optString("delayPreset", "balanced")),
                volumeTrigger = MacroVolumeTrigger.fromId(obj.optString("volumeTrigger", "none")),
                dryRunPreview = true,
                // Always require fresh Anti-Cheat confirmation on imported profiles
                antiCheatAccepted = false,
            )
        }.getOrNull()
    }
}
