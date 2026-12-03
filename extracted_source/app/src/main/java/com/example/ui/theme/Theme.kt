package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.IconPackOption
import com.example.data.local.UiDensityOption

val LocalIsDarkTheme = compositionLocalOf { false }
val LocalGlassIntensity = compositionLocalOf { 1.0f }
val LocalIconPack = compositionLocalOf { IconPackOption.OUTLINE }
val LocalUiDensity = compositionLocalOf { UiDensityOption.COMFORTABLE }

@Composable
fun ICall27Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: AccentTheme = AccentTheme.BLUE,
    glassIntensity: Float = 1.0f,
    iconPack: IconPackOption = IconPackOption.OUTLINE,
    uiDensity: UiDensityOption = UiDensityOption.COMFORTABLE,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentTheme.darkColor,
            onPrimary = Color.White,
            primaryContainer = accentTheme.darkColor.copy(alpha = 0.24f),
            onPrimaryContainer = Color(0xFFEAF2FF),
            secondary = IOSTeal,
            onSecondary = Color(0xFF002330),
            tertiary = IOSVioletOrb,
            onTertiary = Color.White,
            background = DarkCanvasBase,
            onBackground = DarkTextPrimary,
            surface = DarkSurfaceElevated,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceTop,
            onSurfaceVariant = DarkTextSecondary,
            outline = DarkDivider,
            error = IOSRed,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = accentTheme.lightColor,
            onPrimary = Color.White,
            primaryContainer = accentTheme.lightColor.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF002652),
            secondary = IOSIndigo,
            onSecondary = Color.White,
            tertiary = IOSVioletOrb,
            onTertiary = Color.White,
            background = LightCanvasBase,
            onBackground = LightTextPrimary,
            surface = LightSurfaceElevated,
            onSurface = LightTextPrimary,
            surfaceVariant = Color(0xFFE5E5EA),
            onSurfaceVariant = LightTextSecondary,
            outline = LightDivider,
            error = IOSRedLight,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalGlassIntensity provides glassIntensity.coerceIn(0.4f, 1.3f),
        LocalIconPack provides iconPack,
        LocalUiDensity provides uiDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
