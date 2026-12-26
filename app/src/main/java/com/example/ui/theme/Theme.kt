package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

private val CockpitDarkColorScheme = darkColorScheme(
    primary = TealPrimary,
    onPrimary = OnTeal,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealPrimary,
    secondary = AmberParked,
    onSecondary = ObsidianBase,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberParked,
    tertiary = SkyStream,
    onTertiary = ObsidianBase,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = ConsoleSurface,
    onSurface = TextPrimary,
    surfaceVariant = ConsoleSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBase,
    surfaceContainerLow = ConsoleSurface,
    surfaceContainer = ConsoleSurfaceHigh,
    surfaceContainerHigh = ConsoleSurfaceHighest,
    surfaceContainerHighest = ConsoleSurfaceHighest,
    outline = ConsoleBorder,
    outlineVariant = ConsoleBorder.copy(alpha = 0.35f),
    error = CrimsonVideo,
    onError = TextPrimary
)

// Expressive squircle & pill shape scale
val ParkPlayShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

// Reusable M3 Expressive grouped-list corner shape helper
fun expressiveGroupShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

// Reusable M3 Expressive spring physics
fun <T> expressiveSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow
)

fun expressiveOffsetSpring() = spring<IntOffset>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow
)

@Composable
fun ParkPlayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CockpitDarkColorScheme,
        typography = ParkPlayTypography,
        shapes = ParkPlayShapes,
        content = content
    )
}
