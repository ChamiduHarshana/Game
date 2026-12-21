package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Immutable
data class NeonTokens(
    val themeId: NeonThemeId = NeonThemeId.BLUE_NEON_JELLY,
    val isLight: Boolean = false,
    val isLiteGlassMode: Boolean = false,
    val canvas: Color = NeonThemeId.BLUE_NEON_JELLY.canvas,
    val baseNavy: Color = NeonThemeId.BLUE_NEON_JELLY.baseNavy,
    val surface: Color = NeonThemeId.BLUE_NEON_JELLY.surface,
    val surfaceElevated: Color = NeonThemeId.BLUE_NEON_JELLY.surfaceElevated,
    val glassFill: Color = NeonThemeId.BLUE_NEON_JELLY.glassFill,
    val glassBorder: Color = NeonThemeId.BLUE_NEON_JELLY.glassBorder,
    val specularTop: Color = Color.White.copy(alpha = 0.22f),
    val textPrimary: Color = NeonThemeId.BLUE_NEON_JELLY.textPrimary,
    val textSecondary: Color = NeonThemeId.BLUE_NEON_JELLY.textSecondary,
    val accent: Color = NeonThemeId.BLUE_NEON_JELLY.defaultAccent,
    val accentSecondary: Color = NeonThemeId.BLUE_NEON_JELLY.secondaryAccent,
    val accentSoft: Color = NeonThemeId.BLUE_NEON_JELLY.defaultAccent.copy(alpha = 0.16f),
    val accentBorder: Color = NeonThemeId.BLUE_NEON_JELLY.defaultAccent.copy(alpha = 0.48f),
    val accentGlow: Color = NeonThemeId.BLUE_NEON_JELLY.defaultAccent.copy(alpha = 0.28f),
    val onAccent: Color = NeonThemeId.BLUE_NEON_JELLY.onAccent,
)

val LocalNeonTokens = staticCompositionLocalOf { NeonTokens() }

val NeonShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun BlueNeonGameSpaceTheme(
    themeId: NeonThemeId = NeonThemeId.BLUE_NEON_JELLY,
    customAccentHex: Long? = null,
    isLiteGlassMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val accent = customAccentHex?.let { Color(it) } ?: themeId.defaultAccent
    val onAccent = if (accent.luminance() > 0.42f) Color(0xFF021626) else Color(0xFFF2F9FF)

    val tokens = NeonTokens(
        themeId = themeId,
        isLight = themeId.isLight,
        isLiteGlassMode = isLiteGlassMode,
        canvas = themeId.canvas,
        baseNavy = themeId.baseNavy,
        surface = themeId.surface,
        surfaceElevated = themeId.surfaceElevated,
        glassFill = if (isLiteGlassMode) themeId.glassLiteFill else themeId.glassFill,
        glassBorder = if (customAccentHex != null) accent.copy(alpha = 0.36f) else themeId.glassBorder,
        specularTop = Color.White.copy(
            alpha = when {
                themeId.isLight && isLiteGlassMode -> 0.48f
                themeId.isLight -> 0.78f
                isLiteGlassMode -> 0.12f
                else -> 0.20f
            },
        ),
        textPrimary = themeId.textPrimary,
        textSecondary = themeId.textSecondary,
        accent = accent,
        accentSecondary = themeId.secondaryAccent,
        accentSoft = accent.copy(alpha = if (themeId.isLight) 0.14f else 0.18f),
        accentBorder = accent.copy(alpha = if (themeId.isLight) 0.56f else 0.50f),
        accentGlow = accent.copy(alpha = 0.28f),
        onAccent = onAccent,
    )

    val colorScheme = if (tokens.isLight) {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = tokens.accentSecondary,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.baseNavy,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.glassBorder,
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = tokens.accentSecondary,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.baseNavy,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.glassBorder,
        )
    }

    CompositionLocalProvider(LocalNeonTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GameSpaceTypography,
            shapes = NeonShapes,
            content = content,
        )
    }
}
