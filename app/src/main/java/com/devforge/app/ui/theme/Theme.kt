package com.devforge.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DevForgeAmoledColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = AmoledBlack,
    primaryContainer = CyanDim,
    onPrimaryContainer = CyanElectric,
    secondary = EmeraldTerminal,
    onSecondary = AmoledBlack,
    secondaryContainer = EmeraldDim,
    onSecondaryContainer = EmeraldTerminal,
    tertiary = AmberMetric,
    onTertiary = AmoledBlack,
    tertiaryContainer = AmberDim,
    onTertiaryContainer = AmberMetric,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceObsidian,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = SurfaceObsidian,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceCard,
    surfaceContainerHighest = SurfaceCard,
    outline = BorderHairline,
    outlineVariant = BorderActive,
    error = CoralError,
    onError = AmoledBlack,
    errorContainer = CoralDim,
    onErrorContainer = CoralError
)

val DevForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DevForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DevForgeAmoledColorScheme,
        typography = DevForgeTypography,
        shapes = DevForgeShapes,
        content = content
    )
}
