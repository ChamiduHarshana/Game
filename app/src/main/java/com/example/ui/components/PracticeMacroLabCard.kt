package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.macro.MacroDelayPreset
import com.example.macro.MacroStep
import com.example.macro.MacroStepType
import com.example.macro.MacroVolumeTrigger
import com.example.macro.PracticeMacroController
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed

@Composable
fun PracticeMacroLabCard(
    controller: PracticeMacroController,
    activeGameTitle: String,
    hapticsEnabled: Boolean,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val profile by controller.activeProfile.collectAsStateWithLifecycle()
    val runtime by controller.runtime.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Collapsible Header
        BlueNeonGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("practice_macro_lab_toggle"),
            highlighted = expanded || runtime.isRunning,
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Gesture, contentDescription = null, tint = if (runtime.isRunning) StatusEmerald else tokens.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Offline Practice Macro Engine",
                        style = MaterialTheme.typography.titleMedium.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Single-player / practice only • ${profile.steps.size} steps • Dry-run safe",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background((if (runtime.isRunning) StatusEmerald else StatusAmber).copy(alpha = 0.16f))
                        .border(1.dp, (if (runtime.isRunning) StatusEmerald else StatusAmber).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = when {
                            runtime.isRunning -> "RUN L${runtime.currentLoop}"
                            runtime.isArmed -> "ARMED"
                            else -> "OFF"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (runtime.isRunning) StatusEmerald else StatusAmber,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse Macro Engine" else "Expand Macro Engine",
                    tint = tokens.accent,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            BlueNeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlighted = runtime.isRunning,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Prominent Anti-Cheat Warning Banner
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StatusRed.copy(alpha = 0.14f))
                            .border(1.dp, StatusRed.copy(alpha = 0.62f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = "Anti-cheat warning", tint = StatusRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = "ANTI-CHEAT WARNING — PRACTICE ONLY",
                                style = MaterialTheme.typography.labelSmall.copy(color = StatusRed, fontWeight = FontWeight.Bold),
                            )
                        }
                        Text(
                            text = "Online/ranked multiplayer games prohibit macros and may ban accounts. Use strictly for offline single-player practice or UI dry-run testing.",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontSize = 11.sp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.updateProfile { it.copy(antiCheatAccepted = !it.antiCheatAccepted) }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = profile.antiCheatAccepted,
                                onCheckedChange = { checked ->
                                    controller.updateProfile { it.copy(antiCheatAccepted = checked) }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = tokens.accent, checkmarkColor = tokens.onAccent),
                                modifier = Modifier.testTag("macro_anticheat_checkbox"),
                            )
                            Text(
                                text = "I confirm Single-Player / Practice only ($activeGameTitle)",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
                                maxLines = 2,
                            )
                        }
                    }

                    // Instant Kill-Switch + Run Preview / Arm Controls
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JellyGlassButton(
                            onClick = { if (runtime.isRunning) controller.killNow() else controller.startDryRun() },
                            primary = true,
                            enabled = profile.antiCheatAccepted || runtime.isRunning,
                            hapticsEnabled = hapticsEnabled,
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            testTag = "macro_run_preview_btn",
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(
                                    imageVector = if (runtime.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = tokens.onAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (runtime.isRunning) "Stop Preview" else "Run Dry-Run",
                                    style = MaterialTheme.typography.labelMedium.copy(color = tokens.onAccent, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                        JellyGlassButton(
                            onClick = { controller.killNow("Instant Kill-Switch tapped") },
                            primary = false,
                            hapticsEnabled = hapticsEnabled,
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            testTag = "macro_kill_switch_btn",
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Instant kill switch", tint = StatusRed, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Kill-Switch",
                                    style = MaterialTheme.typography.labelMedium.copy(color = StatusRed, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    // Dry-Run Pin & Vector Overlay Preview Canvas
                    DryRunPinVectorPreview(
                        steps = profile.steps,
                        activeStepIndex = runtime.activeStepIndex,
                    )

                    // Delay Presets (Fast / Balanced / Safe)
                    Text("Delay Preset", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroDelayPreset.entries.forEach { preset ->
                            NeonFilterChip(
                                label = "${preset.label} (${preset.defaultDelayMs}ms)",
                                selected = profile.delayPreset == preset,
                                onClick = { controller.setDelayPreset(preset) },
                                modifier = Modifier.weight(1f),
                                testTag = "macro_preset_${preset.id}",
                            )
                        }
                    }

                    // Loop Counter + Max-Runtime Auto-Stop Guard
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Loop Count: ${profile.loopCount}×", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary))
                            Text("Max Runtime: ${profile.maxRuntimeSeconds}s", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent))
                        }
                        Slider(
                            value = profile.loopCount.toFloat(),
                            onValueChange = { v -> controller.updateProfile { it.copy(loopCount = v.toInt().coerceIn(1, 50)) } },
                            valueRange = 1f..50f,
                            colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent),
                        )
                        Slider(
                            value = profile.maxRuntimeSeconds.toFloat(),
                            onValueChange = { v -> controller.updateProfile { it.copy(maxRuntimeSeconds = v.toInt().coerceIn(5, 120)) } },
                            valueRange = 5f..120f,
                            colors = SliderDefaults.colors(thumbColor = tokens.accentSecondary, activeTrackColor = tokens.accentSecondary),
                        )
                    }

                    // Optional Timing Jitter (±15%) Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.updateProfile { it.copy(jitterEnabled = !it.jitterEnabled) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Timing Jitter (±15%)", style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary))
                            Text("Varies practice/test delays around step target", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary))
                        }
                        Switch(
                            checked = profile.jitterEnabled,
                            onCheckedChange = { checked -> controller.updateProfile { it.copy(jitterEnabled = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent, uncheckedTrackColor = tokens.surface),
                            modifier = Modifier.testTag("macro_jitter_switch"),
                        )
                    }

                    // Volume (+) / Volume (-) Trigger Binding
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Volume Key Trigger", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                        Text(
                            text = if (runtime.isArmed) "Disarm" else "Arm Trigger",
                            style = MaterialTheme.typography.labelSmall.copy(color = if (runtime.isArmed) StatusAmber else tokens.accent, fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .clickable { controller.toggleArmed() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("macro_arm_btn"),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MacroVolumeTrigger.entries.forEach { trig ->
                            NeonFilterChip(
                                label = trig.label,
                                selected = profile.volumeTrigger == trig,
                                onClick = { controller.updateProfile { it.copy(volumeTrigger = trig) } },
                                modifier = Modifier.weight(1f),
                                testTag = "macro_vol_${trig.id}",
                            )
                        }
                    }

                    // Step Builder Controls (Tap / Hold-Release / Swipe)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MacroStepType.entries.forEach { type ->
                            JellyGlassButton(
                                onClick = { controller.addStep(type) },
                                primary = false,
                                height = 48.dp,
                                cornerRadius = 12.dp,
                                testTag = "macro_add_${type.id}",
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                    Text(type.label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile.steps.forEachIndexed { idx, step ->
                            MacroStepEditorRow(
                                index = idx,
                                step = step,
                                isActive = runtime.activeStepIndex == idx,
                                canDelete = profile.steps.size > 1,
                                onUpdate = { transform -> controller.updateStep(step.id, transform) },
                                onDelete = { controller.removeStep(step.id) },
                            )
                        }
                    }

                    // JSON Export / Import per-game profile
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JellyGlassButton(
                            onClick = onExportJson,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            testTag = "macro_export_json_btn",
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Text("Export JSON", style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold))
                            }
                        }
                        JellyGlassButton(
                            onClick = onImportJson,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            testTag = "macro_import_json_btn",
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = tokens.textPrimary, modifier = Modifier.size(16.dp))
                                Text("Import JSON", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }

                    // Execution Log + Safe Fallback Note
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.canvas.copy(alpha = 0.9f))
                            .border(1.dp, tokens.glassBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(14.dp))
                            Text(
                                text = runtime.executionModeNote,
                                style = MaterialTheme.typography.labelSmall.copy(color = StatusEmerald, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            )
                        }
                        runtime.lastStopReason?.let { reason ->
                            Text("Last status: $reason (${runtime.elapsedSeconds}s)", style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 10.sp))
                        }
                        runtime.recentEvents.forEach { evt ->
                            Text(evt, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp))
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Auto-stops immediately on onPause, screen-off, or Kill-Switch. External dispatch requires explicit user-enabled AccessibilityService or ADB UID 2000.",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary.copy(alpha = 0.85f), fontSize = 9.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DryRunPinVectorPreview(
    steps: List<MacroStep>,
    activeStepIndex: Int,
) {
    val tokens = LocalNeonTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.canvas.copy(alpha = 0.94f))
            .border(1.dp, tokens.accentBorder.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .testTag("macro_dry_run_canvas"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gridColor = tokens.glassBorder.copy(alpha = 0.25f)
            for (i in 1..3) {
                drawLine(gridColor, Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1.dp.toPx())
            }
            steps.forEachIndexed { idx, step ->
                val isActive = idx == activeStepIndex
                val start = Offset((step.xPercent / 100f) * w, (step.yPercent / 100f) * h)
                val pinColor = when {
                    isActive -> StatusEmerald
                    step.type == MacroStepType.HOLD_RELEASE -> StatusAmber
                    step.type == MacroStepType.SWIPE -> tokens.accentSecondary
                    else -> tokens.accent
                }
                if (step.type == MacroStepType.SWIPE) {
                    val end = Offset((step.endXPercent / 100f) * w, (step.endYPercent / 100f) * h)
                    drawLine(
                        color = pinColor.copy(alpha = if (isActive) 1f else 0.72f),
                        start = start,
                        end = end,
                        strokeWidth = (if (isActive) 4.dp else 2.5.dp).toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = if (isActive) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                    drawCircle(color = pinColor, radius = (if (isActive) 7.dp else 5.dp).toPx(), center = end)
                }
                if (step.type == MacroStepType.HOLD_RELEASE) {
                    drawCircle(
                        color = pinColor.copy(alpha = if (isActive) 0.35f else 0.2f),
                        radius = (if (isActive) 22.dp else 16.dp).toPx(),
                        center = start,
                    )
                    drawCircle(
                        color = pinColor,
                        radius = (if (isActive) 18.dp else 13.dp).toPx(),
                        center = start,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                drawCircle(
                    color = pinColor.copy(alpha = if (isActive) 1f else 0.85f),
                    radius = (if (isActive) 11.dp else 8.dp).toPx(),
                    center = start,
                )
            }
        }
        Text(
            text = "Dry-Run Pin & Vector Preview (x%, y%)",
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 9.sp),
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        )
    }
}

@Composable
private fun MacroStepEditorRow(
    index: Int,
    step: MacroStep,
    isActive: Boolean,
    canDelete: Boolean,
    onUpdate: ((MacroStep) -> MacroStep) -> Unit,
    onDelete: () -> Unit,
) {
    val tokens = LocalNeonTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) StatusEmerald.copy(alpha = 0.14f) else tokens.canvas.copy(alpha = 0.56f))
            .border(1.dp, if (isActive) StatusEmerald else tokens.glassBorder.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "#${index + 1} ${step.type.label} • (${step.xPercent.toInt()}%, ${step.yPercent.toInt()}%)" +
                    (if (step.type == MacroStepType.SWIPE) " → (${step.endXPercent.toInt()}%, ${step.endYPercent.toInt()}%)" else "") +
                    " • ${step.delayMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isActive) StatusEmerald else tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                ),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.testTag("macro_del_step_$index")) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete step", tint = StatusRed, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Slider(
                value = step.xPercent,
                onValueChange = { v -> onUpdate { it.copy(xPercent = v) } },
                valueRange = 4f..96f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent),
            )
            Slider(
                value = step.yPercent,
                onValueChange = { v -> onUpdate { it.copy(yPercent = v) } },
                valueRange = 4f..96f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = tokens.accentSecondary, activeTrackColor = tokens.accentSecondary),
            )
        }
        if (step.type != MacroStepType.TAP) {
            Text(
                text = if (step.type == MacroStepType.HOLD_RELEASE) "Hold: ${step.holdDurationMs}ms" else "Drag: ${step.holdDurationMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 9.sp),
            )
            Slider(
                value = step.holdDurationMs.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(holdDurationMs = v.toLong().coerceIn(80L, 3000L)) } },
                valueRange = 80f..3000f,
                colors = SliderDefaults.colors(thumbColor = StatusAmber, activeTrackColor = StatusAmber),
            )
        }
    }
}
