package com.kurumi.hentai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kurumi.hentai.core.preferences.ThemeMode

private val HentaiDarkScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = AccentMuted,
    onPrimaryContainer = Accent,
    secondary = Violet,
    onSecondary = Ink,
    secondaryContainer = VioletMuted,
    onSecondaryContainer = Violet,
    tertiary = Peach,
    onTertiary = Ink,
    tertiaryContainer = PeachMuted,
    onTertiaryContainer = Peach,
    background = Ink,
    onBackground = TextPrimary,
    surface = Ink,
    onSurface = TextPrimary,
    surfaceVariant = LayerElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Layer,
    surfaceContainer = Layer,
    surfaceContainerHigh = LayerElevated,
    surfaceContainerHighest = LayerHigh,
    outline = OutlineColor,
    outlineVariant = HairlineColor,
    error = ColorError,
    onError = Ink,
    scrim = Ink,
)

private val HentaiLightScheme = lightColorScheme(
    primary = AccentDeep,
    onPrimary = PaperLayer,
    primaryContainer = AccentWash,
    onPrimaryContainer = AccentDeep,
    secondary = VioletDeep,
    onSecondary = PaperLayer,
    secondaryContainer = VioletWash,
    onSecondaryContainer = VioletDeep,
    tertiary = PeachDeep,
    onTertiary = PaperLayer,
    tertiaryContainer = PeachWash,
    onTertiaryContainer = PeachDeep,
    background = Paper,
    onBackground = InkText,
    surface = Paper,
    onSurface = InkText,
    surfaceVariant = PaperElevated,
    onSurfaceVariant = InkTextMuted,
    surfaceContainerLowest = PaperLayer,
    surfaceContainerLow = PaperElevated,
    surfaceContainer = PaperElevated,
    surfaceContainerHigh = PaperHigh,
    surfaceContainerHighest = PaperHigh,
    outline = LightOutline,
    outlineVariant = LightHairline,
    error = LightError,
    onError = PaperLayer,
    scrim = InkText,
)

/** True when the selected mode resolves to the dark scheme. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * App theme. Video thumbnails carry most of the colour, so both schemes stay quiet; the
 * player forces dark regardless of the user's choice.
 */
@Composable
fun HentaiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (themeMode.isDark()) HentaiDarkScheme else HentaiLightScheme,
        typography = HentaiTypography,
        shapes = HentaiShapes,
        content = content,
    )
}
