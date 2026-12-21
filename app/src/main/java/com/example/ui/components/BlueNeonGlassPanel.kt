package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeonTokens

enum class GlassPanelMode {
    BOTTOM_SHEET,
    SIDE_DRAWER,
}

/**
 * Reusable Blue Neon × Jelly Glass overlay panel supporting both bottom-sheet and
 * slide-over drawer layouts. Strictly honors Lite Glass Mode (pre-rendered neon gradients
 * and 1px cyan borders without stacked live GPU blurs).
 */
@Composable
fun BlueNeonGlassPanel(
    visible: Boolean,
    title: String,
    subtitle: String? = null,
    mode: GlassPanelMode = GlassPanelMode.BOTTOM_SHEET,
    onDismiss: () -> Unit,
    testTag: String = "blue_neon_glass_panel",
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalNeonTokens.current
    BackHandler(enabled = visible) { onDismiss() }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAA02050B))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (mode == GlassPanelMode.SIDE_DRAWER) Alignment.CenterEnd else Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = if (mode == GlassPanelMode.SIDE_DRAWER) {
                slideInHorizontally { it } + fadeIn()
            } else {
                slideInVertically { it } + fadeIn()
            },
            exit = if (mode == GlassPanelMode.SIDE_DRAWER) {
                slideOutHorizontally { it } + fadeOut()
            } else {
                slideOutVertically { it } + fadeOut()
            },
        ) {
            val shape = if (mode == GlassPanelMode.SIDE_DRAWER) {
                RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
            } else {
                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            }
            val panelModifier = if (mode == GlassPanelMode.SIDE_DRAWER) {
                Modifier
                    .fillMaxHeight()
                    .widthIn(min = 300.dp, max = 380.dp)
                    .fillMaxWidth(0.86f)
            } else {
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            }
            val bgBrush = Brush.verticalGradient(
                colors = listOf(
                    tokens.surfaceElevated.copy(alpha = if (tokens.isLiteGlassMode) 0.98f else 0.94f),
                    tokens.baseNavy.copy(alpha = 0.98f),
                    tokens.canvas,
                ),
            )

            Column(
                modifier = panelModifier
                    .testTag(testTag)
                    .clip(shape)
                    .background(bgBrush)
                    .border(1.25.dp, tokens.accentBorder, shape)
                    .drawWithContent {
                        drawContent()
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, tokens.specularTop, Color.Transparent),
                            ),
                            start = Offset(size.width * 0.1f, 1.dp.toPx()),
                            end = Offset(size.width * 0.9f, 1.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (mode == GlassPanelMode.BOTTOM_SHEET) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(tokens.accentBorder.copy(alpha = 0.7f)),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("${testTag}_close_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close panel",
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}
