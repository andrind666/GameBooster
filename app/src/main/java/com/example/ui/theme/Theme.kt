package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val GamingDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = CyberBlack,
    primaryContainer = SurfaceHighlight,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricBlue,
    onSecondary = TextPrimaryDark,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = NeonAzure,
    tertiary = BoostEmerald,
    onTertiary = CyberBlack,
    tertiaryContainer = Color(0xFF0A2E24),
    onTertiaryContainer = BoostEmerald,
    background = CyberBlack,
    onBackground = TextPrimaryDark,
    surface = DeepNavy,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceNavy,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = CyberBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = SurfaceNavy,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceHighlight,
    outline = OutlineDark,
    outlineVariant = Color(0xFF1A2742),
    error = BoostCrimson,
    onError = TextPrimaryDark,
    errorContainer = Color(0xFF3B1222),
    onErrorContainer = BoostCrimson
)

private val GamingLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightSurface,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightPrimary,
    secondary = LightSecondary,
    onSecondary = LightSurface,
    secondaryContainer = Color(0xFFE0F7FA),
    onSecondaryContainer = LightSecondary,
    tertiary = Color(0xFF00875A),
    onTertiary = LightSurface,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = Color(0xFFD32F2F),
    onError = LightSurface
)

private val BoosterShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UltimateGameBoosterTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GamingDarkColorScheme else GamingLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = BoosterShapes,
        content = content
    )
}
