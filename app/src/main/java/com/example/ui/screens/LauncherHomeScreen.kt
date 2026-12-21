package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.AdbConnectionMode
import com.example.adb.GameHardwareProfile
import com.example.model.AppLanguage
import com.example.model.GameItem
import com.example.model.GameSpaceUiState
import com.example.model.LocalizedLabels
import com.example.model.NavTab
import com.example.ui.components.BlueNeonGlassCard
import com.example.ui.components.BoostReportCard
import com.example.ui.components.CompactStatusPillsRow
import com.example.ui.components.DeviceAndDriverTelemetryCard
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.GameShadeBus
import com.example.ui.components.DisplayMismatchBadge
import com.example.ui.components.GameProfilePanel
import com.example.ui.components.GameShadeControlPanel
import com.example.ui.components.GlassPanelMode
import com.example.ui.components.JellyGlassButton
import com.example.ui.components.LastFiveRamDeltaMiniBar
import com.example.ui.components.LastPlayedResumeCard
import com.example.ui.components.LowStorageWarningBanner
import com.example.ui.components.NeonCrestEmblem
import com.example.ui.components.NeonHeroBackdrop
import com.example.ui.components.PackageDriverInspectorPanel
import com.example.ui.components.PostRebootRepairGuideCard
import com.example.ui.components.PostSessionSummaryCard
import com.example.ui.components.QuickGameCard
import com.example.ui.components.ThermalWarningBanner
import com.example.ui.components.VaultPinPanel
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusEmerald
import com.example.viewmodel.GameSpaceViewModel

@Composable
fun LauncherHomeScreen(
    state: GameSpaceUiState,
    viewModel: GameSpaceViewModel,
    openShadePanelSignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val view = LocalView.current
    val context = LocalContext.current
    val shadeSnapshot by GameShadeBus.snapshot.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var profilePanelPkg by remember { mutableStateOf<String?>(null) }
    var showInspectorPanel by remember { mutableStateOf(false) }
    var showShadePanel by remember { mutableStateOf(false) }
    var showPinPanel by remember { mutableStateOf(false) }
    var pinIsSetupMode by remember { mutableStateOf(false) }
    var pinErrorText by remember { mutableStateOf<String?>(null) }
    var pendingCoverPkg by remember { mutableStateOf<String?>(null) }
    var isWideScreen by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggleGameShadeNotification()
    }
    val requestOrToggleShade: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shadeSnapshot.isActive &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleGameShadeNotification()
        }
    }
    LaunchedEffect(openShadePanelSignal) {
        if (openShadePanelSignal > 0) showShadePanel = true
    }
    val panelCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val pkg = pendingCoverPkg
        pendingCoverPkg = null
        if (uri != null && pkg != null) viewModel.setCustomCover(pkg, uri)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    BackHandler(enabled = state.selectedTab != NavTab.HOME) {
        viewModel.selectTab(NavTab.HOME)
    }

    val heroGame = remember(state.games, state.focusedPackageName) {
        state.games.firstOrNull { it.packageName == state.focusedPackageName } ?: state.games.firstOrNull()
    }
    val lastPlayedGame = remember(state.games, state.lastPlayedPackageName) {
        state.games.firstOrNull { it.packageName == state.lastPlayedPackageName } ?: state.games.firstOrNull()
    }
    val filteredLibrary = remember(state.games, state.detectedApps, state.libraryFilter, state.librarySearch, state.hasVaultPin, state.isVaultUnlocked) {
        viewModel.filteredLibrary(state)
    }
    val activeProfileGame = remember(state.games, state.detectedApps, profilePanelPkg) {
        val pkg = profilePanelPkg ?: return@remember null
        state.games.firstOrNull { it.packageName == pkg } ?: state.detectedApps.firstOrNull { it.packageName == pkg }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NeonHeroBackdrop(activeGame = heroGame, isPausedForGame = state.isPausedForGame)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val isWide = maxWidth >= 680.dp
            LaunchedEffect(isWide) { isWideScreen = isWide }

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(
                        containerColor = tokens.baseNavy.copy(alpha = 0.88f),
                        contentColor = tokens.textPrimary,
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                            ) {
                                NeonCrestEmblem(size = 40.dp)
                            }
                        },
                    ) {
                        NavTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = state.selectedTab == tab,
                                onClick = {
                                    viewModel.playClickSound(view)
                                    viewModel.selectTab(tab)
                                },
                                icon = { Icon(tabIcon(tab), contentDescription = LocalizedLabels.tabLabel(tab, state.preferences.language)) },
                                label = { Text(LocalizedLabels.tabLabel(tab, state.preferences.language), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tokens.onAccent,
                                    selectedTextColor = tokens.accent,
                                    indicatorColor = tokens.accent,
                                    unselectedIconColor = tokens.textSecondary,
                                    unselectedTextColor = tokens.textSecondary,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.selectedTab) {
                        NavTab.HOME -> {
                            HomeTelemetryContent(
                                state = state,
                                isWide = isWide,
                                lastPlayedGame = lastPlayedGame,
                                onToggleLite = viewModel::toggleLiteGlassMode,
                                onProbePing = { viewModel.runPingJitterTest(showNotice = true) },
                                onRecheckDrivers = viewModel::recheckGpuDrivers,
                                onOpenDns = viewModel::openDnsSettings,
                                onOpenStorage = viewModel::openStorageSettings,
                                onOpenLibrary = { viewModel.selectTab(NavTab.LIBRARY) },
                                onOpenWirelessDebugging = viewModel::openWirelessDebugging,
                                onDismissRebootNotice = viewModel::dismissRebootNotice,
                                onDismissPostRebootGuide = viewModel::dismissPostRebootGuide,
                                onDismissReturnSummary = viewModel::dismissReturnSummary,
                                onDismissPostSession = viewModel::dismissPostSessionSummary,
                                onCyclePreset = { viewModel.cycleGameBoostPreset(it.packageName) },
                                onLaunchGame = { viewModel.focusBoostAndLaunch(it) },
                                onOpenBoost = { game ->
                                    viewModel.setFocusedPackage(game.packageName)
                                    viewModel.selectTab(NavTab.BOOST)
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it.packageName) },
                            )
                        }

                        NavTab.LIBRARY -> {
                            LibraryScreen(
                                state = state,
                                filteredItems = filteredLibrary,
                                onSearchChange = viewModel::updateLibrarySearch,
                                onSelectFilter = viewModel::selectLibraryFilter,
                                onSelectViewMode = viewModel::selectLibraryViewMode,
                                onRescan = viewModel::rescanApps,
                                onToggleFavorite = { viewModel.toggleFavorite(it.packageName) },
                                onToggleSelected = { viewModel.toggleSelectedGame(it.packageName) },
                                onCyclePreset = { viewModel.cycleGameBoostPreset(it.packageName) },
                                onCycleThermalCeiling = { viewModel.cycleGameThermalCeiling(it.packageName) },
                                onSetCustomCover = { game, uri -> viewModel.setCustomCover(game.packageName, uri) },
                                onOpenGameProfile = { profilePanelPkg = it.packageName },
                                onRequestUnlockVault = {
                                    pinIsSetupMode = false
                                    pinErrorText = null
                                    showPinPanel = true
                                },
                                onBoostAndLaunch = { viewModel.focusBoostAndLaunch(it) },
                            )
                        }

                        NavTab.BOOST -> {
                            AdbBoostScreen(
                                state = state,
                                adbEngine = viewModel.adbEngine,
                                onStartDaemon = viewModel::startAdbDaemon,
                                onStopDaemon = viewModel::stopAdbDaemon,
                                onSubmitPairing = viewModel::submitAdbPairing,
                                onRunFocusBoost = viewModel::runStandaloneFocusBoost,
                                onApplyScales = viewModel::applyAnimationPreset,
                                onApplyResolution = viewModel::applyResolutionPreset,
                                onStopSelectedApps = viewModel::stopSelectedBackgroundApps,
                                onSelectWhitelistCategory = viewModel::selectWhitelistCategory,
                                onRunDiagnostics = viewModel::runDisplayDiagnostics,
                                onRunPingJitter = { viewModel.runPingJitterTest(showNotice = true) },
                                onRestoreAllDefaults = viewModel::restoreAllDefaults,
                                onCopyLogs = viewModel::copyAdbLogs,
                                onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                                onSetOrientation = viewModel::setOrientationLock,
                                onOpenDnd = viewModel::openDndSettings,
                                onOpenDisplay = viewModel::openDisplaySettings,
                                onOpenDns = viewModel::openDnsSettings,
                                onOpenBatteryOpt = viewModel::openBatteryOptSettings,
                                onOpenDataSaver = viewModel::openDataSaverSettings,
                                onOpenSync = viewModel::openSyncSettings,
                                onOpenStorage = viewModel::openStorageSettings,
                                onOpenAccessibility = viewModel::openAccessibilitySettings,
                                onOpenOverlays = viewModel::openOverlaySettings,
                                onOpenPointerSpeed = viewModel::openPointerSpeedSettings,
                                onSelectCpuFocusMode = viewModel::setCpuFocusMode,
                                onFreeUpRam = viewModel::freeUpRamNow,
                                onToggleAutoDropBlur = viewModel::toggleAutoDisableBlurOnLaunch,
                                onExemptGameBattery = viewModel::openGameBatteryOptimization,
                                onSelectPreferredHz = viewModel::setPreferredRefreshRate,
                                onSelectSensitivityGame = viewModel::setFocusedPackage,
                                onUpdateSensitivity = viewModel::updateSensitivityPreset,
                                onInspectDexopt = viewModel::inspectDexoptStatus,
                                onRunDexoptProfile = viewModel::runDexoptSpeedProfile,
                                onSyncGameMode = viewModel::syncGameModeForFocused,
                                onToggleAudioDuck = viewModel::toggleAudioFocusDuck,
                                onClearLauncherCache = viewModel::clearLauncherCacheOnly,
                                onDismissPostSession = viewModel::dismissPostSessionSummary,
                                onOpenWirelessDebugging = viewModel::openWirelessDebugging,
                                onPanicRestore = viewModel::panicRestoreAll,
                                onDismissPostRebootGuide = viewModel::dismissPostRebootGuide,
                                onRecheckDrivers = viewModel::recheckGpuDrivers,
                                onStartCooldown = viewModel::startCooldownTimer,
                                onCancelCooldown = viewModel::cancelCooldownTimer,
                                onOpenGestureNav = viewModel::openGestureNavSettings,
                                onSetDpiOptIn = viewModel::setDpiOptIn,
                                onApplyDensity = viewModel::applyDensityOptIn,
                                onResetDensity = viewModel::resetDensity,
                                onCopyJsonBundle = viewModel::copyDiagnosticsBundleJson,
                                onApplyDownscale = viewModel::applyGameDownscaleNow,
                                onApplyDriverPipeline = viewModel::applyDriverPipelineNow,
                                onInspectDriverPipeline = viewModel::inspectDriverPipeline,
                                onSampleGfxInfo = viewModel::sampleGfxInfoNow,
                                onToggleNetPolicyIsolate = viewModel::toggleNetPolicyIsolate,
                                onTogglePreserveShaderCache = viewModel::togglePreserveShaderCache,
                                onToggleThermalStepdown = viewModel::toggleThermalStepdown,
                                onSelectStepdownTarget = viewModel::setThermalStepdownTarget,
                                macroController = viewModel.macroController,
                                onExportMacroJson = viewModel::exportMacroJsonToClipboard,
                                onImportMacroJson = viewModel::importMacroJsonFromClipboard,
                            )
                        }

                        NavTab.SETTINGS -> {
                            SettingsScreen(
                                state = state,
                                onSetTheme = viewModel::setTheme,
                                onSetAccent = viewModel::setCustomAccent,
                                onToggleLiteGlass = viewModel::toggleLiteGlassMode,
                                onToggleAdaptiveGlass = viewModel::toggleAdaptiveGlass,
                                onSetLanguage = viewModel::setLanguage,
                                onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                                onToggleHaptics = viewModel::toggleHaptics,
                                onToggleSfx = viewModel::toggleSfx,
                                onSetOrientation = viewModel::setOrientationLock,
                                onSetThermalCap = viewModel::setThermalCap,
                                onToggleAudioDuck = viewModel::toggleAudioFocusDuck,
                                onClearLauncherCache = viewModel::clearLauncherCacheOnly,
                                onToggleAdbDaemon = {
                                    if (state.adb.mode == AdbConnectionMode.DISCONNECTED) viewModel.startAdbDaemon()
                                    else viewModel.stopAdbDaemon()
                                },
                                onRestoreAllDefaults = viewModel::restoreAllDefaults,
                                onCopyDiagnostics = viewModel::copyAdbLogs,
                                onCopyJsonBundle = viewModel::copyDiagnosticsBundleJson,
                                onExportBackup = viewModel::exportBackupJsonToClipboard,
                                onImportBackup = viewModel::importBackupJsonFromClipboard,
                                onPanicRestore = viewModel::panicRestoreAll,
                                onOpenGestureNav = viewModel::openGestureNavSettings,
                                onRecheckDrivers = viewModel::recheckGpuDrivers,
                                onOpenInspector = { showInspectorPanel = true },
                                onOpenVaultPinSettings = {
                                    pinIsSetupMode = true
                                    pinErrorText = null
                                    showPinPanel = true
                                },
                                onOpenShadePanel = { showShadePanel = true },
                                onOpenWirelessDebugging = viewModel::openWirelessDebugging,
                            )
                        }
                    }

                    if (!isWide) {
                        GlassBottomNavBar(
                            selectedTab = state.selectedTab,
                            isLiteGlassMode = tokens.isLiteGlassMode,
                            language = state.preferences.language,
                            onSelectTab = { tab ->
                                viewModel.playClickSound(view)
                                viewModel.selectTab(tab)
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isWide) 18.dp else 94.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }
        }

        state.launchOverlay?.let { overlay ->
            GameLaunchLoadingScreen(
                overlay = overlay,
                telemetry = state.telemetry,
                isLiteGlassMode = state.preferences.isLiteGlassMode,
                hapticsEnabled = state.preferences.tactileHaptics,
                onLaunchNow = viewModel::launchNowSkipPipeline,
                onCancelAndRestore = viewModel::cancelLaunchAndRestore,
                onDismissFinished = viewModel::dismissLaunchOverlay,
            )
        }

        val adaptivePanelMode = if (isWideScreen || state.preferences.orientationLock == com.example.adb.OrientationLock.LANDSCAPE) {
            GlassPanelMode.SIDE_DRAWER
        } else {
            GlassPanelMode.BOTTOM_SHEET
        }
        GameProfilePanel(
            game = activeProfileGame,
            hardwareProfile = activeProfileGame?.let { state.hardwareProfiles[it.packageName] } ?: GameHardwareProfile(),
            lastRollbackProof = state.adb.lastRollbackProof,
            mode = adaptivePanelMode,
            hapticsEnabled = state.preferences.tactileHaptics,
            onDismiss = { profilePanelPkg = null },
            onSetPreset = { g, p -> viewModel.setGameBoostPreset(g.packageName, p) },
            onSetThermalCeiling = { g, c -> viewModel.setGameThermalCeiling(g.packageName, c) },
            onUpdateHardwareProfile = { g, transform -> viewModel.updateGameHardwareProfile(g.packageName, transform) },
            onPickCustomCover = { g ->
                pendingCoverPkg = g.packageName
                panelCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onResetCustomCover = { g -> viewModel.clearCustomCover(g.packageName) },
            onToggleFavorite = { g -> viewModel.toggleFavorite(g.packageName) },
            onToggleHidden = { g -> viewModel.toggleHiddenGame(g.packageName) },
            onBoostAndLaunch = { g -> viewModel.focusBoostAndLaunch(g) },
        )
        VaultPinPanel(
            visible = showPinPanel,
            isSetupMode = pinIsSetupMode,
            mode = adaptivePanelMode,
            errorText = pinErrorText,
            onDismiss = { showPinPanel = false; pinErrorText = null },
            onSubmitPin = { entered ->
                if (pinIsSetupMode) {
                    viewModel.saveVaultPin(entered)
                    showPinPanel = false
                    pinErrorText = null
                } else {
                    if (viewModel.unlockVaultWithPin(entered)) {
                        showPinPanel = false
                        pinErrorText = null
                    } else {
                        pinErrorText = "Incorrect PIN — try again"
                    }
                }
            },
            onClearPin = if (state.hasVaultPin) {
                {
                    viewModel.clearVaultPin()
                    showPinPanel = false
                    pinErrorText = null
                }
            } else null,
        )
        PackageDriverInspectorPanel(
            visible = showInspectorPanel,
            state = state,
            mode = GlassPanelMode.SIDE_DRAWER,
            onDismiss = { showInspectorPanel = false },
            onRecheckDrivers = viewModel::recheckGpuDrivers,
        )
        GameShadeControlPanel(
            visible = showShadePanel,
            snapshot = shadeSnapshot,
            mode = adaptivePanelMode,
            onDismiss = { showShadePanel = false },
            onToggleService = requestOrToggleShade,
            onAction = { action -> viewModel.handleShadeAction(action) },
        )
    }
}

@Composable
private fun HomeTelemetryContent(
    state: GameSpaceUiState,
    isWide: Boolean,
    lastPlayedGame: GameItem?,
    onToggleLite: () -> Unit,
    onProbePing: () -> Unit,
    onRecheckDrivers: () -> Unit,
    onOpenDns: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onDismissRebootNotice: () -> Unit,
    onDismissPostRebootGuide: () -> Unit,
    onDismissReturnSummary: () -> Unit,
    onDismissPostSession: () -> Unit,
    onCyclePreset: (GameItem) -> Unit,
    onLaunchGame: (GameItem) -> Unit,
    onOpenBoost: (GameItem) -> Unit,
    onToggleFavorite: (GameItem) -> Unit,
) {
    val tokens = LocalNeonTokens.current
    val prefs = state.preferences
    val showThermalWarn = state.telemetry.temperatureCelsius >= prefs.thermalCapCelsius.toFloat() ||
        state.telemetry.temperatureCelsius >= 38f ||
        state.displayProfile.thermalSeverity >= 2
    val showLowStorage = state.telemetry.isLowStoragePagingRisk

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(0.48f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CompactBrandHeader(state.greetingText, state.currentClockText, prefs.isLiteGlassMode, onToggleLite)
                StatusNoticesBlock(state, onDismissRebootNotice, onDismissReturnSummary)
                if (state.showPostRebootRepairGuide) {
                    PostRebootRepairGuideCard(onOpenWirelessDebugging, onDismissPostRebootGuide)
                }
                if (showThermalWarn) {
                    ThermalWarningBanner(
                        state.telemetry.temperatureCelsius,
                        state.displayProfile.thermalStatusLabel,
                        prefs.thermalCapCelsius,
                    )
                }
                if (showLowStorage) LowStorageWarningBanner(state.telemetry.storageFreeGb, onOpenStorage)
                state.postSessionSummary?.let { PostSessionSummaryCard(it, onDismissPostSession) }
                DeviceAndDriverTelemetryCard(telemetry = state.telemetry, onRecheckDrivers = onRecheckDrivers)
                DisplayMismatchBadge(state.displayProfile, prefs.preferredRefreshRateHz, lastPlayedGame?.boostPreset)
                CompactStatusPillsRow(state.telemetry, onProbePing, onOpenDns)
                LastFiveRamDeltaMiniBar(state.recentRamDeltas)
                lastPlayedGame?.let {
                    LastPlayedResumeCard(it, state.adb.mode, prefs.tactileHaptics, { onLaunchGame(it) }, { onCyclePreset(it) })
                }
            }
            Column(
                modifier = Modifier.weight(0.52f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GameDeckHeader(state.games.size, onOpenLibrary)
                state.games.forEach { game ->
                    QuickGameCard(game, prefs.tactileHaptics, { onLaunchGame(game) }, { onOpenBoost(game) }, { onToggleFavorite(game) }, { onCyclePreset(game) })
                }
                state.lastBoostReport?.let { BoostReportCard(report = it) }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 106.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CompactBrandHeader(state.greetingText, state.currentClockText, prefs.isLiteGlassMode, onToggleLite)
            StatusNoticesBlock(state, onDismissRebootNotice, onDismissReturnSummary)
            if (state.showPostRebootRepairGuide) {
                PostRebootRepairGuideCard(onOpenWirelessDebugging, onDismissPostRebootGuide)
            }
            if (showThermalWarn) {
                ThermalWarningBanner(
                    state.telemetry.temperatureCelsius,
                    state.displayProfile.thermalStatusLabel,
                    prefs.thermalCapCelsius,
                )
            }
            if (showLowStorage) LowStorageWarningBanner(state.telemetry.storageFreeGb, onOpenStorage)
            state.postSessionSummary?.let { PostSessionSummaryCard(it, onDismissPostSession) }
            DeviceAndDriverTelemetryCard(telemetry = state.telemetry, onRecheckDrivers = onRecheckDrivers)
            DisplayMismatchBadge(state.displayProfile, prefs.preferredRefreshRateHz, lastPlayedGame?.boostPreset)
            CompactStatusPillsRow(state.telemetry, onProbePing, onOpenDns)
            LastFiveRamDeltaMiniBar(state.recentRamDeltas)
            lastPlayedGame?.let {
                LastPlayedResumeCard(it, state.adb.mode, prefs.tactileHaptics, { onLaunchGame(it) }, { onCyclePreset(it) })
            }
            state.lastBoostReport?.let { BoostReportCard(report = it) }
            GameDeckHeader(state.games.size, onOpenLibrary)
            state.games.forEach { game ->
                QuickGameCard(game, prefs.tactileHaptics, { onLaunchGame(game) }, { onOpenBoost(game) }, { onToggleFavorite(game) }, { onCyclePreset(game) })
            }
            if (state.games.isEmpty()) {
                BlueNeonGlassCard {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No games selected", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary))
                        Text("Open Library → Device Apps to add games.", style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusNoticesBlock(
    state: GameSpaceUiState,
    onDismissReboot: () -> Unit,
    onDismissReturn: () -> Unit,
) {
    val tokens = LocalNeonTokens.current
    state.rebootRecoveredNotice?.let { msg ->
        NoticePill(msg, StatusEmerald, onDismissReboot)
    }
    state.returnSummaryNotice?.let { msg ->
        NoticePill(msg, tokens.accent, onDismissReturn)
    }
}

@Composable
private fun NoticePill(text: String, tint: Color, onClick: () -> Unit) {
    val tokens = LocalNeonTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.58f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun CompactBrandHeader(greeting: String, clock: String, isLiteGlassMode: Boolean, onToggleLite: () -> Unit) {
    val tokens = LocalNeonTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            NeonCrestEmblem(size = 40.dp)
            Column {
                Text("xCHAMi STUDIO • $clock", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold, letterSpacing = 1.sp))
                Text("$greeting, GameSpace", style = MaterialTheme.typography.titleLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        JellyGlassButton(onClick = onToggleLite, primary = isLiteGlassMode || tokens.isUltraFlatCooling, height = 48.dp, cornerRadius = 16.dp, testTag = "lite_glass_toggle_btn") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = "Toggle Lite Mode", tint = if (isLiteGlassMode || tokens.isUltraFlatCooling) tokens.onAccent else tokens.accent, modifier = Modifier.size(16.dp))
                Text(tokens.thermalGlassTier.badge, style = MaterialTheme.typography.labelMedium.copy(color = if (isLiteGlassMode || tokens.isUltraFlatCooling) tokens.onAccent else tokens.textPrimary, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun GameDeckHeader(count: Int, onOpenLibrary: () -> Unit) {
    val tokens = LocalNeonTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text("Quick Launch Deck", style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
            Text("$count active • tap badge to cycle profile", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        }
        JellyGlassButton(onClick = onOpenLibrary, primary = false, height = 48.dp, cornerRadius = 14.dp, testTag = "open_library_btn") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                Text("Library", style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

/**
 * Extra addition #1: Floating 4-tab Jelly Glass bottom navigation bar with a gliding neon pill indicator.
 */
@Composable
fun GlassBottomNavBar(
    selectedTab: NavTab,
    isLiteGlassMode: Boolean,
    language: AppLanguage = AppLanguage.EN,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val tabs = NavTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        highlighted = true,
        contentPadding = PaddingValues(6.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(54.dp)) {
            val slotW = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotW * selectedIndex,
                animationSpec = spring(
                    dampingRatio = if (isLiteGlassMode) Spring.DampingRatioNoBouncy else 0.78f,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "glidingNeonNav",
            )
            // Gliding neon active capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotW)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(tokens.accent, tokens.accentSecondary)))
                    .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(22.dp)),
            )
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("dock_${tab.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = LocalizedLabels.tabLabel(tab, language),
                            tint = if (selected) tokens.onAccent else tokens.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = LocalizedLabels.tabLabel(tab, language),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (selected) tokens.onAccent else tokens.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: NavTab): ImageVector = when (tab) {
    NavTab.HOME -> Icons.Rounded.Home
    NavTab.LIBRARY -> Icons.Rounded.Apps
    NavTab.BOOST -> Icons.Rounded.Bolt
    NavTab.SETTINGS -> Icons.Rounded.Settings
}
