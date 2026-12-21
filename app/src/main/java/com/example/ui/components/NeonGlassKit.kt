package com.example.ui.components

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameItem
import com.example.ui.theme.LocalNeonTokens
import kotlin.math.cos
import kotlin.math.sin

/**
 * Low-overhead frosted glass card honoring Lite Glass Mode.
 * Never stacks live GPU blurs inside scrolling lists.
 */
@Composable
fun BlueNeonGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalNeonTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (highlighted) tokens.accentBorder else tokens.glassBorder
    val elevation = if (tokens.isLiteGlassMode) 0.dp else if (highlighted) 14.dp else 8.dp
    val surfaceBrush = Brush.verticalGradient(
        colors = listOf(
            tokens.glassFill.copy(alpha = (tokens.glassFill.alpha + 0.08f).coerceAtMost(0.96f)),
            tokens.glassFill,
            tokens.baseNavy.copy(alpha = if (tokens.isLiteGlassMode) 0.94f else 0.78f),
        ),
    )

    Box(
        modifier = modifier
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = if (highlighted) tokens.accentGlow else Color.Black.copy(alpha = 0.45f),
                        spotColor = if (highlighted) tokens.accentGlow else Color.Black.copy(alpha = 0.5f),
                    )
                } else Modifier,
            )
            .clip(shape)
            .background(brush = surfaceBrush)
            .border(
                width = if (highlighted) 1.25.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .drawWithContent {
                drawContent()
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, tokens.specularTop, Color.Transparent),
                    ),
                    start = Offset(size.width * 0.12f, 1.dp.toPx()),
                    end = Offset(size.width * 0.88f, 1.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Tactile Jelly Glass button with specular top crescent highlight, glossy inner sheen,
 * and springy press-scale micro-animation.
 */
@Composable
fun JellyGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    onPlaySound: (() -> Unit)? = null,
    height: Dp = 50.dp,
    cornerRadius: Dp = 18.dp,
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    val tokens = LocalNeonTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = if (tokens.isLiteGlassMode) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "jellyScale",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = if (primary) {
        Brush.verticalGradient(colors = listOf(tokens.accent.copy(alpha = 0.96f), tokens.accentSecondary.copy(alpha = 0.92f)))
    } else {
        Brush.verticalGradient(colors = listOf(tokens.surfaceElevated.copy(alpha = 0.88f), tokens.glassFill))
    }
    val borderColor = if (primary) Color.White.copy(alpha = 0.42f) else tokens.glassBorder

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .then(
                if (!tokens.isLiteGlassMode && primary) {
                    Modifier.shadow(elevation = 14.dp, shape = shape, ambientColor = tokens.accentGlow, spotColor = tokens.accentGlow)
                } else Modifier,
            )
            .minimumInteractiveComponentSize()
            .height(height.coerceAtLeast(48.dp))
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlaySound?.invoke()
                    onClick()
                },
            )
            .drawWithContent {
                drawContent()
                val padX = size.width * 0.08f
                val crescentH = size.height * 0.42f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (primary) 0.42f else tokens.specularTop.alpha),
                            Color.White.copy(alpha = 0f),
                        ),
                        startY = 2f,
                        endY = crescentH,
                    ),
                    topLeft = Offset(padX, 2f),
                    size = Size(size.width - padX * 2f, crescentH),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Single cross-fading hero backdrop. Uses GPU blur strictly on this single layer
 * and ONLY when Lite Glass Mode is OFF on API 31+.
 */
@Composable
fun NeonHeroBackdrop(
    activeGame: GameItem?,
    isPausedForGame: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalNeonTokens.current
    if (isPausedForGame) {
        Box(modifier = modifier.fillMaxSize().background(tokens.canvas))
        return
    }
    val useBlur = !tokens.isLiteGlassMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = modifier.fillMaxSize().background(tokens.canvas)) {
        Crossfade(
            targetState = activeGame,
            animationSpec = tween(durationMillis = if (tokens.isLiteGlassMode) 160 else 380),
            label = "heroBackdrop",
        ) { game ->
            when {
                game?.customCoverBitmap != null -> {
                    Image(
                        bitmap = game.customCoverBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (useBlur) Modifier.blur(26.dp) else Modifier)
                            .graphicsLayer { alpha = 0.34f },
                    )
                }
                game != null && game.bannerRes != null -> {
                    Image(
                        painter = painterResource(id = game.bannerRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (useBlur) Modifier.blur(26.dp) else Modifier)
                            .graphicsLayer { alpha = 0.34f },
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = 0.20f),
                            tokens.accentSecondary.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(220f, 180f),
                        radius = 1200f,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.canvas.copy(alpha = 0.56f),
                            tokens.baseNavy.copy(alpha = 0.85f),
                            tokens.canvas.copy(alpha = 0.96f),
                        ),
                    ),
                ),
        )
    }
}

@Composable
fun NeonCrestEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val tokens = LocalNeonTokens.current
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.45f
        val innerR = this.size.minDimension * 0.30f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accentGlow, Color.Transparent),
                center = Offset(cx, cy),
                radius = this.size.minDimension * 0.54f,
            ),
            radius = this.size.minDimension * 0.54f,
            center = Offset(cx, cy),
        )

        val hex = Path().apply {
            for (i in 0..5) {
                val angle = Math.toRadians((60.0 * i) - 30.0)
                val x = cx + (outerR * cos(angle)).toFloat()
                val y = cy + (outerR * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(
            path = hex,
            brush = Brush.linearGradient(listOf(tokens.accent, tokens.accentSecondary)),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val d = innerR * 0.54f
        drawLine(
            color = tokens.accent,
            start = Offset(cx - d, cy - d),
            end = Offset(cx + d, cy + d),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(cx + d, cy - d),
            end = Offset(cx - d, cy + d),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun GameArtworkImage(
    game: GameItem,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val tokens = LocalNeonTokens.current
    when {
        game.customCoverBitmap != null -> {
            Image(
                bitmap = game.customCoverBitmap,
                contentDescription = "${game.title} custom cover",
                contentScale = contentScale,
                modifier = modifier,
            )
        }
        game.bannerRes != null -> {
            Image(
                painter = painterResource(id = game.bannerRes),
                contentDescription = "${game.title} banner",
                contentScale = contentScale,
                modifier = modifier,
            )
        }
        game.appIcon != null -> {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(listOf(tokens.surfaceElevated, tokens.baseNavy)),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = game.appIcon,
                    contentDescription = "${game.title} icon",
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
                )
            }
        }
        else -> {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(listOf(tokens.surfaceElevated, tokens.baseNavy)),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = game.title.take(2).uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun NeonFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val tokens = LocalNeonTokens.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
            onClick()
        },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) tokens.accentSoft else tokens.glassFill.copy(alpha = 0.72f),
        border = BorderStroke(if (selected) 1.25.dp else 1.dp, if (selected) tokens.accentBorder else tokens.glassBorder),
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .height(48.dp),
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) tokens.accent else tokens.textSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
            )
        }
    }
}
