package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Cyber Obsidian & Midnight Navy Neutrals
val CyberObsidian = Color(0xFF04060E)
val MidnightNavy = Color(0xFF0A1124)
val NavySurface = Color(0xFF0F1B36)
val NavySurfaceElevated = Color(0xFF16254A)

// Electric Blue & Cyan Neon Signature Accents
val ElectricBlue = Color(0xFF2979FF)
val NeonCyan = Color(0xFF00E5FF)
val BrightAqua = Color(0xFF00F0FF)

// Status Colors
val StatusEmerald = Color(0xFF34D399)
val StatusAmber = Color(0xFFFBBF24)
val StatusRed = Color(0xFFFF5C77)

// Multi-Theme Engine (4 Blue Neon / Cyber presets — zero Sakura)
enum class NeonThemeId(
    val id: String,
    val displayName: String,
    val tagline: String,
    val isLight: Boolean,
    val canvas: Color,
    val baseNavy: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassFill: Color,
    val glassLiteFill: Color,
    val glassBorder: Color,
    val defaultAccent: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onAccent: Color,
) {
    BLUE_NEON_JELLY(
        id = "blue_neon_jelly",
        displayName = "Blue Neon",
        tagline = "Cyber obsidian & electric cyan",
        isLight = false,
        canvas = Color(0xFF04060E),
        baseNavy = Color(0xFF0A1124),
        surface = Color(0xFF0F1B36),
        surfaceElevated = Color(0xFF16264B),
        glassFill = Color(0xB30D1730),
        glassLiteFill = Color(0xEB0C152B),
        glassBorder = Color(0x3D00E5FF),
        defaultAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF2979FF),
        textPrimary = Color(0xFFEAF6FF),
        textSecondary = Color(0xFF91B1D4),
        onAccent = Color(0xFF021626),
    ),
    MIDNIGHT_CYAN(
        id = "midnight_cyan",
        displayName = "Midnight Cyan",
        tagline = "Deep abyss & laser aqua",
        isLight = false,
        canvas = Color(0xFF030A10),
        baseNavy = Color(0xFF061521),
        surface = Color(0xFF0B2233),
        surfaceElevated = Color(0xFF113148),
        glassFill = Color(0xB8081C2B),
        glassLiteFill = Color(0xEC071926),
        glassBorder = Color(0x4200F0FF),
        defaultAccent = Color(0xFF00F0FF),
        secondaryAccent = Color(0xFF0EA5E9),
        textPrimary = Color(0xFFE6FCFF),
        textSecondary = Color(0xFF83B9C9),
        onAccent = Color(0xFF011B21),
    ),
    ARCTIC_GLASS(
        id = "arctic_glass",
        displayName = "Arctic Glass",
        tagline = "Frost ice daylight & cobalt",
        isLight = true,
        canvas = Color(0xFFEEF5FD),
        baseNavy = Color(0xFFDFECFA),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF3F8FE),
        glassFill = Color(0xC2FFFFFF),
        glassLiteFill = Color(0xF2F7FBFF),
        glassBorder = Color(0x662979FF),
        defaultAccent = Color(0xFF1D6CEB),
        secondaryAccent = Color(0xFF00A8D6),
        textPrimary = Color(0xFF0B1A33),
        textSecondary = Color(0xFF47638C),
        onAccent = Color(0xFFFFFFFF),
    ),
    OBSIDIAN_PRO(
        id = "obsidian_pro",
        displayName = "Obsidian Pro",
        tagline = "Stealth charcoal & ice blue",
        isLight = false,
        canvas = Color(0xFF05070B),
        baseNavy = Color(0xFF0B0F17),
        surface = Color(0xFF121824),
        surfaceElevated = Color(0xFF1B2436),
        glassFill = Color(0xBA0E131E),
        glassLiteFill = Color(0xEF0E131E),
        glassBorder = Color(0x3660A5FA),
        defaultAccent = Color(0xFF3B82F6),
        secondaryAccent = Color(0xFF38BDF8),
        textPrimary = Color(0xFFF1F5FB),
        textSecondary = Color(0xFF94A3B8),
        onAccent = Color(0xFFFFFFFF),
    );

    companion object {
        fun fromId(id: String): NeonThemeId = entries.firstOrNull { it.id == id } ?: BLUE_NEON_JELLY
    }
}

val NeonAccentSwatches: List<Pair<String, Long>> = listOf(
    "Cyan" to 0xFF00E5FF,
    "Aqua" to 0xFF00F0FF,
    "Electric" to 0xFF2979FF,
    "Ice" to 0xFF60A5FA,
    "Cobalt" to 0xFF3B82F6,
    "Teal" to 0xFF2DD4BF,
    "Mint" to 0xFF34D399,
    "Indigo" to 0xFF818CF8,
)
