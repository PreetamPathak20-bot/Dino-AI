package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DinoDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = NavyVoid,
    primaryContainer = Color(0xFF15326B),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E1A5B),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = MintSuccess,
    onTertiary = NavyVoid,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = NavyVoid,
    onBackground = TextBright,
    surface = NavySurface,
    onSurface = TextBright,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = TextMuted,
    outline = NavyOutline,
    outlineVariant = Color(0xFF1E2952),
    error = CoralError,
    onError = NavyVoid
)

private val DinoLightColorScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF065F46),
    background = LightCanvas,
    onBackground = InkPrimary,
    surface = LightSurface,
    onSurface = InkPrimary,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = InkSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val DinoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DinoAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DinoDarkColorScheme else DinoLightColorScheme,
        typography = DinoTypography,
        shapes = DinoShapes,
        content = content
    )
}
