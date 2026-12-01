package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OledDarkColorScheme = darkColorScheme(
    primary = EmeraldActive,
    onPrimary = OledBlack,
    primaryContainer = EmeraldTintBg,
    onPrimaryContainer = EmeraldBright,
    secondary = TextPrimary,
    onSecondary = OledBlack,
    secondaryContainer = OledSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberHighLoad,
    onTertiary = OledBlack,
    tertiaryContainer = AmberTintBg,
    onTertiaryContainer = AmberSoft,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = OledCard,
    onSurface = TextPrimary,
    surfaceVariant = OledSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = OledCard,
    surfaceContainer = OledSurfaceSubtle,
    surfaceContainerHigh = OledSurfaceElevated,
    surfaceContainerHighest = OledSurfaceHover,
    outline = OledBorderBoundary,
    outlineVariant = OledBorder,
    error = CrimsonOff,
    onError = TextPrimary,
    errorContainer = CrimsonTintBg,
    onErrorContainer = CrimsonSoft
)

private val CromaAcShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun CromaAcTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OledDarkColorScheme,
        typography = Typography,
        shapes = CromaAcShapes,
        content = content
    )
}
