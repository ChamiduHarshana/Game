package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.AnimationScales
import com.example.adb.GameDownscalePreset
import com.example.adb.GameHardwareProfile
import com.example.adb.GameModeTarget
import com.example.adb.GraphicsDriverPipeline
import com.example.adb.RollbackProof
import com.example.model.GameBoostPreset
import com.example.model.GameItem
import com.example.model.GameSpaceUiState
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed

@Composable
fun GameProfilePanel(
    game: GameItem?,
    hardwareProfile: GameHardwareProfile = GameHardwareProfile(),
    lastRollbackProof: RollbackProof? = null,
    mode: GlassPanelMode,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSetPreset: (GameItem, GameBoostPreset) -> Unit,
    onSetThermalCeiling: (GameItem, Int) -> Unit,
    onUpdateHardwareProfile: (GameItem, (GameHardwareProfile) -> GameHardwareProfile) -> Unit = { _, _ -> },
    onPickCustomCover: (GameItem) -> Unit,
    onResetCustomCover: (GameItem) -> Unit,
    onToggleFavorite: (GameItem) -> Unit,
    onToggleHidden: (GameItem) -> Unit,
    onBoostAndLaunch: (GameItem) -> Unit,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassPanel(
        visible = game != null,
        title = game?.title ?: "Game Profile",
        subtitle = game?.packageName,
        mode = mode,
        onDismiss = onDismiss,
        testTag = "game_profile_panel",
    ) {
        if (game == null) return@BlueNeonGlassPanel

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameArtworkImage(
                game = game,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, tokens.accentBorder, RoundedCornerShape(16.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${game.genre} • ${if (game.isInstalled) "Installed" else "Showcase"}",
                    style = MaterialTheme.typography.labelMedium.copy(color = tokens.accent, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = if (game.isHidden) "Hidden in Vault" else "Visible in Library",
                    style = MaterialTheme.typography.labelSmall.copy(color = if (game.isHidden) StatusAmber else tokens.textSecondary),
                )
            }
        }

        Text("Boost Profile", style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameBoostPreset.entries.forEach { preset ->
                NeonFilterChip(
                    label = preset.shortBadge,
                    selected = game.boostPreset == preset,
                    onClick = { onSetPreset(game, preset) },
                    modifier = Modifier.weight(1f),
                    testTag = "panel_preset_${preset.id}",
                )
            }
        }

        Text("Per-Game Thermal Ceiling", style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(38, 40, 42, 44).forEach { cap ->
                NeonFilterChip(
                    label = "${cap}°C",
                    selected = game.thermalCeilingC == cap,
                    onClick = { onSetThermalCeiling(game, cap) },
                    modifier = Modifier.weight(1f),
                    testTag = "panel_cap_$cap",
                )
            }
        }

        Text("Hardware Profile Matrix", style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
        Text("cmd game Mode", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameModeTarget.entries.forEach { target ->
                NeonFilterChip(
                    label = target.label,
                    selected = hardwareProfile.gameMode == target,
                    onClick = { onUpdateHardwareProfile(game) { it.copy(gameMode = target) } },
                    modifier = Modifier.weight(1f),
                    testTag = "matrix_mode_${target.id}",
                )
            }
        }
        Text("GPU Downscale Ratio", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameDownscalePreset.entries.forEach { ds ->
                NeonFilterChip(
                    label = ds.label,
                    selected = hardwareProfile.downscale == ds,
                    onClick = { onUpdateHardwareProfile(game) { it.copy(downscale = ds) } },
                    testTag = "matrix_ds_${ds.id}",
                )
            }
        }
        Text("Graphics Driver / ANGLE", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GraphicsDriverPipeline.entries.forEach { drv ->
                NeonFilterChip(
                    label = drv.label,
                    selected = hardwareProfile.driver == drv,
                    onClick = { onUpdateHardwareProfile(game) { it.copy(driver = drv) } },
                    modifier = Modifier.weight(1f),
                    testTag = "matrix_drv_${drv.id}",
                )
            }
        }
        Text("Animation Scale & Whitelist Preset", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1.0f to "1.0x", 0.5f to "0.5x", 0f to "0x").forEach { (sc, label) ->
                NeonFilterChip(
                    label = label,
                    selected = hardwareProfile.animScales.windowScale == sc,
                    onClick = { onUpdateHardwareProfile(game) { it.copy(animScales = AnimationScales(sc, sc, sc)) } },
                    modifier = Modifier.weight(1f),
                    testTag = "matrix_scale_$label",
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("None", "Social", "Media", "Shop").forEach { wl ->
                NeonFilterChip(
                    label = wl,
                    selected = hardwareProfile.whitelistPreset == wl,
                    onClick = { onUpdateHardwareProfile(game) { it.copy(whitelistPreset = wl) } },
                    modifier = Modifier.weight(1f),
                    testTag = "matrix_wl_$wl",
                )
            }
        }
        lastRollbackProof?.let { RollbackProofBadge(proof = it) }

        Text("Artwork & Privacy", style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyGlassButton(
                onClick = { onPickCustomCover(game) },
                primary = false,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                testTag = "panel_pick_cover_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                    Text("Cover", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
                }
            }
            if (game.customCoverBitmap != null) {
                JellyGlassButton(
                    onClick = { onResetCustomCover(game) },
                    primary = false,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    testTag = "panel_reset_cover_btn",
                ) {
                    Text("Reset Art", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyGlassButton(
                onClick = { onToggleFavorite(game) },
                primary = false,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                testTag = "panel_fav_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(if (game.isFavorite) "Favorited" else "Favorite", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                }
            }
            JellyGlassButton(
                onClick = { onToggleHidden(game) },
                primary = false,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                testTag = "panel_hide_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        if (game.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = if (game.isHidden) StatusEmerald else StatusAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(if (game.isHidden) "Unhide" else "Hide", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                }
            }
        }

        JellyGlassButton(
            onClick = {
                onDismiss()
                onBoostAndLaunch(game)
            },
            primary = true,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
            testTag = "panel_launch_btn",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                Text("Boost & Launch", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
fun VaultPinPanel(
    visible: Boolean,
    isSetupMode: Boolean,
    mode: GlassPanelMode,
    errorText: String?,
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onClearPin: (() -> Unit)? = null,
) {
    val tokens = LocalNeonTokens.current
    var pinInput by remember(visible, isSetupMode) { mutableStateOf("") }

    BlueNeonGlassPanel(
        visible = visible,
        title = if (isSetupMode) "Set Hidden Vault PIN" else "Unlock Hidden Vault",
        subtitle = "Stored locally as salted SHA-256 hash",
        mode = mode,
        onDismiss = onDismiss,
        testTag = "vault_pin_panel",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
            Text(
                text = if (isSetupMode) "Choose a 4–6 digit PIN to protect hidden titles."
                else "Enter your PIN to reveal hidden games.",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
            )
        }

        OutlinedTextField(
            value = pinInput,
            onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
            label = { Text("4–6 digit PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("vault_pin_input"),
        )

        errorText?.let {
            Text(it, style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Medium))
        }

        JellyGlassButton(
            onClick = { onSubmitPin(pinInput) },
            primary = true,
            enabled = pinInput.length >= 4,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
            testTag = "vault_pin_submit_btn",
        ) {
            Text(
                text = if (isSetupMode) "Save Vault PIN" else "Unlock Vault",
                style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold),
            )
        }

        if (onClearPin != null && isSetupMode) {
            JellyGlassButton(
                onClick = onClearPin,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "vault_pin_remove_btn",
            ) {
                Text("Remove Vault PIN", style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
fun PackageDriverInspectorPanel(
    visible: Boolean,
    state: GameSpaceUiState,
    mode: GlassPanelMode,
    onDismiss: () -> Unit,
    onRecheckDrivers: () -> Unit,
) {
    val tokens = LocalNeonTokens.current
    val id = state.telemetry.identity
    val drv = state.telemetry.drivers
    val disp = state.displayProfile
    val protectedCount = state.detectedApps.count { it.isSystemProtected }
    val hiddenCount = state.games.count { it.isHidden }

    BlueNeonGlassPanel(
        visible = visible,
        title = "Package & Driver Inspector",
        subtitle = "xCHAMi STUDIO • Read-only hardware & visibility report",
        mode = mode,
        onDismiss = onDismiss,
        testTag = "package_driver_inspector_panel",
    ) {
        BlueNeonGlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Device & SoC", style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                InspectorKv("Model", "${id.manufacturer} ${id.model}".trim())
                InspectorKv("Android", "Android ${id.androidVersion} (API ${id.apiLevel})")
                InspectorKv("SoC", "${id.socName} (${id.cpuCores} cores)")
            }
        }
        BlueNeonGlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GPU & Display Drivers", style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                InspectorKv("Family", drv.driverFamily)
                InspectorKv("Renderer", drv.glRenderer)
                InspectorKv("OpenGL ES", drv.glVersion)
                InspectorKv("Vulkan", drv.vulkanLabel)
                InspectorKv("Cached At", drv.cachedAtLabel)
                InspectorKv("Modes", disp.supportedRefreshRates.joinToString(" / ") { "${it}Hz" })
                InspectorKv("Resolution", disp.resolutionLabel)
            }
        }
        BlueNeonGlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Package Visibility (No QUERY_ALL_PACKAGES)", style = MaterialTheme.typography.labelLarge.copy(color = StatusEmerald, fontWeight = FontWeight.Bold))
                InspectorKv("Visible Launcher Apps", "${state.detectedApps.size}")
                InspectorKv("System / IME / Carrier Locked", "$protectedCount")
                InspectorKv("Selected Library Games", "${state.games.size}")
                InspectorKv("Hidden Vault Titles", "$hiddenCount")
            }
        }
        JellyGlassButton(
            onClick = onRecheckDrivers,
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
            testTag = "inspector_recheck_gpu_btn",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                Text("Re-check GPU Drivers", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun InspectorKv(label: String, value: String) {
    val tokens = LocalNeonTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
