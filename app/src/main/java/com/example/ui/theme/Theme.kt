package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AuraColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = StudioObsidian,
    primaryContainer = CyanDeep,
    onPrimaryContainer = CyanGlow,
    secondary = VioletAura,
    onSecondary = StudioObsidian,
    secondaryContainer = VioletDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberThink,
    onTertiary = StudioObsidian,
    tertiaryContainer = AmberDeep,
    onTertiaryContainer = TextPrimary,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = StudioSurfaceBright,
    outline = StudioOutline,
    error = RoseError,
    onError = StudioObsidian,
    errorContainer = RoseDeep,
    onErrorContainer = TextPrimary
)

val AuraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AuraVoxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuraColorScheme,
        typography = AuraTypography,
        shapes = AuraShapes,
        content = content
    )
}
