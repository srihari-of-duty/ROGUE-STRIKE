package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkScheme = darkColorScheme(
    primary = TacticalCrimson,
    onPrimary = TacticalWhite,
    primaryContainer = TacticalCrimsonDark,
    onPrimaryContainer = TacticalWhite,
    secondary = TacticalAmber,
    onSecondary = TacticalObsidian,
    secondaryContainer = TacticalSteel,
    onSecondaryContainer = TacticalWhite,
    tertiary = TacticalTeal,
    onTertiary = TacticalObsidian,
    background = TacticalObsidian,
    onBackground = TacticalWhite,
    surface = TacticalCarbon,
    onSurface = TacticalWhite,
    surfaceVariant = TacticalSteel,
    onSurfaceVariant = TacticalMuted,
    outline = TacticalSlateBorder,
    error = TacticalCrimsonGlow,
    onError = TacticalObsidian
)

private val TacticalShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun IronSightTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TacticalDarkScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
