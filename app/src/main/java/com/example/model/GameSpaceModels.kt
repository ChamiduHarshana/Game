package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.example.adb.AdbEngineState
import com.example.adb.BoostReport
import com.example.adb.DisplayGraphicsProfile
import com.example.adb.GameHardwareProfile
import com.example.adb.LaunchOverlayState
import com.example.adb.OrientationLock
import com.example.adb.PostSessionSummary
import com.example.adb.StutterMarker
import com.example.ui.theme.NeonThemeId

enum class NavTab(val id: String, val label: String) {
    HOME("home", "Home"),
    LIBRARY("library", "Library"),
    BOOST("boost", "Boost"),
    SETTINGS("settings", "Settings"),
}

enum class AppLanguage(val id: String, val label: String) {
    EN("en", "EN"),
    SI("si", "සිංහල"),
    SINGLISH("singlish", "Singlish");

    companion object {
        fun fromId(id: String): AppLanguage = entries.firstOrNull { it.id == id } ?: EN
    }
}

object LocalizedLabels {
    fun tabLabel(tab: NavTab, lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> tab.label
        AppLanguage.SI -> when (tab) {
            NavTab.HOME -> "මුල් පිටුව"
            NavTab.LIBRARY -> "පුස්තකාලය"
            NavTab.BOOST -> "බූස්ට්"
            NavTab.SETTINGS -> "සැකසුම්"
        }
        AppLanguage.SINGLISH -> when (tab) {
            NavTab.HOME -> "Home"
            NavTab.LIBRARY -> "Games"
            NavTab.BOOST -> "Boost"
            NavTab.SETTINGS -> "Set"
        }
    }

    fun settingsTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> "Settings"
        AppLanguage.SI -> "සැකසුම්"
        AppLanguage.SINGLISH -> "Settings (Sakassum)"
    }
}

enum class LibraryFilter(val id: String, val label: String) {
    ALL("all", "All"),
    FAVORITES("favorites", "Favorites"),
    INSTALLED("installed", "Installed"),
    HIDDEN("hidden", "Hidden"),
    DEVICE("device", "Device Apps"),
}

enum class LibraryViewMode(val id: String, val label: String) {
    CAROUSEL("carousel", "Carousel"),
    GRID("grid", "Grid"),
    LIST("list", "List");

    companion object {
        fun fromId(id: String): LibraryViewMode = entries.firstOrNull { it.id == id } ?: LIST
    }
}

enum class GameBoostPreset(val id: String, val label: String, val shortBadge: String) {
    BATTERY("battery", "Lite / Battery", "LITE"),
    BALANCED("balanced", "Balanced", "BAL"),
    MAX_FOCUS("max_focus", "Competitive", "COMP");

    fun next(): GameBoostPreset {
        val all = entries
        return all[(all.indexOf(this) + 1) % all.size]
    }

    companion object {
        fun fromId(id: String): GameBoostPreset = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class CpuFocusMode(val id: String, val label: String, val gameManagerMode: String, val hint: String) {
    ECO("eco", "Eco", "battery", "Lower heat & background drain"),
    BALANCED("balanced", "Balanced", "standard", "Smooth default scheduling"),
    PERFORMANCE("performance", "Performance", "performance", "Trims launcher tasks + OS hint");

    companion object {
        fun fromId(id: String): CpuFocusMode = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

@Immutable
data class GameSensitivityPreset(
    val general: Int = 95,
    val redDot: Int = 85,
    val scope: Int = 70,
    val note: String = "",
)

@Immutable
data class RamOptimizeResult(
    val beforeMb: Int,
    val afterMb: Int,
    val systemFreedMb: Int,
    val cacheTrimmedMb: Float,
    val timestampLabel: String,
)

@Immutable
data class GameItem(
    val packageName: String,
    val title: String,
    val genre: String = "Game",
    @DrawableRes val bannerRes: Int? = null,
    val appIcon: ImageBitmap? = null,
    val customCoverBitmap: ImageBitmap? = null,
    val isSeededDemo: Boolean = false,
    val isInstalled: Boolean = false,
    val isSelected: Boolean = true,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isSystemProtected: Boolean = false,
    val boostPreset: GameBoostPreset = GameBoostPreset.BALANCED,
    val thermalCeilingC: Int = 42,
    val lastPlayedMillis: Long? = null,
)

@Immutable
data class LauncherPreferences(
    val themeId: NeonThemeId = NeonThemeId.BLUE_NEON_JELLY,
    val customAccentHex: Long? = null,
    val isLiteGlassMode: Boolean = false,
    val adaptiveGlassEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.EN,
    val keepScreenOn: Boolean = false,
    val orientationLock: OrientationLock = OrientationLock.AUTO,
    val thermalCapCelsius: Int = 42,
    val audioFocusDuckEnabled: Boolean = false,
    val cpuFocusMode: CpuFocusMode = CpuFocusMode.BALANCED,
    val autoDisableBlurOnLaunch: Boolean = true,
    val preferredRefreshRateHz: Int? = null,
    val tactileHaptics: Boolean = true,
    val softClickSounds: Boolean = true,
    val preserveShaderCache: Boolean = true,
    val thermalStepdownEnabled: Boolean = true,
    val thermalStepdownTargetC: Int = 40,
)

@Immutable
data class GameSpaceUiState(
    val games: List<GameItem> = emptyList(),
    val detectedApps: List<GameItem> = emptyList(),
    val focusedPackageName: String? = null,
    val lastPlayedPackageName: String? = null,
    val selectedTab: NavTab = NavTab.HOME,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val librarySearch: String = "",
    val preferences: LauncherPreferences = LauncherPreferences(),
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val displayProfile: DisplayGraphicsProfile = DisplayGraphicsProfile(),
    val adb: AdbEngineState = AdbEngineState(),
    val lastBoostReport: BoostReport? = null,
    val lastRamOptimize: RamOptimizeResult? = null,
    val recentRamDeltas: List<Int> = emptyList(),
    val stutterMarkers: List<StutterMarker> = emptyList(),
    val cooldownRemainingSeconds: Int = 0,
    val sensitivityPresets: Map<String, GameSensitivityPreset> = emptyMap(),
    val hardwareProfiles: Map<String, GameHardwareProfile> = emptyMap(),
    val telemetryWorkerStatus: String = "Idle",
    val dexoptStatusBadge: String = "Read-only • Tap Check",
    val thermalStepdownActive: Boolean = false,
    val preStepdownCpuMode: CpuFocusMode? = null,
    val preStepdownHz: Int? = null,
    val postSessionSummary: PostSessionSummary? = null,
    val launchOverlay: LaunchOverlayState? = null,
    val returnSummaryNotice: String? = null,
    val isPausedForGame: Boolean = false,
    val rebootRecoveredNotice: String? = null,
    val showPostRebootRepairGuide: Boolean = false,
    val hasVaultPin: Boolean = false,
    val isVaultUnlocked: Boolean = false,
    val currentClockText: String = "12:00",
    val greetingText: String = "Good evening",
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
)
