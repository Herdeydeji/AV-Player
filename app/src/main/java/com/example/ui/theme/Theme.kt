package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = PlatinumSilver,
    onPrimary = OnPlatinumSilver,
    primaryContainer = PlatinumContainer,
    onPrimaryContainer = OnPlatinumContainer,
    secondary = TitaniumSilver,
    onSecondary = OnTitaniumSilver,
    secondaryContainer = TitaniumContainer,
    onSecondaryContainer = OnTitaniumContainer,
    tertiary = SlateAccent,
    onTertiary = OnSlateAccent,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateContainer,
    background = ObsidianBlack,
    onBackground = AlabasterText,
    surface = ObsidianBlack,
    onSurface = AlabasterText,
    surfaceVariant = ObsidianHighest,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ObsidianHighest,
    outline = ObsidianHairline,
    outlineVariant = ObsidianHairline,
    error = StudioCrimson,
    onError = OnStudioCrimson,
    scrim = Color.Black
)

private val LightColorScheme = lightColorScheme(
    primary = GraphiteInk,
    onPrimary = Color.White,
    primaryContainer = GraphiteContainer,
    onPrimaryContainer = OnGraphiteContainer,
    secondary = CharcoalMutedInk,
    onSecondary = Color.White,
    secondaryContainer = PaperElevated,
    onSecondaryContainer = ObsidianInk,
    tertiary = CharcoalMutedInk,
    onTertiary = Color.White,
    tertiaryContainer = PaperCard,
    onTertiaryContainer = ObsidianInk,
    background = PaperBackground,
    onBackground = ObsidianInk,
    surface = PaperSurface,
    onSurface = ObsidianInk,
    surfaceVariant = PaperElevated,
    onSurfaceVariant = CharcoalMutedInk,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBackground,
    surfaceContainer = PaperCard,
    surfaceContainerHigh = PaperElevated,
    surfaceContainerHighest = PaperHighest,
    outline = PaperHairline,
    outlineVariant = PaperHairline,
    error = StudioCrimson,
    onError = Color.White,
    scrim = Color.Black
)

@Composable
fun AudityTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
