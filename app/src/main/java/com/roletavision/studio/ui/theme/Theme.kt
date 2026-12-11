package com.roletavision.studio.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RoletaVisionColorScheme = darkColorScheme(
    primary = PlayerBlueBright,
    onPrimary = ObsidianBg,
    primaryContainer = PlayerBlueBg,
    onPrimaryContainer = SlateText,
    secondary = TieGoldBright,
    onSecondary = ObsidianBg,
    secondaryContainer = TieGoldBg,
    onSecondaryContainer = SlateText,
    tertiary = EmeraldWin,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldWinBg,
    onTertiaryContainer = SlateText,
    error = BankerRedBright,
    onError = ObsidianBg,
    errorContainer = BankerRedBg,
    onErrorContainer = SlateText,
    background = ObsidianBg,
    onBackground = SlateText,
    surface = ObsidianCard,
    onSurface = SlateText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = SlateMuted,
    outline = BorderSlate,
    outlineVariant = BorderSubtle
)

private val RoletaVisionShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RoletaVisionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoletaVisionColorScheme,
        typography = RoletaVisionTypography,
        shapes = RoletaVisionShapes,
        content = content
    )
}
