package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NanceDarkColorScheme = darkColorScheme(
    primary = MetallicGold,
    onPrimary = MidnightBlack,
    primaryContainer = GoldContainer,
    onPrimaryContainer = OnGoldContainer,
    secondary = ElectricBlue,
    onSecondary = MidnightBlack,
    secondaryContainer = BlueContainer,
    onSecondaryContainer = OnBlueContainer,
    tertiary = EmeraldConnected,
    onTertiary = MidnightBlack,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldConnected,
    background = MidnightBlack,
    onBackground = IvoryText,
    surface = DeepCharcoal,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = SilverText,
    surfaceContainerLowest = MidnightBlack,
    surfaceContainerLow = DeepCharcoal,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ElevatedCharcoal,
    surfaceContainerHighest = Color(0xFF232E45),
    outline = GlassBorder,
    outlineVariant = SubtleDivider,
    error = CoralError,
    onError = MidnightBlack,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError,
)

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)

val NanceShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NanceGPTTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NanceDarkColorScheme,
        typography = NanceTypography,
        shapes = NanceShapes,
        content = content,
    )
}
