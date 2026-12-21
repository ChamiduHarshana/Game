package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.DisplayGraphicsProfile
import com.example.model.CpuFocusMode
import com.example.model.GameBoostPreset
import com.example.model.GameItem
import com.example.model.GameSensitivityPreset
import com.example.model.RamOptimizeResult
import com.example.model.TelemetrySnapshot
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 1. CPU Focus Module — Eco / Balanced / Performance selector with live/sampled load
 *    and thermal awareness. Safe on unrooted Android (no fake overclock claims).
 */
@Composable
fun CpuFocusModuleCard(
    selectedMode: CpuFocusMode,
    telemetry: TelemetrySnapshot,
    thermalCapCelsius: Int,
    onSelectMode: (CpuFocusMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val hot = telemetry.temperatureCelsius >= thermalCapCelsius.toFloat()
    val warm = telemetry.temperatureCelsius >= 38f
    val loadText = telemetry.cpuUsagePercent?.let { "$it%" }
        ?: telemetry.cpuFreqMhz?.let { "$it MHz" }
        ?: "OS Restricted"

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_cpu_focus"),
        highlighted = selectedMode == CpuFocusMode.PERFORMANCE,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = Icons.Rounded.Speed,
                title = "CPU Focus",
                subtitle = "Scheduler hint • trims launcher tasks",
                badgeText = loadText,
                badgeColor = if (hot) StatusRed else if (warm) StatusAmber else tokens.accent,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CpuFocusMode.entries.forEach { mode ->
                    NeonFilterChip(
                        label = mode.label,
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.weight(1f),
                        testTag = "cpu_mode_${mode.id}",
                    )
                }
            }
            Text(
                text = "${selectedMode.hint} • GameManager: ${selectedMode.gameManagerMode} (${telemetry.cpuStatusNote})",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
            )
            if (hot || warm) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background((if (hot) StatusRed else StatusAmber).copy(alpha = 0.14f))
                        .border(1.dp, (if (hot) StatusRed else StatusAmber).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Thermostat,
                        contentDescription = "Thermal status",
                        tint = if (hot) StatusRed else StatusAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s: %.1f°C — Eco mode recommended if frame pacing dips.",
                            if (hot) "Thermal cap reached" else "Device warming",
                            telemetry.temperatureCelsius,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
                    )
                }
            }
        }
    }
}

/**
 * 2. RAM Optimizer Module — One-tap "Free Up RAM" Jelly Glass button with real
 *    before-vs-after freed RAM and launcher-only cache trim summary.
 */
@Composable
fun RamOptimizerModuleCard(
    telemetry: TelemetrySnapshot,
    lastResult: RamOptimizeResult?,
    recentDeltas: List<Int> = emptyList(),
    hapticsEnabled: Boolean,
    onFreeUpRam: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val tint = if (telemetry.ramPercent > 82) StatusAmber else tokens.accent

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_ram_optimizer"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = Icons.Rounded.Memory,
                title = "RAM Optimizer",
                subtitle = String.format(Locale.US, "%.1f / %.1f GB used", telemetry.ramUsedGb, telemetry.ramTotalGb),
                badgeText = "${telemetry.ramPercent}%",
                badgeColor = tint,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(tokens.canvas.copy(alpha = 0.72f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(telemetry.ramFraction.coerceIn(0.04f, 1f))
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(tint, tokens.accentSecondary))),
                )
            }
            JellyGlassButton(
                onClick = onFreeUpRam,
                primary = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "ram_free_up_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                    Text("Free Up RAM", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                }
            }
            lastResult?.let { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.canvas.copy(alpha = 0.6f))
                        .border(1.dp, tokens.glassBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Before ${res.beforeMb} MB → After ${res.afterMb} MB",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = String.format(Locale.US, "Cache trimmed %.1f MB • System Δ %d MB", res.cacheTrimmedMb, res.systemFreedMb),
                            style = MaterialTheme.typography.labelSmall.copy(color = StatusEmerald, fontSize = 11.sp),
                        )
                    }
                    Text(res.timestampLabel, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp))
                }
            } ?: Text(
                text = "Trims only xCHAMi ImageCache & temp buffers (game data untouched).",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
            )
            LastFiveRamDeltaMiniBar(deltas = recentDeltas)
        }
    }
}

/**
 * 3. GPU Render Helper Module — Displays cached OpenGL ES / Vulkan / renderer info
 *    and toggles auto-disabling heavy live blur before game launch.
 */
@Composable
fun GpuRenderHelperModuleCard(
    displayProfile: DisplayGraphicsProfile,
    autoDropBlur: Boolean,
    isLiteGlassMode: Boolean,
    driverCachedAt: String = "Pending",
    preserveShaderCache: Boolean = true,
    dexoptStatusBadge: String = "Read-only • Tap Check",
    onToggleAutoDropBlur: () -> Unit,
    onTogglePreserveShaderCache: () -> Unit = {},
    onInspectDexopt: () -> Unit = {},
    onRecheckDrivers: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_gpu_render"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = Icons.Rounded.BlurOff,
                title = "GPU Render Helper",
                subtitle = displayProfile.driverFamily,
                badgeText = displayProfile.vulkanLabel,
                badgeColor = tokens.accent,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.canvas.copy(alpha = 0.62f))
                    .border(1.dp, tokens.glassBorder, RoundedCornerShape(12.dp))
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = displayProfile.gpuRenderer,
                        style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isLiteGlassMode) "Lite Mode • Cached $driverCachedAt"
                        else "Cached $driverCachedAt • 0 polling drain",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    )
                }
                IconButton(onClick = onRecheckDrivers, modifier = Modifier.testTag("boost_recheck_gpu_btn")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-check GPU drivers", tint = tokens.accent, modifier = Modifier.size(18.dp))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleAutoDropBlur),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-drop live blur on launch", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                    Text("Releases backdrop & glow GPU layer before game focus", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                }
                Switch(
                    checked = autoDropBlur,
                    onCheckedChange = { onToggleAutoDropBlur() },
                    colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                    modifier = Modifier.testTag("gpu_auto_drop_blur_switch"),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onTogglePreserveShaderCache),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shader / Pipeline Cache Lock", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                    Text("Skips shader, GL, Vulkan & code_cache files on RAM trim", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                }
                Switch(
                    checked = preserveShaderCache,
                    onCheckedChange = { onTogglePreserveShaderCache() },
                    colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                    modifier = Modifier.testTag("gpu_preserve_shader_switch"),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.canvas.copy(alpha = 0.56f))
                    .border(1.dp, tokens.glassBorder.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ART / Dexopt Status (Read-Only)",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = dexoptStatusBadge,
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                JellyGlassButton(
                    onClick = onInspectDexopt,
                    primary = false,
                    height = 48.dp,
                    cornerRadius = 12.dp,
                    testTag = "gpu_check_dexopt_btn",
                ) {
                    Text("Check", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/**
 * 4. Battery & Thermal Module — Live Battery %, temp alert (>= 42°C / cap),
 *    and one-tap shortcut to exempt the selected game from Battery Optimization (Doze).
 */
@Composable
fun BatteryThermalModuleCard(
    telemetry: TelemetrySnapshot,
    thermalCapCelsius: Int,
    selectedGameTitle: String,
    cooldownRemainingSeconds: Int = 0,
    thermalStepdownEnabled: Boolean = true,
    thermalStepdownTargetC: Int = 40,
    thermalStepdownActive: Boolean = false,
    onToggleThermalStepdown: () -> Unit = {},
    onSelectStepdownTarget: (Int) -> Unit = {},
    onOpenSyncSettings: () -> Unit = {},
    onStartCooldown: (Int) -> Unit = {},
    onCancelCooldown: () -> Unit = {},
    onExemptGameBattery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val overAlert = telemetry.temperatureCelsius >= 42f || telemetry.temperatureCelsius >= thermalCapCelsius.toFloat()
    val warm = telemetry.temperatureCelsius >= 38f
    val tempTint = when {
        overAlert -> StatusRed
        warm -> StatusAmber
        else -> StatusEmerald
    }
    val battIcon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_battery_thermal"),
        highlighted = overAlert,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = battIcon,
                title = "Battery & Thermal",
                subtitle = "Health: ${telemetry.batteryHealthLabel}${if (telemetry.isCharging) " • Charging" else ""}",
                badgeText = String.format(Locale.US, "%d%% • %.1f°C", telemetry.batteryPercent, telemetry.temperatureCelsius),
                badgeColor = tempTint,
            )
            if (overAlert) {
                Text(
                    text = String.format(Locale.US, "Alert: %.1f°C (≥ %d°C threshold). Pause charging or cool briefly before ranked play.", telemetry.temperatureCelsius, minOf(42, thermalCapCelsius)),
                    style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Medium),
                )
            } else {
                Text(
                    text = "Safe thermal range (${telemetry.thermalLabel}). Alert triggers at ≥ ${thermalCapCelsius}°C.",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                )
            }
            if (telemetry.isChargingHeatRisk) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StatusAmber.copy(alpha = 0.14f))
                        .border(1.dp, StatusAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Charging while gaming adds heat — unplug if temp climbs.",
                        style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                    )
                }
            }
            // Sustained-FPS Thermal Ceiling Auto-Stepdown (40–42°C)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.canvas.copy(alpha = 0.58f))
                    .border(
                        1.dp,
                        if (thermalStepdownActive) StatusAmber.copy(alpha = 0.6f) else tokens.glassBorder.copy(alpha = 0.8f),
                        RoundedCornerShape(12.dp),
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleThermalStepdown),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (thermalStepdownActive) "Auto-Stepdown Active (Rollback ready)" else "Sustained-FPS Auto-Stepdown",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (thermalStepdownActive) StatusAmber else tokens.textPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "Steps CPU mode down at ${thermalStepdownTargetC}°C to prevent throttling spikes",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
                        )
                    }
                    Switch(
                        checked = thermalStepdownEnabled,
                        onCheckedChange = { onToggleThermalStepdown() },
                        colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                        modifier = Modifier.testTag("thermal_stepdown_switch"),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(40, 41, 42).forEach { target ->
                        NeonFilterChip(
                            label = "${target}°C",
                            selected = thermalStepdownTargetC == target,
                            onClick = { onSelectStepdownTarget(target) },
                            modifier = Modifier.weight(1f),
                            testTag = "stepdown_target_$target",
                        )
                    }
                }
            }
            // Background Sync & Wake-Lock Contention Pre-Launch Check
            val contentionRisk = telemetry.autoSyncEnabled || telemetry.activeAccessibilityCount > 0 || telemetry.wakeLockHint != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (contentionRisk) StatusAmber else StatusEmerald).copy(alpha = 0.12f))
                    .border(1.dp, (if (contentionRisk) StatusAmber else StatusEmerald).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenSyncSettings)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = buildString {
                        append("Sync/Wake Check: ")
                        append(if (telemetry.autoSyncEnabled) "Sync ON" else "Sync Off")
                        append(" • ${telemetry.activeAccessibilityCount} a11y")
                        if (!telemetry.batteryOptIgnored) append(" • Doze ON")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (contentionRisk) StatusAmber else StatusEmerald,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Sync ↗",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                )
            }
            telemetry.wakeLockHint?.let { hint ->
                Text(text = hint, style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 11.sp))
            }
            CooldownRestTimerRow(
                remainingSeconds = cooldownRemainingSeconds,
                onStartMinutes = onStartCooldown,
                onCancel = onCancelCooldown,
            )
            JellyGlassButton(
                onClick = onExemptGameBattery,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "battery_exempt_game_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Doze Settings: ${selectedGameTitle.take(18)}",
                        style = MaterialTheme.typography.labelMedium.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 5. Refresh Rate (Hz) Module — Reads real supported display refresh rates (60/90/120Hz),
 *    sets preferred window mode, and jumps straight to Display Refresh Rate settings.
 */
@Composable
fun RefreshRateModuleCard(
    displayProfile: DisplayGraphicsProfile,
    preferredHz: Int?,
    activePreset: GameBoostPreset? = null,
    temperatureCelsius: Float = 32f,
    sampledAvgFps: Float? = null,
    onSelectHz: (Int?) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val modes = displayProfile.supportedRefreshRates.ifEmpty { listOf(displayProfile.refreshRateHz) }.sorted()
    val currentHz = preferredHz ?: displayProfile.refreshRateHz
    val recommendedHz = when {
        temperatureCelsius >= 41f && modes.contains(60) -> 60
        sampledAvgFps != null && sampledAvgFps < 68f && modes.contains(60) -> 60
        sampledAvgFps != null && sampledAvgFps in 68f..98f && modes.contains(90) -> 90
        activePreset == GameBoostPreset.BATTERY && modes.contains(60) -> 60
        currentHz >= 120 && temperatureCelsius >= 38f && modes.contains(90) -> 90
        else -> currentHz
    }
    val advisorMessage = when {
        sampledAvgFps != null && recommendedHz < currentHz ->
            String.format(Locale.US, "Advisor: ~%.0f FPS on %dHz swings frame pacing — align to %dHz.", sampledAvgFps, currentHz, recommendedHz)
        recommendedHz < currentHz && temperatureCelsius >= 38f ->
            String.format(Locale.US, "Advisor: %.1f°C on %dHz — align to %dHz for steadier FPS.", temperatureCelsius, currentHz, recommendedHz)
        recommendedHz < currentHz ->
            "Advisor: Align to ${recommendedHz}Hz to match ${activePreset?.label ?: "profile"} target."
        else -> "Advisor: ${currentHz}Hz aligned for steady pacing (${sampledAvgFps?.let { String.format(Locale.US, "~%.0f FPS", it) } ?: "no swing alert"})."
    }

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_refresh_rate"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = Icons.Rounded.DisplaySettings,
                title = "Refresh Rate (Hz)",
                subtitle = "Supported: ${modes.joinToString(" / ") { "${it}Hz" }}",
                badgeText = "${displayProfile.refreshRateHz} Hz",
                badgeColor = tokens.accent,
            )
            DisplayMismatchBadge(
                profile = displayProfile,
                preferredHz = preferredHz,
                activePreset = activePreset,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background((if (recommendedHz < currentHz) StatusAmber else StatusEmerald).copy(alpha = 0.12f))
                    .border(1.dp, (if (recommendedHz < currentHz) StatusAmber else StatusEmerald).copy(alpha = 0.48f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = advisorMessage,
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontSize = 10.sp),
                    modifier = Modifier.weight(1f),
                )
                if (recommendedHz != currentHz) {
                    JellyGlassButton(
                        onClick = { onSelectHz(recommendedHz) },
                        primary = false,
                        height = 48.dp,
                        cornerRadius = 10.dp,
                        testTag = "hz_align_recommended_btn",
                    ) {
                        Text(
                            text = "Align ${recommendedHz}Hz",
                            style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeonFilterChip(
                    label = "Auto",
                    selected = preferredHz == null,
                    onClick = { onSelectHz(null) },
                    testTag = "hz_mode_auto",
                )
                modes.forEach { hz ->
                    NeonFilterChip(
                        label = "${hz}Hz",
                        selected = preferredHz == hz,
                        onClick = { onSelectHz(hz) },
                        testTag = "hz_mode_$hz",
                    )
                }
            }
            JellyGlassButton(
                onClick = onOpenDisplaySettings,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "open_display_hz_btn",
            ) {
                Text(
                    text = "Open Display Refresh Rate Settings",
                    style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                )
            }
            Text(
                text = "Applies preferred mode to xCHAMi window; system-wide lock uses OEM Display settings.",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
            )
        }
    }
}

/**
 * 6. Touch & Sensitivity Module — Per-game sensitivity preset sliders (General, Red Dot, Scope),
 *    note field, Pointer Speed system shortcut, and quick overlay/touch-lag conflict check.
 */
@Composable
fun TouchSensitivityModuleCard(
    games: List<GameItem>,
    selectedGame: GameItem?,
    preset: GameSensitivityPreset,
    telemetry: TelemetrySnapshot,
    onSelectGame: (String) -> Unit,
    onUpdatePreset: (String, GameSensitivityPreset) -> Unit,
    onOpenPointerSpeed: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlays: () -> Unit,
    onOpenGestureNav: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val conflictTint = if (telemetry.hasOverlayConflictRisk) StatusAmber else StatusEmerald

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("module_touch_sensitivity"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleHeaderRow(
                icon = Icons.Rounded.TouchApp,
                title = "Touch & Sensitivity",
                subtitle = selectedGame?.title ?: "Select a game profile",
                badgeText = if (telemetry.hasOverlayConflictRisk) "Conflict!" else "Clear",
                badgeColor = conflictTint,
            )

            if (games.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    games.forEach { g ->
                        NeonFilterChip(
                            label = g.title.substringBefore(":").take(14),
                            selected = selectedGame?.packageName == g.packageName,
                            onClick = { onSelectGame(g.packageName) },
                            testTag = "sens_game_${g.packageName}",
                        )
                    }
                }
            }

            if (selectedGame != null) {
                SensitivitySliderRow("General", preset.general) { v ->
                    onUpdatePreset(selectedGame.packageName, preset.copy(general = v))
                }
                SensitivitySliderRow("Red Dot", preset.redDot) { v ->
                    onUpdatePreset(selectedGame.packageName, preset.copy(redDot = v))
                }
                SensitivitySliderRow("Scope", preset.scope) { v ->
                    onUpdatePreset(selectedGame.packageName, preset.copy(scope = v))
                }
                OutlinedTextField(
                    value = preset.note,
                    onValueChange = { txt ->
                        onUpdatePreset(selectedGame.packageName, preset.copy(note = txt.take(60)))
                    },
                    label = { Text("Sensitivity note") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("sens_note_input"),
                )
            }

            Text(
                text = "Overlay / Touch-Lag Check: ${telemetry.activeAccessibilityCount} accessibility service(s) active.",
                style = MaterialTheme.typography.labelSmall.copy(color = if (telemetry.hasOverlayConflictRisk) StatusAmber else tokens.textSecondary),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyGlassButton(
                    onClick = onOpenPointerSpeed,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    testTag = "touch_pointer_speed_btn",
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Text("Pointer", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    }
                }
                JellyGlassButton(
                    onClick = onOpenAccessibility,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    testTag = "boost_open_a11y_btn",
                ) {
                    Text("A11y", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                }
                JellyGlassButton(
                    onClick = onOpenOverlays,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    testTag = "boost_open_overlay_btn",
                ) {
                    Text("Overlays", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                }
            }
            JellyGlassButton(
                onClick = onOpenGestureNav,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "boost_open_gesture_nav_btn",
            ) {
                Text("Edge-Touch & Gesture Navigation Settings", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun SensitivitySliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    val tokens = LocalNeonTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary))
            Text("$value", style = MaterialTheme.typography.labelMedium.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 200)) },
            valueRange = 0f..200f,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ModuleHeaderRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
) {
    val tokens = LocalNeonTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.accentSoft)
                    .border(1.dp, tokens.accentBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.52f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(color = badgeColor, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                maxLines = 1,
            )
        }
    }
}
