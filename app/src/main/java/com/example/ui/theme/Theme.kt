package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BrandCrimson,
    onPrimary = PureWhite,
    primaryContainer = BrandCrimsonContainer,
    onPrimaryContainer = BrandCrimsonOnContainer,
    secondary = InkSlate,
    onSecondary = PureWhite,
    secondaryContainer = SoftStone,
    onSecondaryContainer = InkSlate,
    background = PaperCanvas,
    onBackground = InkSlate,
    surface = PureWhite,
    onSurface = InkSlate,
    surfaceVariant = SoftStone,
    onSurfaceVariant = InkMuted,
    outline = HairlineLight,
    outlineVariant = HairlineLight,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ColorErrorTextLight
)

private val ColorErrorTextLight get() = androidx.compose.ui.graphics.Color(0xFF991B1B)
private val ColorErrorTextDark get() = androidx.compose.ui.graphics.Color(0xFFFCA5A5)

private val DarkColorScheme = darkColorScheme(
    primary = CoralPrimaryDark,
    onPrimary = PureWhite,
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = CoralOnContainerDark,
    secondary = OffWhiteText,
    onSecondary = ObsidianBg,
    secondaryContainer = GraphiteVariant,
    onSecondaryContainer = OffWhiteText,
    background = ObsidianBg,
    onBackground = OffWhiteText,
    surface = CharcoalSurface,
    onSurface = OffWhiteText,
    surfaceVariant = GraphiteVariant,
    onSurfaceVariant = MutedTextDark,
    outline = HairlineDark,
    outlineVariant = HairlineDark,
    error = CoralPrimaryDark,
    onError = PureWhite,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ColorErrorTextDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArabicPdfToolsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
