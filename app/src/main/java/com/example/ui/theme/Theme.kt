package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AaiyraDarkColorScheme = darkColorScheme(
    primary = AaiyraRose,
    onPrimary = ObsidianVoid,
    primaryContainer = ObsidianSurfaceHigh,
    onPrimaryContainer = VelvetWhite,
    secondary = AaiyraAmber,
    onSecondary = ObsidianVoid,
    secondaryContainer = ObsidianSurface,
    onSecondaryContainer = VelvetWhite,
    tertiary = AaiyraViolet,
    onTertiary = VelvetWhite,
    background = ObsidianVoid,
    onBackground = VelvetWhite,
    surface = ObsidianDeep,
    onSurface = VelvetWhite,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = VelvetMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianDeep,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.55f),
    error = StatusError,
    onError = ObsidianVoid,
)

private val AaiyraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun AaiyraTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AaiyraDarkColorScheme,
        typography = Typography,
        shapes = AaiyraShapes,
        content = content,
    )
}
