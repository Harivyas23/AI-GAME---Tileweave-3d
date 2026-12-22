package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TimberlineColorScheme = darkColorScheme(
    primary = SignalEmber,
    onPrimary = PineObsidian,
    primaryContainer = SignalEmberContainer,
    onPrimaryContainer = SignalEmber,
    secondary = GlacierCyan,
    onSecondary = PineObsidian,
    secondaryContainer = GlacierCyanDark,
    onSecondaryContainer = GlacierCyan,
    tertiary = MeadowSage,
    onTertiary = PineObsidian,
    tertiaryContainer = MeadowSageDark,
    onTertiaryContainer = MeadowSage,
    error = CrimsonFlare,
    onError = ParchmentSand,
    errorContainer = CrimsonFlareContainer,
    onErrorContainer = CrimsonFlare,
    background = PineObsidian,
    onBackground = ParchmentSand,
    surface = SpruceSlate,
    onSurface = ParchmentSand,
    surfaceVariant = LichenMist,
    onSurfaceVariant = FogPewter,
    surfaceContainerLowest = PineObsidian,
    surfaceContainerLow = SpruceSlate,
    surfaceContainer = LichenMist,
    surfaceContainerHigh = MossElevated,
    outline = BarkBorder,
    outlineVariant = LichenMist
)

val TimberlineShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TimberlineTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TimberlineColorScheme,
        typography = AppTypography,
        shapes = TimberlineShapes,
        content = content
    )
}
