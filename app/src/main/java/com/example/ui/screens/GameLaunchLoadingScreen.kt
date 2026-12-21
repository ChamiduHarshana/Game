package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.LaunchOverlayState
import com.example.adb.LaunchPhaseState
import com.example.adb.LaunchPhaseStatus
import com.example.model.TelemetrySnapshot
import com.example.ui.components.BlueNeonGlassCard
import com.example.ui.components.GameArtworkImage
import com.example.ui.components.JellyGlassButton
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed
import java.util.Locale

/**
 * Dedicated Blue Neon × Jelly Glass Game Launch / Loading Screen.
 * - Low-end safe: skips stacked live blurs and infinite shimmer in Lite Glass Mode.
 * - Live 5-phase focus pipeline checklist, telemetry pills, and Abort / Launch Now controls.
 * - Strictly safe on unrooted Android: no fake overclock claims or blind uninstalls.
 */
@Composable
fun GameLaunchLoadingScreen(
    overlay: LaunchOverlayState,
    telemetry: TelemetrySnapshot,
    isLiteGlassMode: Boolean,
    hapticsEnabled: Boolean,
    onLaunchNow: () -> Unit,
    onCancelAndRestore: () -> Unit,
    onDismissFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val game = overlay.game
    val useBlur = !isLiteGlassMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val animatedProgress by animateFloatAsState(
        targetValue = overlay.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (isLiteGlassMode) 120 else 280),
        label = "launchProgress",
    )

    BackHandler {
        if (overlay.isComplete) onDismissFinished()
        else if (overlay.canAbort) onCancelAndRestore()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .testTag("game_launch_loading_screen"),
    ) {
        // Single cached backdrop image (blur only when NOT in Lite Glass Mode)
        if (!isLiteGlassMode && game.bannerRes != null && !overlay.isComplete) {
            Image(
                painter = painterResource(id = game.bannerRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useBlur) Modifier.blur(24.dp) else Modifier)
                    .graphicsLayer { alpha = 0.24f },
            )
        }
        // Subtle radial neon gradient (pre-rendered brush, zero blur overhead)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = if (isLiteGlassMode) 0.12f else 0.24f),
                            tokens.baseNavy.copy(alpha = 0.88f),
                            tokens.canvas,
                        ),
                        center = Offset(380f, 220f),
                        radius = 1100f,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar with Studio label & Lite badge
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "xCHAMi FOCUS PIPELINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.accent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.accentSoft)
                        .border(1.dp, tokens.accentBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (isLiteGlassMode) "LITE MODE" else game.boostPreset.shortBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                        ),
                    )
                }
            }

            // Hero Artwork + Neon Progress Ring
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 6.dp)) {
                LaunchProgressRing(
                    progress = animatedProgress,
                    isLiteGlassMode = isLiteGlassMode,
                    isComplete = overlay.isComplete,
                    modifier = Modifier.size(144.dp),
                )
                GameArtworkImage(
                    game = game,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.5.dp, tokens.accentBorder, RoundedCornerShape(28.dp)),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = overlay.statusHeadline,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (overlay.isComplete) StatusEmerald else tokens.accent,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Live Telemetry Pills (RAM / CPU / Temp / GPU Driver)
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniTelemetryPill(
                    icon = Icons.Rounded.Memory,
                    label = "RAM ${telemetry.ramPercent}%",
                    tint = if (telemetry.ramPercent > 82) StatusAmber else tokens.accent,
                    modifier = Modifier.weight(1f),
                )
                MiniTelemetryPill(
                    icon = Icons.Rounded.Speed,
                    label = telemetry.cpuUsagePercent?.let { "CPU $it%" }
                        ?: telemetry.cpuFreqMhz?.let { "${it}MHz" }
                        ?: "CPU Auto",
                    tint = tokens.accentSecondary,
                    modifier = Modifier.weight(1f),
                )
                MiniTelemetryPill(
                    icon = Icons.Rounded.Thermostat,
                    label = String.format(Locale.US, "%.1f°C", telemetry.temperatureCelsius),
                    tint = when {
                        telemetry.temperatureCelsius >= 42f -> StatusRed
                        telemetry.temperatureCelsius >= 38f -> StatusAmber
                        else -> StatusEmerald
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // GPU Driver Compatibility Badge
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.glassFill.copy(alpha = 0.72f))
                    .border(1.dp, tokens.glassBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                Text(
                    text = "GPU Driver: ${overlay.driverBadge} • ${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 5-Step Focus Pipeline Checklist Card
            BlueNeonGlassCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                highlighted = !isLiteGlassMode,
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    overlay.phases.forEach { phase ->
                        LaunchPhaseRow(phase = phase)
                    }
                }
            }

            if (overlay.freedCacheMb > 0f || overlay.ramFreedMb > 0 || overlay.stoppedCount > 0) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Trimmed %.1f MB cache • RAM Δ %d MB • %d app(s) processed",
                        overlay.freedCacheMb,
                        overlay.ramFreedMb,
                        overlay.stoppedCount,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(color = StatusEmerald, fontWeight = FontWeight.SemiBold),
                )
            }

            Spacer(Modifier.weight(1f, fill = true))

            // Tactile Jelly Glass Controls: Cancel & Restore / Launch Now (or Done)
            if (overlay.isComplete) {
                JellyGlassButton(
                    onClick = onDismissFinished,
                    primary = true,
                    hapticsEnabled = hapticsEnabled,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                    height = 52.dp,
                    testTag = "launch_overlay_done_btn",
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = tokens.onAccent)
                        Text("Return to Launcher", style = MaterialTheme.typography.labelLarge.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    JellyGlassButton(
                        onClick = onCancelAndRestore,
                        primary = false,
                        enabled = overlay.canAbort,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f),
                        height = 52.dp,
                        testTag = "launch_cancel_restore_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusRed, modifier = Modifier.size(18.dp))
                            Text(
                                "Cancel & Restore",
                                style = MaterialTheme.typography.labelMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                        }
                    }
                    JellyGlassButton(
                        onClick = onLaunchNow,
                        primary = true,
                        enabled = overlay.canAbort,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f),
                        height = 52.dp,
                        testTag = "launch_now_skip_btn",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                            Text(
                                "Launch Now",
                                style = MaterialTheme.typography.labelMedium.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Text(
                text = "Zero fake overclocking • stops all polling & animations immediately on game launch.",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
            )
        }
    }
}

@Composable
private fun LaunchProgressRing(
    progress: Float,
    isLiteGlassMode: Boolean,
    isComplete: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val pulseAlpha = if (isLiteGlassMode || isComplete) {
        0.55f
    } else {
        val inf = rememberInfiniteTransition(label = "ringPulse")
        val a by inf.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "ringAlpha",
        )
        a
    }

    Canvas(modifier = modifier) {
        val stroke = 6.dp.toPx()
        drawCircle(
            color = tokens.accentGlow.copy(alpha = pulseAlpha * 0.45f),
            radius = size.minDimension * 0.50f,
        )
        drawCircle(
            color = tokens.surfaceElevated.copy(alpha = 0.7f),
            radius = size.minDimension * 0.44f,
            style = Stroke(width = stroke),
        )
        drawArc(
            brush = Brush.sweepGradient(
                listOf(
                    if (isComplete) StatusEmerald else tokens.accent,
                    tokens.accentSecondary,
                    if (isComplete) StatusEmerald else tokens.accent,
                ),
            ),
            startAngle = -90f,
            sweepAngle = (progress * 360f).coerceIn(10f, 360f),
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun LaunchPhaseRow(phase: LaunchPhaseState) {
    val tokens = LocalNeonTokens.current
    val (tint, labelColor) = when (phase.status) {
        LaunchPhaseStatus.DONE -> StatusEmerald to tokens.textPrimary
        LaunchPhaseStatus.RUNNING -> tokens.accent to tokens.textPrimary
        LaunchPhaseStatus.FALLBACK -> StatusAmber to tokens.textPrimary
        LaunchPhaseStatus.SKIPPED -> tokens.textSecondary to tokens.textSecondary
        LaunchPhaseStatus.FAILED -> StatusRed to StatusRed
        LaunchPhaseStatus.PENDING -> tokens.textSecondary.copy(alpha = 0.55f) to tokens.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (phase.status == LaunchPhaseStatus.RUNNING) tokens.accentSoft.copy(alpha = 0.65f)
                else tokens.canvas.copy(alpha = 0.48f),
            )
            .border(
                1.dp,
                if (phase.status == LaunchPhaseStatus.RUNNING) tokens.accentBorder else tokens.glassBorder.copy(alpha = 0.6f),
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when (phase.status) {
                LaunchPhaseStatus.RUNNING -> CircularProgressIndicator(
                    color = tokens.accent,
                    strokeWidth = 2.2.dp,
                    modifier = Modifier.size(18.dp),
                )
                LaunchPhaseStatus.DONE -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = StatusEmerald, modifier = Modifier.size(20.dp))
                LaunchPhaseStatus.FALLBACK -> Icon(Icons.Rounded.Info, contentDescription = "Fallback", tint = StatusAmber, modifier = Modifier.size(20.dp))
                LaunchPhaseStatus.FAILED -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Failed", tint = StatusRed, modifier = Modifier.size(20.dp))
                LaunchPhaseStatus.SKIPPED -> Icon(Icons.Rounded.SkipNext, contentDescription = "Skipped", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                LaunchPhaseStatus.PENDING -> Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = "Pending", tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "${phase.id.stepNumber}. ${phase.id.title}",
                style = MaterialTheme.typography.labelLarge.copy(color = labelColor, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = phase.detail,
                style = MaterialTheme.typography.labelSmall.copy(color = tint, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniTelemetryPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.glassFill.copy(alpha = 0.8f))
            .border(1.dp, tint.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
