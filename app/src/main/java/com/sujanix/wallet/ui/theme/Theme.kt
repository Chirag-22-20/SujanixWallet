package com.sujanix.wallet.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SxColorScheme = lightColorScheme(
    primary = SxColors.Magenta,
    onPrimary = SxColors.Surface,
    primaryContainer = SxColors.MagentaTint,
    onPrimaryContainer = SxColors.Magenta,
    secondary = SxColors.Orange,
    onSecondary = SxColors.Ink,
    secondaryContainer = SxColors.OrangeTint,
    onSecondaryContainer = SxColors.OrangeText,
    background = SxColors.Surface,
    onBackground = SxColors.Ink,
    surface = SxColors.Surface,
    onSurface = SxColors.Ink,
    surfaceVariant = SxColors.Background,
    onSurfaceVariant = SxColors.TextSecondary,
    surfaceContainer = SxColors.Surface,
    surfaceContainerLow = SxColors.Surface,
    surfaceContainerHigh = SxColors.Surface,
    surfaceContainerHighest = SxColors.Background,
    surfaceContainerLowest = SxColors.Surface,
    outline = SxColors.Border,
    outlineVariant = SxColors.BorderSubtle,
    error = SxColors.Error,
    onError = SxColors.Surface,
    errorContainer = SxColors.ErrorTint,
)

private val SxShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * The agent app is designed as a light, high-contrast UI for outdoor field use,
 * so it always renders in the light scheme.
 */
@Composable
fun SujanixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SxColorScheme,
        typography = SxTypography,
        shapes = SxShapes,
        content = content,
    )
}
