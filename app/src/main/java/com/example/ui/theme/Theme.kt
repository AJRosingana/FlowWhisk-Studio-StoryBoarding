package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = AmberSlate,
    onPrimary = AmberDeep,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberGlow,
    secondary = CyanConduit,
    onSecondary = CyanDeep,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanConduit,
    tertiary = EmeraldBeat,
    onTertiary = EmeraldDeep,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldBeat,
    background = StudioObsidian,
    onBackground = InkBright,
    surface = StudioSlate,
    onSurface = InkBright,
    surfaceVariant = StudioSlateElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = StudioSlateElevated,
    surfaceContainerHigh = StudioSlateHighest,
    outline = StudioHairline,
    outlineVariant = StudioHairline.copy(alpha = 0.6f),
    error = CrimsonError,
    onError = CrimsonContainer,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FlowWhiskStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
