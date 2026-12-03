package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Palette
val LightCanvasBase = Color(0xFFF2F2F7)
val LightSurfaceElevated = Color(0xFFFFFFFF)
val LightTextPrimary = Color(0xFF0A0A0F)
val LightTextSecondary = Color(0xFF63636A)
val LightTextTertiary = Color(0xFF8E8E93)
val LightDivider = Color(0x14000000)

// Dark Palette (Pure Black OLED)
val DarkCanvasBase = Color(0xFF000000)
val DarkSurfaceElevated = Color(0xFF1C1C1E)
val DarkSurfaceTop = Color(0xFF2C2C2E)
val DarkTextPrimary = Color(0xFFF8F9FC)
val DarkTextSecondary = Color(0xFFAEAEB2)
val DarkTextTertiary = Color(0xFF6E6E73)
val DarkDivider = Color(0x18FFFFFF)

// iOS 27 System Tints
val IOSBlueLight = Color(0xFF007AFF)
val IOSBlueDark = Color(0xFF0A84FF)

val IOSIndigo = Color(0xFF5E5CE6)
val IOSPink = Color(0xFFFF375F)
val IOSTeal = Color(0xFF64D2FF)
val IOSGreen = Color(0xFF30D158)
val IOSGreenDark = IOSGreen
val IOSGreenLight = Color(0xFF34C759)
val IOSRed = Color(0xFFFF453A)
val IOSRedDark = IOSRed
val IOSRedLight = Color(0xFFFF3B30)

val IOSVioletOrb = Color(0xFFBF5AF2)
val IOSAmberWarm = Color(0xFFFF9F0A)

enum class AccentTheme(
    val label: String,
    val darkColor: Color,
    val lightColor: Color,
) {
    BLUE("Ocean Blue", IOSBlueDark, IOSBlueLight),
    INDIGO("Deep Indigo", IOSIndigo, Color(0xFF4B49C8)),
    VIOLET("Liquid Violet", IOSVioletOrb, Color(0xFF9E3CD0)),
    PINK("Rose Pink", IOSPink, Color(0xFFD9244A)),
    TEAL("Arctic Teal", IOSTeal, Color(0xFF0099CC)),
    GREEN("Emerald", IOSGreen, IOSGreenLight),
    AMBER("Warm Amber", IOSAmberWarm, Color(0xFFD97B00)),
}

val AvatarPalette: List<Pair<Color, Color>> = listOf(
    IOSBlueDark to IOSIndigo,
    IOSVioletOrb to IOSPink,
    IOSGreen to Color(0xFF00C7BE),
    IOSAmberWarm to IOSRed,
    IOSTeal to IOSBlueDark,
    Color(0xFFAC8E68) to Color(0xFF636366),
)
