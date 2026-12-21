package com.example.adb

import androidx.compose.runtime.Immutable

enum class AdbConnectionMode(val label: String, val badge: String) {
    DISCONNECTED("Disconnected", "Idle"),
    CONNECTING("Connecting…", "Pairing"),
    BOUND_REAL("ADB Binder Active", "UID 2000"),
    PREVIEW_SANDBOX("Preview Fallback", "Dry-Run / Sim"),
}

enum class OrientationLock(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LANDSCAPE("landscape", "Land"),
    PORTRAIT("portrait", "Port"),
}

enum class ResolutionPreset(val id: String, val label: String, val wmCommand: String, val scaleNote: String) {
    NATIVE("native", "Native", "wm size reset", "100% panel"),
    BALANCED_90("90", "90%", "wm size 972x2160", "Light GPU relief"),
    PERF_80("80", "80%", "wm size 864x1920", "Low-end boost"),
    HD_720("720p", "720p", "wm size 720x1600", "Max headroom"),
}

@Immutable
data class AnimationScales(
    val windowScale: Float = 1.0f,
    val transitionScale: Float = 1.0f,
    val animatorScale: Float = 1.0f,
) {
    val isDefault: Boolean
        get() = windowScale == 1.0f && transitionScale == 1.0f && animatorScale == 1.0f

    fun summary(): String = "Win ${fmt(windowScale)}x • Trans ${fmt(transitionScale)}x • Anim ${fmt(animatorScale)}x"

    private fun fmt(v: Float): String = if (v == 0f) "0" else if (v == 0.5f) "0.5" else "1.0"
}

@Immutable
data class DisplayGraphicsProfile(
    val refreshRateHz: Int = 60,
    val supportedRefreshRates: List<Int> = listOf(60),
    val resolutionLabel: String = "Checking…",
    val thermalStatusLabel: String = "Normal",
    val thermalSeverity: Int = 0, // 0=none, 1=light, 2=moderate, 3=severe+
    val gpuRenderer: String = "Probing…",
    val vulkanLabel: String = "Checking…",
    val driverFamily: String = "System",
)

enum class GameModeTarget(val id: String, val label: String) {
    ECO("battery", "Eco"),
    STANDARD("standard", "Std"),
    PERFORMANCE("performance", "Perf");

    companion object {
        fun fromId(id: String): GameModeTarget = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class GameDownscalePreset(val id: String, val label: String, val ratio: String) {
    NATIVE("native", "Native", "disable"),
    R90("0.9", "0.9x", "0.9"),
    R85("0.85", "0.85x", "0.85"),
    R80("0.8", "0.8x", "0.8"),
    R70("0.7", "0.7x", "0.7");

    companion object {
        fun fromId(id: String): GameDownscalePreset = entries.firstOrNull { it.id == id } ?: NATIVE
    }
}

enum class GraphicsDriverPipeline(val id: String, val label: String) {
    DEFAULT("default", "Default"),
    GAME_DRIVER("game_driver", "Game Driver"),
    ANGLE("angle", "ANGLE");

    companion object {
        fun fromId(id: String): GraphicsDriverPipeline = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

@Immutable
data class GameHardwareProfile(
    val gameMode: GameModeTarget = GameModeTarget.STANDARD,
    val downscale: GameDownscalePreset = GameDownscalePreset.NATIVE,
    val driver: GraphicsDriverPipeline = GraphicsDriverPipeline.DEFAULT,
    val animScales: AnimationScales = AnimationScales(0.5f, 0.5f, 0.5f),
    val whitelistPreset: String = "None",
)

@Immutable
data class GfxFrameStats(
    val packageName: String,
    val sampledAtLabel: String,
    val avgFps: Float? = null,
    val low1PercentFps: Float? = null,
    val jankyPercent: Float? = null,
    val totalFrames: Int = 0,
    val jankyFrames: Int = 0,
    val frameTimesMs: List<Float> = emptyList(),
    val isLiveAdb: Boolean = false,
    val statusNote: String = "Awaiting UID 2000 ADB binder",
)

@Immutable
data class RollbackProof(
    val timestampLabel: String,
    val verified: Boolean,
    val checks: List<String>,
    val summary: String,
)

@Immutable
data class PingJitterResult(
    val avgMs: Int? = null,
    val minMs: Int? = null,
    val maxMs: Int? = null,
    val jitterMs: Int? = null,
    val packetLossPercent: Int = 0,
    val sampleCount: Int = 0,
    val hasLagSpike: Boolean = false,
) {
    val badgeText: String
        get() = when {
            avgMs == null -> "Offline (100% loss)"
            packetLossPercent > 0 && jitterMs != null -> "${avgMs}ms (±${jitterMs}ms • ${packetLossPercent}% loss)"
            jitterMs != null -> "${avgMs}ms (±${jitterMs}ms)"
            else -> "${avgMs}ms"
        }
}

@Immutable
data class BoostReport(
    val timestampLabel: String,
    val ramBeforeMb: Int,
    val ramAfterMb: Int,
    val ramFreedMb: Int,
    val stoppedAppsCount: Int,
    val heapTrimmedMb: Float,
    val pingAvgMs: Int?,
    val jitterMs: Int?,
    val tempBeforeC: Float,
    val tempAfterC: Float,
    val animationSummary: String,
    val resolutionLabel: String,
    val isDryRun: Boolean,
)

@Immutable
data class StutterMarker(
    val timestampLabel: String,
    val cause: String, // "Temp Spike" or "Ping Spike"
    val detail: String,
)

@Immutable
data class PostSessionSummary(
    val packageName: String,
    val timestampLabel: String,
    val peakTempC: Float,
    val maxPingMs: Int?,
    val lagSpikeCount: Int,
    val rollbackStatus: String,
    val thermalCapTriggered: Boolean,
    val durationLabel: String = "—",
    val ramDeltaMb: Int = 0,
    val stutterMarkers: List<StutterMarker> = emptyList(),
    val gfxFrameStats: GfxFrameStats? = null,
    val rollbackProof: RollbackProof? = null,
)

@Immutable
data class FocusSessionSnapshot(
    val activeForPackage: String,
    val savedAtUptimeMillis: Long,
    val originalScales: AnimationScales,
    val originalResolution: ResolutionPreset,
    val originalOrientation: OrientationLock,
    val preBoostRamUsedMb: Int,
    val preBoostTempC: Float,
    val originalSyncEnabled: Boolean = true,
    val originalDensityDpi: Int? = null,
    val originalNetPolicyRestricted: Boolean = false,
    val originalDriverPipeline: GraphicsDriverPipeline = GraphicsDriverPipeline.DEFAULT,
    val originalDownscaleApplied: Boolean = false,
    val originalCpuFocusModeId: String = "balanced",
    val originalPreferredHz: Int? = null,
)

@Immutable
data class ConsoleLogEntry(
    val id: Long,
    val timestamp: String,
    val tag: String,
    val message: String,
    val isWarning: Boolean = false,
    val isError: Boolean = false,
)

@Immutable
data class AdbEngineState(
    val mode: AdbConnectionMode = AdbConnectionMode.DISCONNECTED,
    val daemonUid: Int = -1,
    val dryRunMode: Boolean = true,
    val pairIp: String = "127.0.0.1",
    val pairPort: String = "",
    val pairCode: String = "",
    val connectPort: String = "",
    val currentScales: AnimationScales = AnimationScales(),
    val originalScalesSnapshot: AnimationScales? = null,
    val currentResolution: ResolutionPreset = ResolutionPreset.NATIVE,
    val currentDownscale: GameDownscalePreset = GameDownscalePreset.NATIVE,
    val currentDriverPipeline: GraphicsDriverPipeline = GraphicsDriverPipeline.DEFAULT,
    val netPolicyIsolateEnabled: Boolean = false,
    val activeDriverInspectNote: String = "Default (System)",
    val lastGfxStats: GfxFrameStats? = null,
    val lastRollbackProof: RollbackProof? = null,
    val lastPacketLossPercent: Int = 0,
    val dpiOptInEnabled: Boolean = false,
    val currentDensityDpi: Int? = null,
    val originalDensityDpi: Int? = null,
    val snapshotIntegrityStatus: String = "Clean",
    val selectedPackagesToStop: Set<String> = emptySet(),
    val lastStoppedPackages: List<String> = emptyList(),
    val pendingCommandPreview: String = "settings put global window_animation_scale 0.5",
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val isBusy: Boolean = false,
)
