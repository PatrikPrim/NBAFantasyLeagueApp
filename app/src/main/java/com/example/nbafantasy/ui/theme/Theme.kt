package com.example.nbafantasy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/*
 * Colors follow the NBA logo: blue for primary actions and the app bar, red as the accent
 * (power-ups, highlights), white surfaces. Roles used across the app:
 *   primary   - buttons, selected tabs, points chips (primaryContainer)
 *   secondary - neutral steel blue: player chips, avatars, pending status
 *   tertiary  - NBA red: power-ups, the swap banner, the "New offer" button
 */

private val LightColorScheme = lightColorScheme(
    primary = NbaBlue,
    onPrimary = NbaWhite,
    primaryContainer = BlueContainerLight,
    onPrimaryContainer = OnBlueContainerLight,
    inversePrimary = BlueDark,
    secondary = SteelLight,
    onSecondary = NbaWhite,
    secondaryContainer = SteelContainerLight,
    onSecondaryContainer = OnSteelContainerLight,
    tertiary = NbaRed,
    onTertiary = NbaWhite,
    tertiaryContainer = RedContainerLight,
    onTertiaryContainer = OnRedContainerLight,
    background = NbaWhite,
    onBackground = OnSurfaceLight,
    surface = NbaWhite,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = NbaBlue,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = NbaWhite,
    surfaceContainerLow = ContainerLowLight,
    surfaceContainer = ContainerLight,
    surfaceContainerHigh = ContainerHighLight,
    surfaceContainerHighest = ContainerHighestLight
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueDark,
    onPrimary = OnBlueDark,
    primaryContainer = NbaBlue,
    onPrimaryContainer = OnBlueContainerDark,
    inversePrimary = NbaBlue,
    secondary = SteelDark,
    onSecondary = OnSteelDark,
    secondaryContainer = SteelContainerDark,
    onSecondaryContainer = OnSteelContainerDark,
    tertiary = RedDark,
    onTertiary = OnRedDark,
    tertiaryContainer = RedContainerDark,
    onTertiaryContainer = OnRedContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = BackgroundDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = BlueDark,
    outline = OutlineDark,
    outlineVariant = SurfaceVariantDark,
    surfaceContainerLowest = ContainerLowestDark,
    surfaceContainerLow = ContainerLowDark,
    surfaceContainer = ContainerDark,
    surfaceContainerHigh = ContainerHighDark,
    surfaceContainerHighest = ContainerHighestDark
)

/**
 * The app always uses its NBA colors; Android 12+ wallpaper-based dynamic color is not used,
 * since it would replace the brand colors.
 */
@Composable
fun NBAFantasyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}

/** NBA-blue app bar with white content, used by the main screens' top bars. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun nbaTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = NbaBlue,
    titleContentColor = NbaWhite,
    navigationIconContentColor = NbaWhite,
    actionIconContentColor = NbaWhite
)
