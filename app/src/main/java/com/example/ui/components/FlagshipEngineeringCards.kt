package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adb.AdbEngineState
import com.example.adb.GameDownscalePreset
import com.example.adb.GfxFrameStats
import com.example.adb.GraphicsDriverPipeline
import com.example.adb.RollbackProof
import com.example.model.TelemetrySnapshot
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed
import java.util.Locale

@Composable
fun TelemetryWorkerBadge(
    status: String,
    modifier: Modifier = Modifier,
) {
    val active = status.startsWith("Active")
    val tint = if (active) StatusEmerald else StatusAmber
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("telemetry_worker_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Rounded.Memory, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Text(
            text = if (active) "IO Worker" else status.substringBefore(" "),
            style = MaterialTheme.typography.labelSmall.copy(color = tint, fontWeight = FontWeight.Bold, fontSize = 9.sp),
            maxLines = 1,
        )
    }
}

@Composable
fun RollbackProofBadge(
    proof: RollbackProof,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val tint = if (proof.verified) StatusEmerald else StatusAmber
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("rollback_proof_badge"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = "Rollback proof verified", tint = tint, modifier = Modifier.size(15.dp))
                Text(
                    text = if (proof.verified) "Verified Rollback Proof" else "Rollback Fallback Applied",
                    style = MaterialTheme.typography.labelSmall.copy(color = tint, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                )
            }
            Text(proof.timestampLabel, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 9.sp))
        }
        Text(proof.summary, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            proof.checks.forEach { chk ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(tokens.canvas.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(10.dp))
                    Text(chk, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 9.sp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun FrameTimeSparklineSection(
    stats: GfxFrameStats,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val accent = tokens.accent
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.canvas.copy(alpha = 0.68f))
            .border(1.dp, tokens.glassBorder.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("gfxinfo_sparkline_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text(
                    text = "gfxinfo Frame-Pacing",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                )
            }
            Text(
                text = if (stats.isLiveAdb) "LIVE • ${stats.sampledAtLabel}" else "UID 2000 Req.",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (stats.isLiveAdb) StatusEmerald else StatusAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                ),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStatPill("Real FPS", stats.avgFps?.let { String.format(Locale.US, "%.0f", it) } ?: "—", accent, Modifier.weight(1f))
            MiniStatPill("1% Low", stats.low1PercentFps?.let { String.format(Locale.US, "%.0f", it) } ?: "—", StatusEmerald, Modifier.weight(1f))
            MiniStatPill(
                "Jank %",
                stats.jankyPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                if ((stats.jankyPercent ?: 0f) > 10f) StatusRed else StatusAmber,
                Modifier.weight(1f),
            )
        }
        if (stats.frameTimesMs.size >= 2) {
            val samples = stats.frameTimesMs
            val maxMs = (samples.maxOrNull() ?: 33f).coerceAtLeast(24f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.baseNavy.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // 16.6ms (60fps) dashed target line
                    val targetY = h - (16.6f / maxMs).coerceIn(0f, 1f) * h
                    drawLine(
                        color = StatusEmerald.copy(alpha = 0.45f),
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    )
                    val path = Path()
                    val stepX = w / (samples.size - 1).coerceAtLeast(1)
                    samples.forEachIndexed { idx, ms ->
                        val x = idx * stepX
                        val y = h - (ms / maxMs).coerceIn(0f, 1f) * h
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(accent, StatusEmerald)),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        } else {
            Text(
                text = stats.statusNote,
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val tokens = LocalNeonTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.surface.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.labelMedium.copy(color = tint, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 9.sp), maxLines = 1)
    }
}

@Composable
fun FlagshipEngineeringCard(
    adb: AdbEngineState,
    telemetry: TelemetrySnapshot,
    activeGameTitle: String,
    workerStatus: String,
    onApplyDownscale: (GameDownscalePreset) -> Unit,
    onApplyDriver: (GraphicsDriverPipeline) -> Unit,
    onInspectDrivers: () -> Unit,
    onSampleGfxInfo: () -> Unit,
    onToggleNetPolicyIsolate: () -> Unit,
    onProbePing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassCard(
        modifier = modifier.fillMaxWidth().testTag("flagship_engineering_card"),
        highlighted = true,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = tokens.accent)
                    Column {
                        Text(
                            text = "Flagship Engine (Android 12+)",
                            style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Target: $activeGameTitle",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TelemetryWorkerBadge(status = workerStatus)
            }

            // Module 1: cmd game downscale
            Text(
                text = "1. cmd game Downscale Engine",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GameDownscalePreset.entries.forEach { preset ->
                    NeonFilterChip(
                        label = preset.label,
                        selected = adb.currentDownscale == preset,
                        onClick = { onApplyDownscale(preset) },
                        testTag = "cmd_downscale_${preset.id}",
                    )
                }
            }

            // Module 2: Updatable Game Driver / ANGLE Pipeline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "2. Graphics Driver / ANGLE Pipeline",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Inspect",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable(onClick = onInspectDrivers).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GraphicsDriverPipeline.entries.forEach { pipe ->
                    NeonFilterChip(
                        label = pipe.label,
                        selected = adb.currentDriverPipeline == pipe,
                        onClick = { onApplyDriver(pipe) },
                        modifier = Modifier.weight(1f),
                        testTag = "driver_pipe_${pipe.id}",
                    )
                }
            }
            Text(
                text = "Active key state: ${adb.activeDriverInspectNote}",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Module 3: True dumpsys gfxinfo profiler
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = "3. dumpsys gfxinfo Profiler",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    )
                }
                JellyGlassButton(
                    onClick = onSampleGfxInfo,
                    primary = false,
                    height = 48.dp,
                    cornerRadius = 12.dp,
                    testTag = "sample_gfxinfo_btn",
                ) {
                    Text("Sample", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                }
            }
            adb.lastGfxStats?.let { stats ->
                FrameTimeSparklineSection(stats = stats)
            }

            // Module 4: Network Jitter / Packet-Loss & cmd netpolicy Isolator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = if (adb.lastPacketLossPercent > 0) StatusAmber else tokens.accent, modifier = Modifier.size(16.dp))
                    Column {
                        Text(
                            text = "4. NetPolicy Isolator (cmd netpolicy)",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                        )
                        val netLine = buildString {
                            append(telemetry.pingMs?.let { "${it}ms" } ?: "Probe ping")
                            telemetry.jitterMs?.let { append(" • ±${it}ms") }
                            append(" • ${adb.lastPacketLossPercent}% loss")
                            append(" • ${telemetry.dnsLabel}")
                        }
                        Text(netLine, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp))
                    }
                }
                Switch(
                    checked = adb.netPolicyIsolateEnabled,
                    onCheckedChange = { onToggleNetPolicyIsolate() },
                    colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                    modifier = Modifier.testTag("netpolicy_isolate_switch"),
                )
            }
            JellyGlassButton(
                onClick = onProbePing,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                testTag = "flagship_ping_loss_btn",
            ) {
                Text("Run Ping, Jitter & Packet-Loss Scan", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
            }

            adb.lastRollbackProof?.let { proof ->
                RollbackProofBadge(proof = proof)
            }
        }
    }
}
