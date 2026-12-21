package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MotoMetaLightColorScheme = lightColorScheme(
    primary = SoftCeleste,
    onPrimary = OnCeleste,
    primaryContainer = CelesteMist,
    onPrimaryContainer = DeepCelesteInk,
    secondary = VelvetBlack,
    onSecondary = PureWhite,
    secondaryContainer = InkMist,
    onSecondaryContainer = VelvetBlack,
    tertiary = SoftAqua,
    onTertiary = PureWhite,
    tertiaryContainer = SoftAquaContainer,
    onTertiaryContainer = DeepAquaInk,
    error = SoftRose,
    onError = PureWhite,
    errorContainer = SoftRoseContainer,
    onErrorContainer = SoftRose,
    background = MistWhite,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = CloudTint,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = MistWhite,
    surfaceContainer = CloudTint,
    surfaceContainerHigh = SoftIce,
    surfaceContainerHighest = HairlineMist,
    outline = MutedSlate,
    outlineVariant = HairlineMist
)

val MotoMetaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MotoMetaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MotoMetaLightColorScheme,
        typography = MotoMetaTypography,
        shapes = MotoMetaShapes,
        content = content
    )
}
