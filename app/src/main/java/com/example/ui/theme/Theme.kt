package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private fun darkScheme(accent: AccentColorOption) = darkColorScheme(
    primary = accent.primary,
    onPrimary = Color.White,
    secondary = accent.secondary,
    onSecondary = Color.White,
    tertiary = NeonPurple,
    background = CyberBlack,
    onBackground = TextPrimaryDark,
    surface = CyberSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = CyberBorder,
    outlineVariant = Color(0xFF1E1E26)
)

private fun lightScheme(accent: AccentColorOption) = lightColorScheme(
    primary = accent.primary,
    onPrimary = Color.White,
    secondary = accent.secondary,
    onSecondary = Color.White,
    tertiary = NeonPurple,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    outlineVariant = Color(0xFFD5DCE6)
)

object NomiGradients {
    val cyanBlue = Brush.linearGradient(
        colors = listOf(Color(0xFF29B6F6), Color(0xFF1E88E5))
    )
    val darkCyanBlue = Brush.linearGradient(
        colors = listOf(Color(0xFF00C6FF), Color(0xFF0072FF))
    )
    val cyberRainbow = Brush.linearGradient(
        colors = listOf(Color(0xFF29B6F6), Color(0xFF1E88E5), Color(0xFF7C4DFF))
    )
    val glowCyan = Brush.radialGradient(
        colors = listOf(NeonCyan.copy(alpha = 0.25f), Color.Transparent)
    )
    val glowPurple = Brush.radialGradient(
        colors = listOf(NeonPurple.copy(alpha = 0.20f), Color.Transparent)
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) darkScheme(accentOption) else lightScheme(accentOption)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
