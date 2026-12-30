package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaViolet,
    onPrimary = NovaInk,
    primaryContainer = NovaVioletDeep,
    onPrimaryContainer = NovaTextPrimary,
    secondary = NovaPink,
    onSecondary = NovaInk,
    secondaryContainer = NovaSurfaceHighest,
    onSecondaryContainer = NovaTextPrimary,
    tertiary = NovaSuccess,
    onTertiary = NovaInk,
    background = NovaInk,
    onBackground = NovaTextPrimary,
    surface = NovaSurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaSurfaceHigh,
    onSurfaceVariant = NovaTextMuted,
    surfaceContainerLowest = NovaInk,
    surfaceContainerLow = NovaSurface,
    surfaceContainer = NovaSurfaceHigh,
    surfaceContainerHigh = NovaSurfaceHighest,
    outline = NovaGlassBorder,
    outlineVariant = NovaViolet.copy(alpha = 0.14f),
    error = NovaError,
    onError = NovaInk
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NovaDownloaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaDarkColorScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
