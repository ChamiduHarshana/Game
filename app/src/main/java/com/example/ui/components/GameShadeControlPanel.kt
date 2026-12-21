package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.GameShadeSnapshot
import com.example.service.ShadeAction
import com.example.ui.theme.LocalNeonTokens
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed

@Composable
fun GameShadeControlPanel(
    visible: Boolean,
    snapshot: GameShadeSnapshot,
    mode: GlassPanelMode,
    onDismiss: () -> Unit,
    onToggleService: () -> Unit,
    onAction: (ShadeAction) -> Unit,
) {
    val tokens = LocalNeonTokens.current
    BlueNeonGlassPanel(
        visible = visible,
        title = "In-Game Control Shade",
        subtitle = if (snapshot.isActive) "Ongoing notification active • ${snapshot.gameTitle}" else "Notification shade idle • 12 quick actions",
        mode = mode,
        onDismiss = onDismiss,
        testTag = "game_shade_control_panel",
    ) {
        JellyGlassButton(
            onClick = onToggleService,
            primary = !snapshot.isActive,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
            testTag = "shade_toggle_service_btn",
        ) {
            Text(
                text = if (snapshot.isActive) "Dismiss Shade Notification" else "Post Ongoing Shade Notification",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (!snapshot.isActive) tokens.onAccent else StatusAmber,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        val items = listOf(
            ShadeTileSpec(ShadeAction.RECORD_TOGGLE, Icons.Rounded.FiberManualRecord, if (snapshot.isRecording) "Stop Rec" else "Record", if (snapshot.isRecording) StatusRed else tokens.accent, snapshot.isRecording),
            ShadeTileSpec(ShadeAction.SCREENSHOT, Icons.Rounded.Screenshot, "Screenshot", tokens.accent, false),
            ShadeTileSpec(ShadeAction.RAM_TRIM, Icons.Rounded.Memory, snapshot.ramFreedText ?: "RAM Trim", StatusEmerald, false),
            ShadeTileSpec(ShadeAction.BG_KILLER, Icons.Rounded.CleaningServices, "BG Killer", tokens.accent, false),
            ShadeTileSpec(ShadeAction.FPS_READOUT, Icons.Rounded.Speed, snapshot.fpsSummary, tokens.accent, false),
            ShadeTileSpec(ShadeAction.COOLDOWN_5M, Icons.Rounded.Thermostat, if (snapshot.cooldownActive) "Cooling 5m" else "Cool 5m", if (snapshot.tempC >= 42f) StatusRed else StatusAmber, snapshot.cooldownActive),
            ShadeTileSpec(ShadeAction.DND_TOGGLE, Icons.Rounded.DoNotDisturbOn, if (snapshot.isDndOn) "DND On" else "DND", if (snapshot.isDndOn) StatusEmerald else tokens.accent, snapshot.isDndOn),
            ShadeTileSpec(ShadeAction.BRIGHTNESS_LOCK, Icons.Rounded.Brightness6, "Brightness", tokens.accent, false),
            ShadeTileSpec(ShadeAction.ORIENTATION_TOGGLE, Icons.Rounded.ScreenRotation, snapshot.orientationLabel, tokens.accent, false),
            ShadeTileSpec(ShadeAction.PING_CLOUDFLARE, Icons.Rounded.Wifi, snapshot.pingMs?.let { "1.1.1.1 ${it}ms" } ?: "Ping 1.1.1.1", tokens.accent, false),
            ShadeTileSpec(ShadeAction.ANIM_FLIP, Icons.Rounded.Animation, "Anim ${snapshot.animScaleLabel}", tokens.accent, false),
            ShadeTileSpec(ShadeAction.PANIC_RESTORE, Icons.Rounded.Restore, "Panic Reset", StatusRed, false),
        )

        items.chunked(3).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { spec ->
                    ShadeActionTile(
                        spec = spec,
                        onClick = { onAction(spec.action) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Text(
            text = "Tip: Add the 'xCHAMi Shade' Quick Settings tile from Android's top pull-down bar to launch or jump back here anytime. Screen recording requests system MediaProjection consent.",
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary, fontSize = 10.sp),
        )
    }
}

private data class ShadeTileSpec(
    val action: ShadeAction,
    val icon: ImageVector,
    val label: String,
    val tint: Color,
    val active: Boolean,
)

@Composable
private fun ShadeActionTile(
    spec: ShadeTileSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (spec.active) spec.tint.copy(alpha = 0.2f) else tokens.glassFill.copy(alpha = 0.8f))
            .border(1.dp, if (spec.active) spec.tint else tokens.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag("shade_tile_${spec.action.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(spec.icon, contentDescription = spec.label, tint = spec.tint, modifier = Modifier.size(20.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = tokens.textPrimary,
                fontWeight = if (spec.active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
