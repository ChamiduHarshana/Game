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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.DisplayGraphicsProfile
import com.example.model.GameBoostPreset
import com.example.model.GameItem
import com.example.model.TelemetrySnapshot
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed
import java.util.Locale

@Composable
fun DeviceAndDriverTelemetryCard(
    telemetry: TelemetrySnapshot,
    onRecheckDrivers: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val identity = telemetry.identity
    val drivers = telemetry.drivers

    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth(),
        highlighted = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${identity.manufacturer} ${identity.model}".trim(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Android ${identity.androidVersion} • ${identity.socName} (${identity.cpuCores}C)",
                        style = MaterialTheme.typography.labelMedium.copy(color = tokens.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.accentSoft)
                        .border(1.dp, tokens.accentBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${telemetry.refreshRateHz} Hz",
                        style = MaterialTheme.typography.labelMedium.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeonGaugeBar(
                    icon = Icons.Rounded.Memory,
                    label = "RAM",
                    valueText = String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb),
                    fraction = telemetry.ramFraction,
                    percentLabel = "${telemetry.ramPercent}%",
                    tint = if (telemetry.ramPercent > 82) StatusAmber else tokens.accent,
                    modifier = Modifier.weight(1f),
                )
                NeonGaugeBar(
                    icon = Icons.Rounded.Storage,
                    label = "Storage",
                    valueText = String.format(Locale.US, "%.0f GB free", telemetry.storageFreeGb),
                    fraction = telemetry.storageFraction,
                    percentLabel = "${(telemetry.storageFraction * 100).toInt()}%",
                    tint = tokens.accentSecondary,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ComputeStatBox(
                    title = "CPU",
                    value = telemetry.cpuUsagePercent?.let { "$it%" }
                        ?: telemetry.cpuFreqMhz?.let { "$it MHz" }
                        ?: "Restricted",
                    subtitle = telemetry.cpuStatusNote,
                    modifier = Modifier.weight(1f),
                )
                ComputeStatBox(
                    title = "GPU",
                    value = telemetry.gpuUsagePercent?.let { "$it%" } ?: "N/A",
                    subtitle = telemetry.gpuStatusNote,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.canvas.copy(alpha = 0.6f))
                    .border(1.dp, tokens.glassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = "Graphics driver info", tint = tokens.accent, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${drivers.driverFamily} • ${drivers.glRenderer}",
                        style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${drivers.glVersion} • ${drivers.vulkanLabel} • Cached ${drivers.cachedAtLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onRecheckDrivers,
                    modifier = Modifier.testTag("home_recheck_gpu_btn"),
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Re-check GPU driver cache",
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (telemetry.isChargingHeatRisk || telemetry.wakeLockHint != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (telemetry.isChargingHeatRisk) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StatusAmber.copy(alpha = 0.16f))
                                .border(1.dp, StatusAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Charging heat risk",
                                style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            )
                        }
                    }
                    telemetry.wakeLockHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 10.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonGaugeBar(
    icon: ImageVector,
    label: String,
    valueText: String,
    fraction: Float,
    percentLabel: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontWeight = FontWeight.SemiBold))
            }
            Text(percentLabel, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(tokens.canvas.copy(alpha = 0.72f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(tint, tokens.accent))),
            )
        }
        Text(valueText, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 11.sp), maxLines = 1)
    }
}

@Composable
private fun ComputeStatBox(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    val tokens = LocalNeonTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surface.copy(alpha = 0.55f))
            .border(1.dp, tokens.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
            Text(value, style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent, fontWeight = FontWeight.Bold), maxLines = 1)
        }
        Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary.copy(alpha = 0.85f), fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CompactStatusPillsRow(
    telemetry: TelemetrySnapshot,
    onProbePing: () -> Unit,
    onOpenDns: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val battTint = when {
        telemetry.isCharging -> StatusEmerald
        telemetry.batteryPercent <= 20 -> StatusRed
        else -> tokens.accent
    }
    val tempTint = when {
        telemetry.temperatureCelsius >= 42f -> StatusRed
        telemetry.temperatureCelsius >= 38f -> StatusAmber
        else -> StatusEmerald
    }
    val pingText = when {
        telemetry.isPinging -> "…"
        telemetry.pingMs != null && telemetry.jitterMs != null -> "${telemetry.pingMs}ms ±${telemetry.jitterMs}"
        telemetry.pingMs != null -> "${telemetry.pingMs}ms"
        else -> "Offline"
    }
    val pingTint = when {
        !telemetry.isOnline -> StatusRed
        telemetry.hasLagSpike -> StatusAmber
        else -> tokens.accent
    }

    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusPill(
            icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
            label = "${telemetry.batteryPercent}%${if (telemetry.isCharging) " ⚡" else ""}",
            tint = battTint,
        )
        StatusPill(
            icon = Icons.Rounded.Thermostat,
            label = String.format(Locale.US, "%.1f°C • %s", telemetry.temperatureCelsius, telemetry.thermalLabel),
            tint = tempTint,
        )
        StatusPill(
            icon = Icons.Rounded.Wifi,
            label = "${telemetry.networkLabel} • $pingText${if (telemetry.hasLagSpike) " !" else ""}",
            tint = pingTint,
            onClick = onProbePing,
            testTag = "pill_ping_probe",
        )
        StatusPill(
            icon = Icons.Rounded.Dns,
            label = if (telemetry.isCloudflareDns) "1.1.1.1 • ${telemetry.pingMs?.let { "${it}ms" } ?: "DNS"}" else "DNS: ${telemetry.dnsLabel}",
            tint = if (telemetry.isCloudflareDns) StatusEmerald else tokens.textSecondary,
            onClick = { onProbePing(); onOpenDns() },
            testTag = "pill_dns_badge",
        )
        val pressureTint = when (telemetry.cachedAppPressureLabel) {
            "High" -> StatusRed
            "Moderate" -> StatusAmber
            else -> StatusEmerald
        }
        StatusPill(
            icon = Icons.Rounded.Memory,
            label = "Pressure: ${telemetry.cachedAppPressureLabel}",
            tint = pressureTint,
            testTag = "pill_cached_pressure",
        )
    }
}

@Composable
fun AdbHealthRing(
    mode: com.example.adb.AdbConnectionMode,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 42.dp,
) {
    val tokens = LocalNeonTokens.current
    val (sweep, color, label) = when (mode) {
        com.example.adb.AdbConnectionMode.BOUND_REAL -> Triple(340f, StatusEmerald, "OK")
        com.example.adb.AdbConnectionMode.PREVIEW_SANDBOX -> Triple(230f, tokens.accent, "SIM")
        com.example.adb.AdbConnectionMode.CONNECTING -> Triple(140f, StatusAmber, "…")
        com.example.adb.AdbConnectionMode.DISCONNECTED -> Triple(55f, tokens.textSecondary.copy(alpha = 0.6f), "OFF")
    }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 4.dp.toPx()
            drawArc(
                color = tokens.canvas.copy(alpha = 0.65f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(strokeW),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(strokeW, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold, fontSize = 9.sp),
        )
    }
}

@Composable
fun ProfileBadgePill(
    preset: com.example.model.GameBoostPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val badgeColor = when (preset) {
        com.example.model.GameBoostPreset.MAX_FOCUS -> StatusAmber
        com.example.model.GameBoostPreset.BALANCED -> tokens.accent
        com.example.model.GameBoostPreset.BATTERY -> StatusEmerald
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(badgeColor.copy(alpha = 0.16f))
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = preset.shortBadge,
            style = MaterialTheme.typography.labelSmall.copy(color = badgeColor, fontWeight = FontWeight.Bold, fontSize = 9.sp),
        )
    }
}

@Composable
fun ThermalCeilingChip(
    ceilingC: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = when {
        ceilingC <= 38 -> StatusEmerald
        ceilingC <= 42 -> LocalNeonTokens.current.accent
        else -> StatusAmber
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "${ceilingC}°C",
            style = MaterialTheme.typography.labelSmall.copy(color = tint, fontWeight = FontWeight.Bold, fontSize = 9.sp),
        )
    }
}

@Composable
fun LastFiveRamDeltaMiniBar(
    deltas: List<Int>,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    if (deltas.isEmpty()) return
    val maxVal = deltas.maxOrNull()?.coerceAtLeast(10) ?: 10
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.canvas.copy(alpha = 0.58f))
            .border(1.dp, tokens.glassBorder.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Last 5 RAM Δ (MB freed)", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 10.sp))
            Text("Peak ${deltas.maxOrNull() ?: 0} MB", style = MaterialTheme.typography.labelSmall.copy(color = StatusEmerald, fontWeight = FontWeight.Bold, fontSize = 10.sp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(28.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            deltas.takeLast(5).forEach { value ->
                val frac = (value.toFloat() / maxVal.toFloat()).coerceIn(0.14f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((20f * frac).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(tokens.accent, StatusEmerald.copy(alpha = 0.75f)))),
                    )
                    Text("$value", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 8.sp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun DisplayMismatchBadge(
    profile: DisplayGraphicsProfile,
    preferredHz: Int?,
    activePreset: GameBoostPreset?,
    modifier: Modifier = Modifier,
) {
    val maxHz = profile.supportedRefreshRates.maxOrNull() ?: profile.refreshRateHz
    val mismatchText = when {
        preferredHz != null && profile.refreshRateHz < preferredHz ->
            "Display ${profile.refreshRateHz}Hz < preferred ${preferredHz}Hz"
        activePreset == GameBoostPreset.MAX_FOCUS && maxHz > profile.refreshRateHz ->
            "Max Focus active while panel is ${profile.refreshRateHz}Hz (supports ${maxHz}Hz)"
        else -> null
    } ?: return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StatusAmber.copy(alpha = 0.14f))
            .border(1.dp, StatusAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.WarningAmber, contentDescription = "Display mode mismatch", tint = StatusAmber, modifier = Modifier.size(16.dp))
        Text(mismatchText, style = MaterialTheme.typography.labelSmall.copy(color = LocalNeonTokens.current.textPrimary, fontSize = 11.sp))
    }
}

@Composable
fun PostRebootRepairGuideCard(
    onOpenDevOptions: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("post_reboot_repair_card"),
        highlighted = true,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Post-Reboot ADB Re-Pair Guide", style = MaterialTheme.typography.titleSmall.copy(color = StatusAmber, fontWeight = FontWeight.Bold))
                Text("Dismiss", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary), modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onDismiss).padding(horizontal = 6.dp))
            }
            Text(
                text = "Android resets Wireless Debugging after reboot. Open Developer Options → Wireless Debugging to grab a fresh pairing port & 6-digit code.",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
            )
            JellyGlassButton(
                onClick = onOpenDevOptions,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "post_reboot_open_dev_btn",
            ) {
                Text("Open Wireless Debugging", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
fun CooldownRestTimerRow(
    remainingSeconds: Int,
    onStartMinutes: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
            Text(
                text = if (remainingSeconds > 0) {
                    val m = remainingSeconds / 60
                    val s = remainingSeconds % 60
                    String.format(Locale.US, "Cooldown rest: %d:%02d left", m, s)
                } else {
                    "Cooldown rest timer presets"
                },
                style = MaterialTheme.typography.labelSmall.copy(color = if (remainingSeconds > 0) StatusAmber else tokens.textSecondary, fontWeight = FontWeight.SemiBold),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 5, 10).forEach { mins ->
                NeonFilterChip(
                    label = "${mins}m",
                    selected = false,
                    onClick = { onStartMinutes(mins) },
                    modifier = Modifier.weight(1f),
                    testTag = "cooldown_${mins}m",
                )
            }
            if (remainingSeconds > 0) {
                NeonFilterChip(
                    label = "Stop",
                    selected = true,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    testTag = "cooldown_stop_btn",
                )
            }
        }
    }
}

@Composable
fun LastPlayedResumeCard(
    game: GameItem,
    adbMode: com.example.adb.AdbConnectionMode,
    hapticsEnabled: Boolean,
    onBoostAndLaunch: () -> Unit,
    onCyclePreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth(),
        highlighted = true,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GameArtworkImage(
                game = game,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, tokens.accentBorder, RoundedCornerShape(14.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUICK RESUME",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.8.sp),
                    )
                    ProfileBadgePill(preset = game.boostPreset, onClick = onCyclePreset)
                }
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AdbHealthRing(mode = adbMode, size = 38.dp)
            JellyGlassButton(
                onClick = onBoostAndLaunch,
                primary = true,
                hapticsEnabled = hapticsEnabled,
                height = 48.dp,
                cornerRadius = 15.dp,
                testTag = "home_quick_resume_btn",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(16.dp))
                    Text("Play", style = MaterialTheme.typography.labelMedium.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun ThermalWarningBanner(
    temperatureCelsius: Float,
    thermalStatusLabel: String,
    thermalCapCelsius: Int = 42,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val overCap = temperatureCelsius >= thermalCapCelsius.toFloat()
    val tint = if (overCap) StatusRed else StatusAmber
    val advice = if (overCap) {
        String.format(
            Locale.US,
            "Cooldown Queue (≥%d°C): %.1f°C (%s) — pause briefly or remove case to prevent throttling.",
            thermalCapCelsius,
            temperatureCelsius,
            thermalStatusLabel,
        )
    } else {
        String.format(
            Locale.US,
            "Thermal cooldown alert: %.1f°C (%s, cap %d°C) — consider Lite Mode.",
            temperatureCelsius,
            thermalStatusLabel,
            thermalCapCelsius,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Thermostat, contentDescription = "Thermal warning", tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = advice,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
        )
    }
}

@Composable
fun LowStorageWarningBanner(
    freeGb: Float,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val critical = freeGb < 2.0f
    val tint = if (critical) StatusRed else StatusAmber
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.15f))
            .border(1.dp, tint.copy(alpha = 0.58f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenStorage)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("low_storage_warning_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Storage, contentDescription = "Low storage warning", tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = String.format(
                Locale.US,
                "%s free (%.1f GB) — low storage can slow paging/zRAM. Tap to open Storage.",
                if (critical) "Critical storage" else "Low storage",
                freeGb,
            ),
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun PostSessionSummaryCard(
    summary: com.example.adb.PostSessionSummary,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onDismiss).testTag("post_session_summary_card"),
        highlighted = summary.thermalCapTriggered || summary.lagSpikeCount > 0,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Post-Session Summary",
                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                )
                Text("${summary.timestampLabel} • Tap to dismiss", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComputeStatBox(
                    "Duration",
                    summary.durationLabel,
                    "Auto-paused",
                    Modifier.weight(1f),
                )
                ComputeStatBox(
                    "RAM Δ",
                    if (summary.ramDeltaMb >= 0) "+${summary.ramDeltaMb} MB" else "${summary.ramDeltaMb} MB",
                    "Session delta",
                    Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComputeStatBox(
                    "Peak Temp",
                    String.format(Locale.US, "%.1f°C", summary.peakTempC),
                    if (summary.thermalCapTriggered) "Cap hit!" else "Within cap",
                    Modifier.weight(1f),
                )
                ComputeStatBox(
                    "Max Ping",
                    summary.maxPingMs?.let { "${it}ms" } ?: "N/A",
                    "${summary.lagSpikeCount} spike(s)",
                    Modifier.weight(1f),
                )
            }
            Text(
                text = "${summary.packageName.substringAfterLast('.')} • ${summary.rollbackStatus}",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary.stutterMarkers.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.canvas.copy(alpha = 0.62f))
                        .border(1.dp, StatusAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Stutter Markers (${summary.stutterMarkers.size})",
                        style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    )
                    summary.stutterMarkers.takeLast(4).forEach { marker ->
                        Text(
                            text = "• ${marker.timestampLabel} — ${marker.cause}: ${marker.detail}",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            summary.gfxFrameStats?.let { stats ->
                FrameTimeSparklineSection(stats = stats)
            }
            summary.rollbackProof?.let { proof ->
                RollbackProofBadge(proof = proof)
            }
        }
    }
}

@Composable
fun BoostReportCard(
    report: com.example.adb.BoostReport,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val tempDelta = report.tempAfterC - report.tempBeforeC
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth(),
        highlighted = true,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (report.isDryRun) "Boost Report (Dry-Run)" else "Before vs. After Boost Report",
                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                )
                Text(report.timestampLabel, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComputeStatBox("RAM Δ", "${report.ramFreedMb} MB", "${report.ramBeforeMb}→${report.ramAfterMb} MB", Modifier.weight(1f))
                ComputeStatBox("Stopped", "${report.stoppedAppsCount}", String.format(Locale.US, "Heap %.1f MB", report.heapTrimmedMb), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComputeStatBox("Ping", report.pingAvgMs?.let { "${it}ms" } ?: "N/A", report.jitterMs?.let { "Jitter ±${it}ms" } ?: "Offline", Modifier.weight(1f))
                ComputeStatBox("Temp Δ", String.format(Locale.US, "%+.1f°C", tempDelta), "${report.resolutionLabel} • ${report.animationSummary.substringBefore(" •")}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val tokens = LocalNeonTokens.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(tokens.glassFill.copy(alpha = 0.85f))
            .border(1.dp, tint.copy(alpha = 0.36f), shape)
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize().clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

@Composable
fun QuickGameCard(
    game: GameItem,
    hapticsEnabled: Boolean,
    onLaunch: () -> Unit,
    onBoost: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCyclePreset: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onLaunch),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
            ) {
                GameArtworkImage(game = game, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC050811)))))
                ProfileBadgePill(
                    preset = game.boostPreset,
                    onClick = onCyclePreset,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                )
                IconButton(onClick = onToggleFavorite, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (game.isFavorite) tokens.accent else Color.White,
                    )
                }
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(game.title, style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (game.isInstalled) "${game.genre} • Installed" else "${game.genre} • Showcase", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFB8D9F5)), maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JellyGlassButton(
                    onClick = onLaunch,
                    primary = true,
                    hapticsEnabled = hapticsEnabled,
                    height = 48.dp,
                    cornerRadius = 15.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "launch_${game.packageName}",
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                        Text("Boost & Launch", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                    }
                }
                JellyGlassButton(
                    onClick = onBoost,
                    primary = false,
                    hapticsEnabled = hapticsEnabled,
                    height = 48.dp,
                    cornerRadius = 15.dp,
                    testTag = "boost_${game.packageName}",
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = "Open Boost tab", tint = tokens.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
