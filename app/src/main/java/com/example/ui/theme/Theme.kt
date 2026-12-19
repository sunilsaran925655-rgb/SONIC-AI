package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SonicDarkColorScheme = darkColorScheme(
    primary = SonicNeonPink,
    onPrimary = SonicTextPrimary,
    primaryContainer = SonicDeepPlum,
    onPrimaryContainer = SonicLavenderGlow,
    secondary = SonicElectricViolet,
    onSecondary = SonicTextPrimary,
    secondaryContainer = SonicSurfaceVariant,
    onSecondaryContainer = SonicLavenderGlow,
    tertiary = SonicVibrantPurple,
    onTertiary = SonicObsidian,
    background = SonicObsidian,
    onBackground = SonicTextPrimary,
    surface = SonicVoid,
    onSurface = SonicTextPrimary,
    surfaceVariant = SonicSurfaceElevated,
    onSurfaceVariant = SonicTextSecondary,
    surfaceContainerLowest = SonicObsidian,
    surfaceContainerLow = SonicVoid,
    surfaceContainer = SonicSurfaceDark,
    surfaceContainerHigh = SonicSurfaceElevated,
    surfaceContainerHighest = SonicSurfaceVariant,
    outline = GlassBorderViolet,
    outlineVariant = GlassBorderSubtle,
    error = SonicError,
    onError = SonicObsidian,
    errorContainer = SonicErrorContainer,
    onErrorContainer = SonicTextPrimary,
)

private val SonicShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SonicAiTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SonicDarkColorScheme,
        typography = Typography,
        shapes = SonicShapes,
        content = content,
    )
}
