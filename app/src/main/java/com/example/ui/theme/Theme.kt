package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val WooLightColorScheme = lightColorScheme(
    primary = PlumPrimary,
    onPrimary = Color.White,
    primaryContainer = PlumPrimaryContainer,
    onPrimaryContainer = OnPlumPrimaryContainer,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintSecondaryContainer,
    onSecondaryContainer = OnMintSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = OnAmberTertiaryContainer,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = OnCrimsonErrorContainer,
    background = SurfaceBgLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceCardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF9FC),
    surfaceContainer = SurfaceVariantLight,
    surfaceContainerHigh = Color(0xFFEAE4F3),
    surfaceContainerHighest = Color(0xFFE2DAF0),
)

private val WooDarkColorScheme = darkColorScheme(
    primary = PlumDarkPrimary,
    onPrimary = OnPlumDarkPrimary,
    primaryContainer = PlumDarkContainer,
    onPrimaryContainer = OnPlumDarkContainer,
    secondary = MintDarkSecondary,
    onSecondary = OnMintDarkSecondary,
    secondaryContainer = MintDarkContainer,
    onSecondaryContainer = OnMintDarkContainer,
    tertiary = AmberDarkTertiary,
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = CrimsonDarkError,
    onError = Color(0xFF470808),
    errorContainer = CrimsonDarkContainer,
    onErrorContainer = Color(0xFFFEE2E2),
    background = SurfaceBgDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceCardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainerLowest = Color(0xFF0D0A14),
    surfaceContainerLow = Color(0xFF161220),
    surfaceContainer = SurfaceCardDark,
    surfaceContainerHigh = SurfaceVariantDark,
    surfaceContainerHighest = Color(0xFF2F2842),
)

val WooShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalWooIsDarkTheme = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun WooManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) WooDarkColorScheme else WooLightColorScheme
    androidx.compose.runtime.CompositionLocalProvider(
        LocalWooIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WooTypography,
            shapes = WooShapes,
        ) {
            androidx.compose.material3.ProvideTextStyle(
                value = androidx.compose.ui.text.TextStyle(fontFamily = VazirmatnFontFamily),
                content = content,
            )
        }
    }
}
