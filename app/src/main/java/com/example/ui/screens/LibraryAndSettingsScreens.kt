package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.AdbConnectionMode
import com.example.adb.OrientationLock
import com.example.model.GameItem
import com.example.model.GameSpaceUiState
import com.example.model.LibraryFilter
import com.example.model.LibraryViewMode
import com.example.ui.components.AdbHealthRing
import com.example.ui.components.BlueNeonGlassCard
import com.example.ui.components.GameArtworkImage
import com.example.ui.components.JellyGlassButton
import com.example.ui.components.NeonFilterChip
import com.example.ui.components.ProfileBadgePill
import com.example.ui.components.ThermalCeilingChip
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.NeonAccentSwatches
import com.example.ui.theme.NeonThemeId
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed

@Composable
fun LibraryScreen(
    state: GameSpaceUiState,
    filteredItems: List<GameItem>,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectViewMode: (LibraryViewMode) -> Unit = {},
    onRescan: () -> Unit,
    onToggleFavorite: (GameItem) -> Unit,
    onToggleSelected: (GameItem) -> Unit,
    onCyclePreset: (GameItem) -> Unit,
    onCycleThermalCeiling: (GameItem) -> Unit = {},
    onSetCustomCover: (GameItem, Uri) -> Unit = { _, _ -> },
    onOpenGameProfile: (GameItem) -> Unit = {},
    onRequestUnlockVault: () -> Unit = {},
    onBoostAndLaunch: (GameItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val isDeviceApps = state.libraryFilter == LibraryFilter.DEVICE
    val isHiddenLocked = state.libraryFilter == LibraryFilter.HIDDEN && state.hasVaultPin && !state.isVaultUnlocked
    val isAdbReady = state.adb.mode == AdbConnectionMode.BOUND_REAL
    var pendingCoverItem by remember { mutableStateOf<GameItem?>(null) }
    val pickCoverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = pendingCoverItem
        pendingCoverItem = null
        if (uri != null && target != null) {
            onSetCustomCover(target, uri)
        }
    }
    val launchCoverPicker: (GameItem) -> Unit = { item ->
        pendingCoverItem = item
        pickCoverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Game Library", style = MaterialTheme.typography.headlineSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                    Text("${filteredItems.size} items • tap badge to cycle profile", style = MaterialTheme.typography.labelMedium.copy(color = tokens.textSecondary))
                }
                JellyGlassButton(onClick = onRescan, primary = false, height = 48.dp, testTag = "lib_rescan_btn") {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = tokens.accent)
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.librarySearch,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.accent) },
                placeholder = { Text("Search games or package…") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().testTag("lib_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilter.entries.forEach { f ->
                    NeonFilterChip(f.label, state.libraryFilter == f, { onSelectFilter(f) }, testTag = "lib_filter_${f.id}")
                }
            }
        }

        if (!isDeviceApps) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LibraryViewMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            LibraryViewMode.CAROUSEL -> Icons.Rounded.ViewCarousel
                            LibraryViewMode.GRID -> Icons.Rounded.GridView
                            LibraryViewMode.LIST -> Icons.Rounded.ViewList
                        }
                        val selected = state.libraryViewMode == mode
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) tokens.accentSoft else tokens.glassFill.copy(alpha = 0.7f))
                                .border(1.dp, if (selected) tokens.accentBorder else tokens.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { onSelectViewMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("lib_view_${mode.id}"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, contentDescription = mode.label, tint = if (selected) tokens.accent else tokens.textSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) tokens.accent else tokens.textSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (isHiddenLocked) {
            item {
                BlueNeonGlassCard(highlighted = true, cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(28.dp))
                        Text("Hidden Vault Locked", style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                        Text("Enter your Vault PIN to view hidden titles.", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                        JellyGlassButton(
                            onClick = onRequestUnlockVault,
                            primary = true,
                            height = 48.dp,
                            testTag = "lib_unlock_vault_btn",
                        ) {
                            Text("Unlock Vault", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        } else if (filteredItems.isEmpty()) {
            item {
                BlueNeonGlassCard {
                    Text(
                        text = if (state.libraryFilter == LibraryFilter.HIDDEN) "No hidden titles yet. Open any game profile panel to hide it."
                        else "No matching games or apps found.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary),
                    )
                }
            }
        } else if (!isDeviceApps && state.libraryViewMode == LibraryViewMode.CAROUSEL) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(filteredItems, key = { it.packageName }) { item ->
                        BlueNeonGlassCard(
                            modifier = Modifier.width(268.dp),
                            highlighted = item.isFavorite,
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                                ) {
                                    GameArtworkImage(game = item, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC050811)))))
                                    Row(
                                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ProfileBadgePill(preset = item.boostPreset, onClick = { onCyclePreset(item) })
                                        ThermalCeilingChip(ceilingC = item.thermalCeilingC, onClick = { onCycleThermalCeiling(item) })
                                        if (isAdbReady) AdbReadyChip()
                                    }
                                    Row(modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                                        IconButton(
                                            onClick = { onOpenGameProfile(item) },
                                            modifier = Modifier.testTag("lib_carousel_profile_${item.packageName}"),
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Open game profile panel", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onToggleFavorite(item) }) {
                                            Icon(
                                                imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                contentDescription = "Favorite",
                                                tint = if (item.isFavorite) tokens.accent else Color.White,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.genre} • ${if (item.isInstalled) "Installed" else "Showcase"}", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFB8D9F5)), maxLines = 1)
                                    }
                                }
                                Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    JellyGlassButton(
                                        onClick = { onBoostAndLaunch(item) },
                                        primary = true,
                                        hapticsEnabled = state.preferences.tactileHaptics,
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 48.dp,
                                        cornerRadius = 14.dp,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                                            Text("Boost & Launch", style = MaterialTheme.typography.labelMedium.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (!isDeviceApps && state.libraryViewMode == LibraryViewMode.GRID) {
            items(filteredItems.chunked(2)) { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        BlueNeonGlassCard(
                            modifier = Modifier.weight(1f),
                            highlighted = item.isFavorite,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.15f)
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                                ) {
                                    GameArtworkImage(game = item, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC050811)))))
                                    Row(
                                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        ProfileBadgePill(preset = item.boostPreset, onClick = { onCyclePreset(item) })
                                    }
                                    IconButton(
                                        onClick = { onOpenGameProfile(item) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .testTag("lib_grid_profile_${item.packageName}"),
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Open game profile panel", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge.copy(color = Color.White, fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ThermalCeilingChip(ceilingC = item.thermalCeilingC, onClick = { onCycleThermalCeiling(item) })
                                    Spacer(Modifier.weight(1f))
                                    JellyGlassButton(
                                        onClick = { onBoostAndLaunch(item) },
                                        primary = true,
                                        hapticsEnabled = state.preferences.tactileHaptics,
                                        height = 48.dp,
                                        cornerRadius = 12.dp,
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = "Launch ${item.title}", tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items(filteredItems, key = { it.packageName }) { item ->
                BlueNeonGlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameArtworkImage(
                            game = item,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, tokens.glassBorder, RoundedCornerShape(14.dp))
                                .clickable(enabled = !isDeviceApps) { launchCoverPicker(item) },
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                ProfileBadgePill(
                                    preset = item.boostPreset,
                                    onClick = { onCyclePreset(item) },
                                )
                                if (!isDeviceApps) {
                                    ThermalCeilingChip(
                                        ceilingC = item.thermalCeilingC,
                                        onClick = { onCycleThermalCeiling(item) },
                                    )
                                }
                                if (isAdbReady && !isDeviceApps) AdbReadyChip()
                            }
                            Text(
                                text = if (isDeviceApps) {
                                    if (item.isSystemProtected) "Protected system app" else item.packageName
                                } else {
                                    "${item.genre} • ${if (item.isInstalled) "Installed" else "Showcase"} • Tap art for cover"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!isDeviceApps) {
                            IconButton(
                                onClick = { onOpenGameProfile(item) },
                                modifier = Modifier.testTag("lib_profile_${item.packageName}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Open game profile panel",
                                    tint = tokens.accent,
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(item) }) {
                                Icon(
                                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = "Favorite",
                                    tint = if (item.isFavorite) tokens.accent else tokens.textSecondary,
                                )
                            }
                            JellyGlassButton(
                                onClick = { onBoostAndLaunch(item) },
                                primary = true,
                                hapticsEnabled = state.preferences.tactileHaptics,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = "Boost and launch", tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            JellyGlassButton(
                                onClick = { onToggleSelected(item) },
                                primary = !item.isSelected,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                            ) {
                                Text(
                                    text = if (item.isSelected) "Remove" else "Add",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (!item.isSelected) tokens.onAccent else tokens.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdbReadyChip() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StatusEmerald.copy(alpha = 0.16f))
            .border(1.dp, StatusEmerald.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp),
    ) {
        Text(
            text = "ADB",
            style = MaterialTheme.typography.labelSmall.copy(color = StatusEmerald, fontWeight = FontWeight.Bold, fontSize = 8.sp),
        )
    }
}

@Composable
fun SettingsScreen(
    state: GameSpaceUiState,
    onSetTheme: (NeonThemeId) -> Unit,
    onSetAccent: (Long?) -> Unit,
    onToggleLiteGlass: () -> Unit,
    onToggleAdaptiveGlass: () -> Unit = {},
    onSetLanguage: (com.example.model.AppLanguage) -> Unit = {},
    onToggleKeepScreenOn: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleSfx: () -> Unit,
    onSetOrientation: (OrientationLock) -> Unit,
    onSetThermalCap: (Int) -> Unit,
    onToggleAudioDuck: () -> Unit,
    onClearLauncherCache: () -> Unit,
    onToggleAdbDaemon: () -> Unit,
    onRestoreAllDefaults: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onCopyJsonBundle: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onPanicRestore: () -> Unit = {},
    onOpenGestureNav: () -> Unit = {},
    onRecheckDrivers: () -> Unit = {},
    onOpenInspector: () -> Unit = {},
    onOpenVaultPinSettings: () -> Unit = {},
    onOpenShadePanel: () -> Unit = {},
    onOpenWirelessDebugging: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val prefs = state.preferences
    val adb = state.adb

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = com.example.model.LocalizedLabels.settingsTitle(prefs.language),
            style = MaterialTheme.typography.headlineSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
        )

        // Low-End Lite Mode & Display
        BlueNeonGlassCard(highlighted = true, cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Performance & Adaptive Glass", style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                SettingSwitch(
                    "Thermal-Aware Adaptive Glass",
                    "<38°C Full Neon • 38–41°C Lite • ≥42°C Ultra-Flat Cooling (Now: ${tokens.thermalGlassTier.badge})",
                    prefs.adaptiveGlassEnabled,
                ) { onToggleAdaptiveGlass() }
                SettingSwitch("Lite Glass Mode", "Swaps live blur for low-RAM gradients & auto-trims image cache", prefs.isLiteGlassMode) { onToggleLiteGlass() }
                SettingSwitch("Keep Screen Awake", "Prevents display sleep while launcher is active", prefs.keepScreenOn) { onToggleKeepScreenOn() }
                SettingSwitch("Jelly Haptics", "Springy tactile press vibration", prefs.tactileHaptics) { onToggleHaptics() }
                SettingSwitch("Soft UI Clicks", "Subtle click feedback sound", prefs.softClickSounds) { onToggleSfx() }
                SettingSwitch("Audio Focus Duck Alerts", "Request duck focus during sessions to soften notifications", prefs.audioFocusDuckEnabled) { onToggleAudioDuck() }
                Spacer(Modifier.height(4.dp))
                Text("Language (EN / සිංහල / Singlish)", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.example.model.AppLanguage.entries.forEach { lang ->
                        NeonFilterChip(
                            label = lang.label,
                            selected = prefs.language == lang,
                            onClick = { onSetLanguage(lang) },
                            modifier = Modifier.weight(1f),
                            testTag = "lang_${lang.id}",
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Thermal Cap Cooldown Alert", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(38, 40, 42, 44).forEach { cap ->
                        NeonFilterChip(
                            label = "${cap}°C",
                            selected = prefs.thermalCapCelsius == cap,
                            onClick = { onSetThermalCap(cap) },
                            modifier = Modifier.weight(1f),
                            testTag = "thermal_cap_$cap",
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Orientation Lock", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationLock.entries.forEach { lock ->
                        NeonFilterChip(lock.label, prefs.orientationLock == lock, { onSetOrientation(lock) }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = onClearLauncherCache,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        testTag = "settings_clear_launcher_cache_btn",
                    ) {
                        Text(
                            text = "Clear Cache",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                        )
                    }
                    JellyGlassButton(
                        onClick = onRecheckDrivers,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        testTag = "settings_recheck_gpu_btn",
                    ) {
                        Text(
                            text = "Re-check GPU",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                JellyGlassButton(
                    onClick = onOpenGestureNav,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    testTag = "settings_gesture_nav_btn",
                ) {
                    Text(
                        text = "Edge-Touch & Gesture Navigation Settings",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = onOpenInspector,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        testTag = "settings_open_inspector_btn",
                    ) {
                        Text("Driver Inspector", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(
                        onClick = onOpenVaultPinSettings,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        testTag = "settings_vault_pin_btn",
                    ) {
                        Text(
                            text = if (state.hasVaultPin) "Vault PIN (On)" else "Set Vault PIN",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                JellyGlassButton(
                    onClick = onOpenShadePanel,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    testTag = "settings_open_shade_btn",
                ) {
                    Text(
                        text = "In-Game Notification Shade (12 Quick Tools)",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Blue Neon Theme Engine (NO Sakura)
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = tokens.accent)
                    Text("Blue Neon Themes", style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                }
                NeonThemeId.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { preset ->
                            val selected = prefs.themeId == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(preset.canvas)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) tokens.accent else preset.glassBorder, RoundedCornerShape(16.dp))
                                    .clickable { onSetTheme(preset) }
                                    .padding(12.dp)
                                    .testTag("theme_${preset.id}"),
                            ) {
                                Column {
                                    Text(preset.displayName, style = MaterialTheme.typography.labelLarge.copy(color = preset.textPrimary, fontWeight = FontWeight.Bold))
                                    Text(preset.tagline, style = MaterialTheme.typography.labelSmall.copy(color = preset.textSecondary, fontSize = 10.sp), maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Text("Accent Swatches", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonAccentSwatches.forEach { (name, hex) ->
                        val active = prefs.customAccentHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color.Transparent, CircleShape)
                                .clickable { onSetAccent(hex) }
                                .testTag("swatch_$name"),
                        )
                    }
                }
            }
        }

        // ADB/AIDL, Snapshot Manager & Reboot Recovery
        BlueNeonGlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AdbHealthRing(mode = adb.mode, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ADB & Snapshot Manager", style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                        Text(
                            text = "${adb.mode.label} • Snapshot: ${if (adb.originalScalesSnapshot != null) "Saved" else "Clean"}",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        )
                    }
                }
                Text(
                    text = "Reboot-Recovery Guard checks device uptime on launch to restore saved animation scales and `wm size` if a reboot interrupted a focus session.",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onToggleAdbDaemon, primary = false, modifier = Modifier.weight(1f)) {
                        Text(if (adb.mode == AdbConnectionMode.DISCONNECTED) "Start Worker" else "Stop Worker", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                    JellyGlassButton(onClick = onRestoreAllDefaults, primary = false, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Rollback", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(onClick = onOpenWirelessDebugging, primary = false, modifier = Modifier.weight(1f)) {
                        Text("Wireless Debug", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                    }
                    JellyGlassButton(onClick = onCopyDiagnostics, primary = false, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("Export Log", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = onCopyJsonBundle,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_copy_json_bundle_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text("JSON Bundle", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                        }
                    }
                    JellyGlassButton(
                        onClick = onPanicRestore,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_panic_restore_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = StatusRed, modifier = Modifier.size(16.dp))
                            Text("Panic Restore", style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Bold))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JellyGlassButton(
                        onClick = onExportBackup,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_export_backup_btn",
                    ) {
                        Text("Backup JSON", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
                    }
                    JellyGlassButton(
                        onClick = onImportBackup,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_import_backup_btn",
                    ) {
                        Text("Restore JSON", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // Play Store & QUERY_ALL_PACKAGES notes
        BlueNeonGlassCard(cornerRadius = 20.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("xCHAMi STUDIO • Permissions & Policy", style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
                    Text(
                        text = "• Uses scoped `<queries>` (ACTION_MAIN + CATEGORY_LAUNCHER) instead of restricted QUERY_ALL_PACKAGES.\n• Zero fake GPU/CPU overclocking, zero `pm uninstall`, zero ads or tracking.\n• Clean Preview Fallback when ADB UID 2000 isn't bound.",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    )
                }
            }
        }

        // Clean Uninstall / Reset Checklist
        BlueNeonGlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Clean Uninstall / Reset Checklist",
                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "1. Tap Panic Restore above to revert animation scales, DPI, netpolicy & driver keys.\n2. Confirm snapshot reads 'Clean' in ADB & Snapshot Manager.\n3. Export JSON Backup if you want to keep per-game profiles.\n4. Stop the on-demand ADB worker before uninstalling.",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val tokens = LocalNeonTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary), maxLines = 2)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
        )
    }
}
