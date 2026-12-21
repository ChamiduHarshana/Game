package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.AdbConnectionMode
import com.example.adb.AdbEngineController
import com.example.adb.AnimationScales
import com.example.adb.GameDownscalePreset
import com.example.adb.GraphicsDriverPipeline
import com.example.adb.OrientationLock
import com.example.adb.ResolutionPreset
import com.example.model.CpuFocusMode
import com.example.model.GameSensitivityPreset
import com.example.model.GameSpaceUiState
import com.example.ui.components.AdbHealthRing
import com.example.ui.components.BatteryThermalModuleCard
import com.example.ui.components.BlueNeonGlassCard
import com.example.ui.components.BoostReportCard
import com.example.ui.components.CpuFocusModuleCard
import com.example.ui.components.FlagshipEngineeringCard
import com.example.ui.components.GpuRenderHelperModuleCard
import com.example.ui.components.JellyGlassButton
import com.example.ui.components.LowStorageWarningBanner
import com.example.ui.components.NeonFilterChip
import com.example.ui.components.PostRebootRepairGuideCard
import com.example.ui.components.PostSessionSummaryCard
import com.example.ui.components.RamOptimizerModuleCard
import com.example.ui.components.RefreshRateModuleCard
import com.example.ui.components.ThermalWarningBanner
import com.example.ui.components.TouchSensitivityModuleCard
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed

@Composable
fun AdbBoostScreen(
    state: GameSpaceUiState,
    adbEngine: AdbEngineController,
    onStartDaemon: () -> Unit,
    onStopDaemon: () -> Unit,
    onSubmitPairing: () -> Unit,
    onRunFocusBoost: () -> Unit,
    onApplyScales: (AnimationScales) -> Unit,
    onApplyResolution: (ResolutionPreset) -> Unit,
    onStopSelectedApps: () -> Unit,
    onSelectWhitelistCategory: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onRunPingJitter: () -> Unit,
    onRestoreAllDefaults: () -> Unit,
    onCopyLogs: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onSetOrientation: (OrientationLock) -> Unit,
    onOpenDnd: () -> Unit,
    onOpenDisplay: () -> Unit,
    onOpenDns: () -> Unit,
    onOpenBatteryOpt: () -> Unit,
    onOpenDataSaver: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlays: () -> Unit,
    onOpenPointerSpeed: () -> Unit,
    onSelectCpuFocusMode: (CpuFocusMode) -> Unit,
    onFreeUpRam: () -> Unit,
    onToggleAutoDropBlur: () -> Unit,
    onExemptGameBattery: (String?) -> Unit,
    onSelectPreferredHz: (Int?) -> Unit,
    onSelectSensitivityGame: (String) -> Unit,
    onUpdateSensitivity: (String, GameSensitivityPreset) -> Unit,
    onInspectDexopt: () -> Unit,
    onRunDexoptProfile: () -> Unit,
    onSyncGameMode: () -> Unit,
    onToggleAudioDuck: () -> Unit,
    onClearLauncherCache: () -> Unit,
    onDismissPostSession: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onPanicRestore: () -> Unit = {},
    onDismissPostRebootGuide: () -> Unit = {},
    onRecheckDrivers: () -> Unit = {},
    onStartCooldown: (Int) -> Unit = {},
    onCancelCooldown: () -> Unit = {},
    onOpenGestureNav: () -> Unit = {},
    onSetDpiOptIn: (Boolean) -> Unit = {},
    onApplyDensity: (Int) -> Unit = {},
    onResetDensity: () -> Unit = {},
    onCopyJsonBundle: () -> Unit = {},
    onApplyDownscale: (GameDownscalePreset) -> Unit = {},
    onApplyDriverPipeline: (GraphicsDriverPipeline) -> Unit = {},
    onInspectDriverPipeline: () -> Unit = {},
    onSampleGfxInfo: () -> Unit = {},
    onToggleNetPolicyIsolate: () -> Unit = {},
    onTogglePreserveShaderCache: () -> Unit = {},
    onToggleThermalStepdown: () -> Unit = {},
    onSelectStepdownTarget: (Int) -> Unit = {},
    macroController: com.example.macro.PracticeMacroController? = null,
    onExportMacroJson: () -> Unit = {},
    onImportMacroJson: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val adb = state.adb
    val display = state.displayProfile
    val stoppableApps = state.detectedApps.filterNot { it.isSystemProtected }
    val protectedCount = state.detectedApps.count { it.isSystemProtected }
    var adbLabExpanded by rememberSaveable { mutableStateOf(false) }

    val selectedGame = state.games.firstOrNull { it.packageName == state.focusedPackageName }
        ?: state.games.firstOrNull { it.packageName == state.lastPlayedPackageName }
        ?: state.games.firstOrNull()
    val currentSensitivity = selectedGame?.let { state.sensitivityPresets[it.packageName] }
        ?: GameSensitivityPreset()

    val statusColor = when (adb.mode) {
        AdbConnectionMode.BOUND_REAL -> StatusEmerald
        AdbConnectionMode.PREVIEW_SANDBOX -> tokens.accent
        AdbConnectionMode.CONNECTING -> StatusAmber
        AdbConnectionMode.DISCONNECTED -> tokens.textSecondary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                text = "Hardware Boost",
                style = MaterialTheme.typography.headlineSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
            )
            Text(
                text = "6 safe unrooted modules • optional ADB Power Lab below",
                style = MaterialTheme.typography.labelMedium.copy(color = tokens.textSecondary),
            )
        }

        // One-tap Pre-Launch Focus Boost + Global Panic-Restore
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyGlassButton(
                onClick = onRunFocusBoost,
                primary = true,
                hapticsEnabled = state.preferences.tactileHaptics,
                modifier = Modifier.weight(1f),
                height = 52.dp,
                testTag = "run_focus_boost_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                    Text("Focus Boost", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                }
            }
            JellyGlassButton(
                onClick = onPanicRestore,
                primary = false,
                hapticsEnabled = state.preferences.tactileHaptics,
                height = 52.dp,
                testTag = "boost_panic_restore_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Restore, contentDescription = "Global Panic-Restore", tint = StatusRed, modifier = Modifier.size(18.dp))
                    Text("Panic Reset", style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Bold))
                }
            }
        }

        if (state.showPostRebootRepairGuide) {
            PostRebootRepairGuideCard(
                onOpenDevOptions = onOpenWirelessDebugging,
                onDismiss = onDismissPostRebootGuide,
            )
        }
        if (state.telemetry.temperatureCelsius >= state.preferences.thermalCapCelsius.toFloat()) {
            ThermalWarningBanner(
                temperatureCelsius = state.telemetry.temperatureCelsius,
                thermalStatusLabel = state.displayProfile.thermalStatusLabel,
                thermalCapCelsius = state.preferences.thermalCapCelsius,
            )
        }
        if (state.telemetry.isLowStoragePagingRisk) {
            LowStorageWarningBanner(
                freeGb = state.telemetry.storageFreeGb,
                onOpenStorage = onOpenStorage,
            )
        }
        if (state.telemetry.hasLagSpike || state.telemetry.networkRouteChanged || adb.lastPacketLossPercent >= 5) {
            BlueNeonGlassCard(
                modifier = Modifier.fillMaxWidth().testTag("network_jitter_route_alert"),
                highlighted = true,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.telemetry.networkRouteChanged) {
                                "Route Change: ${state.telemetry.previousNetworkLabel ?: "Prev"} → ${state.telemetry.networkLabel}"
                            } else {
                                "Network Jitter / Loss Alert"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(color = StatusAmber, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Ping ${state.telemetry.pingMs?.let { "${it}ms" } ?: "—"} • Jitter ±${state.telemetry.jitterMs ?: 0}ms • Loss ${adb.lastPacketLossPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        )
                    }
                    JellyGlassButton(onClick = onRunPingJitter, primary = false, height = 48.dp, cornerRadius = 10.dp) {
                        Text("1.1.1.1", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
        state.postSessionSummary?.let { summary ->
            PostSessionSummaryCard(summary = summary, onDismiss = onDismissPostSession)
        }
        state.lastBoostReport?.let { report ->
            BoostReportCard(report = report)
        }

        // === 6 DEDICATED HARDWARE-FOCUS BOOSTER MODULES (NO ADB REQUIRED) ===
        CpuFocusModuleCard(
            selectedMode = state.preferences.cpuFocusMode,
            telemetry = state.telemetry,
            thermalCapCelsius = state.preferences.thermalCapCelsius,
            onSelectMode = onSelectCpuFocusMode,
        )
        RamOptimizerModuleCard(
            telemetry = state.telemetry,
            lastResult = state.lastRamOptimize,
            recentDeltas = state.recentRamDeltas,
            hapticsEnabled = state.preferences.tactileHaptics,
            onFreeUpRam = onFreeUpRam,
        )
        GpuRenderHelperModuleCard(
            displayProfile = display,
            autoDropBlur = state.preferences.autoDisableBlurOnLaunch,
            isLiteGlassMode = state.preferences.isLiteGlassMode,
            driverCachedAt = state.telemetry.drivers.cachedAtLabel,
            preserveShaderCache = state.preferences.preserveShaderCache,
            dexoptStatusBadge = state.dexoptStatusBadge,
            onToggleAutoDropBlur = onToggleAutoDropBlur,
            onTogglePreserveShaderCache = onTogglePreserveShaderCache,
            onInspectDexopt = onInspectDexopt,
            onRecheckDrivers = onRecheckDrivers,
        )
        BatteryThermalModuleCard(
            telemetry = state.telemetry,
            thermalCapCelsius = state.preferences.thermalCapCelsius,
            selectedGameTitle = selectedGame?.title ?: "Active Game",
            cooldownRemainingSeconds = state.cooldownRemainingSeconds,
            thermalStepdownEnabled = state.preferences.thermalStepdownEnabled,
            thermalStepdownTargetC = state.preferences.thermalStepdownTargetC,
            thermalStepdownActive = state.thermalStepdownActive,
            onToggleThermalStepdown = onToggleThermalStepdown,
            onSelectStepdownTarget = onSelectStepdownTarget,
            onOpenSyncSettings = onOpenSync,
            onStartCooldown = onStartCooldown,
            onCancelCooldown = onCancelCooldown,
            onExemptGameBattery = { onExemptGameBattery(selectedGame?.packageName) },
        )
        RefreshRateModuleCard(
            displayProfile = display,
            preferredHz = state.preferences.preferredRefreshRateHz,
            activePreset = selectedGame?.boostPreset,
            temperatureCelsius = state.telemetry.temperatureCelsius,
            sampledAvgFps = adb.lastGfxStats?.avgFps,
            onSelectHz = onSelectPreferredHz,
            onOpenDisplaySettings = onOpenDisplay,
        )
        TouchSensitivityModuleCard(
            games = state.games,
            selectedGame = selectedGame,
            preset = currentSensitivity,
            telemetry = state.telemetry,
            onSelectGame = onSelectSensitivityGame,
            onUpdatePreset = onUpdateSensitivity,
            onOpenPointerSpeed = onOpenPointerSpeed,
            onOpenAccessibility = onOpenAccessibility,
            onOpenOverlays = onOpenOverlays,
            onOpenGestureNav = onOpenGestureNav,
        )

        // === FLAGSHIP ANDROID 12+ ENGINEERING SUITE ===
        FlagshipEngineeringCard(
            adb = adb,
            telemetry = state.telemetry,
            activeGameTitle = selectedGame?.title ?: "Active Game",
            workerStatus = state.telemetryWorkerStatus,
            onApplyDownscale = onApplyDownscale,
            onApplyDriver = onApplyDriverPipeline,
            onInspectDrivers = onInspectDriverPipeline,
            onSampleGfxInfo = onSampleGfxInfo,
            onToggleNetPolicyIsolate = onToggleNetPolicyIsolate,
            onProbePing = onRunPingJitter,
        )

        // === OFFLINE / PRACTICE MACRO ENGINE (SINGLE-PLAYER ONLY) ===
        macroController?.let { mc ->
            com.example.ui.components.PracticeMacroLabCard(
                controller = mc,
                activeGameTitle = selectedGame?.title ?: "Practice Profile",
                hapticsEnabled = state.preferences.tactileHaptics,
                onExportJson = onExportMacroJson,
                onImportJson = onImportMacroJson,
            )
        }

        // Collapsible ADB Power Lab Header
        BlueNeonGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { adbLabExpanded = !adbLabExpanded }
                .testTag("adb_power_lab_toggle"),
            highlighted = adbLabExpanded,
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AdbHealthRing(mode = adb.mode, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ADB Power Lab",
                        style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${adb.mode.label} • optional Shizuku-style tools",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(adb.mode.badge, style = MaterialTheme.typography.labelSmall.copy(color = statusColor, fontWeight = FontWeight.Bold))
                }
                Icon(
                    imageVector = if (adbLabExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (adbLabExpanded) "Collapse ADB Power Lab" else "Expand ADB Power Lab",
                    tint = tokens.accent,
                )
            }
        }

        AnimatedVisibility(
            visible = adbLabExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. On-Demand Binder Daemon Card
        BlueNeonGlassCard(highlighted = true, cornerRadius = 24.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        AdbHealthRing(mode = adb.mode, size = 44.dp)
                        Column {
                            Text(adb.mode.label, style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                            Text(
                                text = "IAdbShellService • ${if (adb.daemonUid >= 0) "UID ${adb.daemonUid}" else "Released on pause"}",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                            .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(adb.mode.badge, style = MaterialTheme.typography.labelSmall.copy(color = statusColor, fontWeight = FontWeight.Bold))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = if (adb.mode == AdbConnectionMode.DISCONNECTED) onStartDaemon else onStopDaemon,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "adb_daemon_toggle_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (adb.mode == AdbConnectionMode.DISCONNECTED) Icons.Rounded.Bolt else Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (adb.mode == AdbConnectionMode.DISCONNECTED) "Start On-Demand" else "Stop Daemon",
                                style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                    JellyGlassButton(onClick = onOpenWirelessDebugging, primary = false, height = 48.dp, testTag = "adb_open_dev_btn") {
                        Icon(Icons.Rounded.Settings, contentDescription = "Developer Options", tint = tokens.accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // 2. Wireless Debugging Pairing UI
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = tokens.accent)
                    Text("Wireless Debugging Pairing (Android 11+)", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(adb.pairIp, adbEngine::updatePairIp, label = { Text("IP") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(adb.pairPort, adbEngine::updatePairPort, label = { Text("Pair Port") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(adb.pairCode, adbEngine::updatePairCode, label = { Text("6-Digit Code") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(adb.connectPort, adbEngine::updateConnectPort, label = { Text("Connect Port") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                JellyGlassButton(onClick = onSubmitPairing, primary = false, modifier = Modifier.fillMaxWidth(), testTag = "adb_pair_submit_btn") {
                    Text("Probe & Pair", style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                }
                Text("Pairing resets on reboot/Wi-Fi change. Unprivileged devices safely stay in Preview Fallback.", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
            }
        }

        // 3. Animation Scale Tuner & Adaptive Resolution Downscale
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Animation Scale Tuner (Auto-Snapshot)", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonFilterChip("1.0x", adb.currentScales == AnimationScales(1f, 1f, 1f), { onApplyScales(AnimationScales(1f, 1f, 1f)) }, Modifier.weight(1f))
                    NeonFilterChip("0.5x", adb.currentScales == AnimationScales(0.5f, 0.5f, 0.5f), { onApplyScales(AnimationScales(0.5f, 0.5f, 0.5f)) }, Modifier.weight(1f))
                    NeonFilterChip("0x", adb.currentScales == AnimationScales(0f, 0f, 0f), { onApplyScales(AnimationScales(0f, 0f, 0f)) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(2.dp))
                Text("Adaptive Resolution Downscale (wm size)", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResolutionPreset.entries.forEach { preset ->
                        NeonFilterChip(preset.label, adb.currentResolution == preset, { onApplyResolution(preset) }, testTag = "res_${preset.id}")
                    }
                }
                Text("Reverts to Native (`wm size reset`) on Restore or return from session.", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onSetDpiOptIn(!adb.dpiOptInEnabled) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Safe DPI / Density (Explicit Opt-In)", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                        Text(
                            text = "Snapshot: ${adb.originalDensityDpi?.let { "$it dpi" } ?: "Not captured"} • Active: ${adb.currentDensityDpi?.let { "$it dpi" } ?: "Default"}",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        )
                    }
                    Switch(
                        checked = adb.dpiOptInEnabled,
                        onCheckedChange = onSetDpiOptIn,
                        colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                        modifier = Modifier.testTag("adb_dpi_opt_in_switch"),
                    )
                }
                if (adb.dpiOptInEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(360, 400, 440).forEach { dpi ->
                            NeonFilterChip(
                                label = "$dpi",
                                selected = adb.currentDensityDpi == dpi,
                                onClick = { onApplyDensity(dpi) },
                                modifier = Modifier.weight(1f),
                                testTag = "dpi_chip_$dpi",
                            )
                        }
                        NeonFilterChip(
                            label = "Reset",
                            selected = adb.currentDensityDpi == null,
                            onClick = onResetDensity,
                            modifier = Modifier.weight(1f),
                            testTag = "dpi_reset_btn",
                        )
                    }
                }
            }
        }

        // 4. Whitelisted Background App Killer + Process Limiter guide
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = tokens.accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Whitelisted App Killer", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                        Text("${adb.selectedPackagesToStop.size} selected • $protectedCount system/IME/carrier locked", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Social", "Media", "Shop", "Clear").forEach { cat ->
                        NeonFilterChip(label = cat, selected = false, onClick = { onSelectWhitelistCategory(cat) }, testTag = "wl_$cat")
                    }
                }
                if (stoppableApps.isEmpty()) {
                    Text("No third-party background apps visible in this sandbox. System/launcher/input/telephony packages are locked out.", style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary))
                } else {
                    stoppableApps.take(8).forEach { app ->
                        val checked = adb.selectedPackagesToStop.contains(app.packageName)
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { adbEngine.togglePackageSelection(app.packageName) }.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, { adbEngine.togglePackageSelection(app.packageName) }, colors = CheckboxDefaults.colors(checkedColor = tokens.accent, checkmarkColor = tokens.onAccent))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.title, style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp), maxLines = 1)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onStopSelectedApps, primary = false, enabled = adb.selectedPackagesToStop.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Text("Force-Stop (${adb.selectedPackagesToStop.size})", style = MaterialTheme.typography.labelMedium.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(onClick = onOpenWirelessDebugging, primary = false, height = 48.dp) {
                        Text("Proc Limit", style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary))
                    }
                }
                Text("Tip: Developer Options → Background process limit → At most 2–3 on low-RAM phones.", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
            }
        }

        // 5. Display, Refresh Modes & Thermal Inspector + Network/Power Checklist
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = tokens.accent)
                        Text("Display, Thermal & Network", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(onClick = onRunDiagnostics, primary = false, height = 48.dp) {
                        Text("wm size", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                }
                ProfileKv("Resolution", display.resolutionLabel)
                ProfileKv("Active / Modes", "${display.refreshRateHz} Hz • [${display.supportedRefreshRates.joinToString("/") { "${it}Hz" }}]")
                ProfileKv("Thermal", display.thermalStatusLabel, if (display.thermalSeverity >= 2) StatusAmber else StatusEmerald)
                ProfileKv("GPU Driver", "${display.driverFamily} • ${display.gpuRenderer}")
                ProfileKv("Vulkan", display.vulkanLabel)
                ProfileKv("Ping / Jitter", state.telemetry.pingMs?.let { "${it}ms (±${state.telemetry.jitterMs ?: 0}ms)" } ?: "Tap Test", if (state.telemetry.hasLagSpike) StatusAmber else tokens.accent)
                ProfileKv("Doze Exempt", if (state.telemetry.batteryOptIgnored) "Yes" else "Check Settings", if (state.telemetry.batteryOptIgnored) StatusEmerald else tokens.textSecondary)
                ProfileKv("Data Saver / Sync", "${if (state.telemetry.dataSaverActive) "On" else "Off"} • Sync ${if (state.telemetry.autoSyncEnabled) "On" else "Off"}")

                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onRunPingJitter, primary = false, height = 48.dp) {
                        Text("Ping Test", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(onClick = onOpenDns, primary = false, height = 48.dp) {
                        Text("1.1.1.1 DNS", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                    JellyGlassButton(onClick = onOpenBatteryOpt, primary = false, height = 48.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.BatteryAlert, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Doze", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                        }
                    }
                    JellyGlassButton(onClick = onOpenDataSaver, primary = false, height = 48.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.DataSaverOn, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Data", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                        }
                    }
                    JellyGlassButton(onClick = onOpenSync, primary = false, height = 48.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.SyncDisabled, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Sync", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                        }
                    }
                }
            }
        }

        // 5b. ART/Dexopt, OS GameManager Sync, Conflict Detector, Audio Hint & Launcher Cache Guard
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = tokens.accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Runtime, Conflicts & Audio", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                        Text("ART/Dexopt • GameManager hints • touch-lag check", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onInspectDexopt, primary = false, height = 48.dp, testTag = "adb_dexopt_status_btn") {
                        Text("Dexopt Status", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(onClick = onRunDexoptProfile, primary = false, height = 48.dp, testTag = "adb_dexopt_compile_btn") {
                        Text("speed-profile", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                    JellyGlassButton(onClick = onSyncGameMode, primary = false, height = 48.dp, testTag = "adb_game_mode_sync_btn") {
                        Text("Sync Game Mode", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                }

                ProfileKv(
                    "Overlay / Touch-Lag",
                    if (state.telemetry.hasOverlayConflictRisk) "Risk (${state.telemetry.activeAccessibilityCount} a11y)" else "Clear (${state.telemetry.activeAccessibilityCount} a11y)",
                    if (state.telemetry.hasOverlayConflictRisk) StatusAmber else StatusEmerald,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onOpenAccessibility, primary = false, modifier = Modifier.weight(1f), height = 48.dp, testTag = "boost_open_a11y_btn") {
                        Text("Accessibility", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                    JellyGlassButton(onClick = onOpenOverlays, primary = false, modifier = Modifier.weight(1f), height = 48.dp, testTag = "boost_open_overlay_btn") {
                        Text("Overlays", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleAudioDuck),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = if (state.telemetry.isBluetoothAudio) StatusAmber else tokens.accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Audio Focus Duck Alerts", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                        Text(state.telemetry.audioLatencyHint, style = MaterialTheme.typography.labelSmall.copy(color = if (state.telemetry.isBluetoothAudio) StatusAmber else tokens.textSecondary))
                    }
                    Switch(
                        checked = state.preferences.audioFocusDuckEnabled,
                        onCheckedChange = { onToggleAudioDuck() },
                        colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                    )
                }

                JellyGlassButton(onClick = onClearLauncherCache, primary = false, modifier = Modifier.fillMaxWidth(), height = 48.dp, testTag = "boost_clear_launcher_cache_btn") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Text("Clear Launcher Cache Only (Safe)", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // 6. Focus Controls (Orientation Locker, Keep Awake, DND, Brightness)
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Orientation Lock & Focus Controls", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationLock.entries.forEach { lock ->
                        NeonFilterChip(lock.label, state.preferences.orientationLock == lock, { onSetOrientation(lock) }, Modifier.weight(1f))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleKeepScreenOn), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.ScreenLockPortrait, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Screen Awake", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                        Text("System timeout: ${state.telemetry.screenTimeoutSeconds}s", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                    }
                    Switch(state.preferences.keepScreenOn, { onToggleKeepScreenOn() }, colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onOpenDnd, primary = false, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.DoNotDisturbOn, contentDescription = null, tint = if (state.telemetry.isDndActive) StatusEmerald else tokens.accent, modifier = Modifier.size(16.dp))
                            Text(if (state.telemetry.isDndActive) "DND Active" else "DND", style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary))
                        }
                    }
                    JellyGlassButton(onClick = onOpenDisplay, primary = false, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Brightness6, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Brightness", style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary))
                        }
                    }
                }
            }
        }

        // 7. Diagnostics Console + Dry-Run + Restore All Defaults
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = tokens.accent)
                        Text("Diagnostics Console", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                    }
                    Row {
                        IconButton(onClick = onCopyLogs, modifier = Modifier.testTag("adb_copy_log_btn")) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy log", tint = tokens.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = adbEngine::clearLogs) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear log", tint = tokens.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().clickable { adbEngine.setDryRunMode(!adb.dryRunMode) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dry-Run Preview Mode", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                        Text("Preview exact shell commands without executing", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                    }
                    Switch(adb.dryRunMode, adbEngine::setDryRunMode, colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface))
                }
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tokens.canvas.copy(alpha = 0.85f)).border(1.dp, tokens.accentBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).horizontalScroll(rememberScrollState()).padding(10.dp)) {
                    Text("$ ${adb.pendingCommandPreview}", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontFamily = FontFamily.Monospace))
                }
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tokens.canvas.copy(alpha = 0.92f)).border(1.dp, tokens.glassBorder, RoundedCornerShape(14.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    adb.consoleLogs.takeLast(12).forEach { entry ->
                        val c = when {
                            entry.isError -> StatusRed
                            entry.isWarning -> StatusAmber
                            entry.tag == "CMD" -> tokens.accent
                            entry.tag == "RESET" || entry.tag == "SNAP" -> StatusEmerald
                            else -> tokens.textSecondary
                        }
                        Text("[${entry.timestamp}] [${entry.tag}] ${entry.message}", style = MaterialTheme.typography.labelSmall.copy(color = c, fontFamily = FontFamily.Monospace, fontSize = 10.sp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Snapshot Integrity", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                    Text(
                        text = adb.snapshotIntegrityStatus,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (adb.snapshotIntegrityStatus.contains("Fallback")) StatusAmber else StatusEmerald,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = onCopyJsonBundle,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        testTag = "adb_copy_json_bundle_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("JSON Bundle", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                        }
                    }
                    JellyGlassButton(onClick = onRestoreAllDefaults, primary = true, modifier = Modifier.weight(1f), testTag = "adb_restore_defaults_btn") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                            Text("Restore All", style = MaterialTheme.typography.labelMedium.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // Guardrails Card
        BlueNeonGlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Safety & Reality Guardrails", style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                    Text(
                        text = "• No fake GPU/CPU overclocking or kernel governor locks on unrooted Android.\n• Strictly forbids `pm uninstall`, `pm clear`, and system package force-stops.\n• Auto-restore snapshot reverts settings on return or after reboot.",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    )
                }
            }
        }
            } // end AnimatedVisibility inner Column
        } // end AnimatedVisibility ADB Power Lab
    }
}

@Composable
private fun ProfileKv(label: String, value: String, valueColor: Color? = null) {
    val tokens = LocalNeonTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Text(value, style = MaterialTheme.typography.labelSmall.copy(color = valueColor ?: tokens.textPrimary, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
