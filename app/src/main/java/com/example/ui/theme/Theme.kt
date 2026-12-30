package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.storage.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = ElectricVioletDeep,
    onPrimaryContainer = Color(0xFFECE8FF),
    secondary = ElectricCyan,
    onSecondary = Color(0xFF002029),
    secondaryContainer = Color(0xFF0A3A4D),
    onSecondaryContainer = Color(0xFFB8F2FF),
    tertiary = StudioCoral,
    onTertiary = Color.White,
    background = StudioBgDark,
    onBackground = StudioOnSurfaceDark,
    surface = StudioSurfaceDark,
    onSurface = StudioOnSurfaceDark,
    surfaceVariant = StudioSurfaceVariantDark,
    onSurfaceVariant = StudioOnSurfaceMutedDark,
    surfaceContainerLowest = Color(0xFF070910),
    surfaceContainerLow = Color(0xFF0E121F),
    surfaceContainer = StudioSurfaceDark,
    surfaceContainerHigh = StudioSurfaceVariantDark,
    surfaceContainerHighest = StudioSurfaceHighDark,
    outline = StudioOutlineDark,
    outlineVariant = Color(0xFF212942),
    error = Color(0xFFFF5C6C),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricVioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E2FF),
    onPrimaryContainer = Color(0xFF1F0C6B),
    secondary = ElectricCyanDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0F3FF),
    onSecondaryContainer = Color(0xFF003547),
    tertiary = StudioCoral,
    onTertiary = Color.White,
    background = StudioBgLight,
    onBackground = StudioOnSurfaceLight,
    surface = StudioSurfaceLight,
    onSurface = StudioOnSurfaceLight,
    surfaceVariant = StudioSurfaceVariantLight,
    onSurfaceVariant = StudioOnSurfaceMutedLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3FA),
    surfaceContainer = Color(0xFFEBEEF8),
    surfaceContainerHigh = Color(0xFFE3E8F5),
    surfaceContainerHighest = Color(0xFFD8DFEF),
    outline = StudioOutlineLight,
    outlineVariant = Color(0xFFE2E6F2),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MemeStudioTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
