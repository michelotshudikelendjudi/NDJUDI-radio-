package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SentinelDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = OnSignalCyan,
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = SignalCyan,
    secondary = SignalEmerald,
    onSecondary = OnSignalEmerald,
    secondaryContainer = SignalEmeraldContainer,
    onSecondaryContainer = SignalEmerald,
    tertiary = SignalAmber,
    onTertiary = OnSignalAmber,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = SignalAmber,
    error = SignalCrimson,
    onError = OnSignalCrimson,
    errorContainer = SignalCrimsonContainer,
    onErrorContainer = SignalCrimson,
    background = SentinelVoid,
    onBackground = TextPrimary,
    surface = SentinelSurface,
    onSurface = TextPrimary,
    surfaceVariant = SentinelSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SentinelVoid,
    surfaceContainerLow = SentinelSurface,
    surfaceContainer = SentinelSurfaceVariant,
    surfaceContainerHigh = SentinelSurfaceElevated,
    surfaceContainerHighest = SentinelOutline,
    outline = SentinelOutline,
    outlineVariant = SentinelOutlineBright
)

val SentinelShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NdjudiSentinelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SentinelDarkColorScheme,
        typography = SentinelTypography,
        shapes = SentinelShapes,
        content = content
    )
}
