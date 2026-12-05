package org.futo.inputmethod.latin.uix.theme

/*
 * The user's own theme color: a whole Material 3 color scheme built from one "seed" color, used by the
 * Material You themes in place of the wallpaper colors.
 *
 * Ported from Expressive Keyboard (MIT), EK:Theme.kt (seedColorScheme) and EK:SettingsComponents.kt (SWATCHES).
 */

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.datastore.preferences.core.intPreferencesKey
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.theme.presets.DynamicDarkTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicLightTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicSystemTheme
import org.futo.inputmethod.latin.uix.theme.presets.ExpressiveDesign
import org.futo.inputmethod.latin.uix.theme.presets.MaterialDesign
import org.futo.inputmethod.latin.uix.wrapDarkColorScheme
import org.futo.inputmethod.latin.uix.wrapLightColorScheme

/** ARGB of the user's color; 0 means automatic (the theme's own colors). */
val ThemeSeedColorSetting = SettingsKey(intPreferencesKey("themeSeedColor"), 0)

val ThemeColorSwatches: List<Int> = listOf(
    0xFF6750A4, 0xFF8E4EC6, 0xFFB5338A, 0xFFD32F5B, 0xFFE5484D, 0xFFF76B15,
    0xFFFFA000, 0xFFE2B714, 0xFF8BC34A, 0xFF30A46C, 0xFF12A594, 0xFF00A2C7,
    0xFF0090FF, 0xFF3E63DD, 0xFF5B5BD6, 0xFF795548, 0xFF607D8B, 0xFF1C1B1F,
).map { it.toInt() }

/** Whether the theme takes its colors from the user's color. The other themes have fixed palettes. */
fun themeUsesSeedColor(themeKey: String): Boolean = themeKey in listOf(
    ExpressiveDesign.key, MaterialDesign.key,
    DynamicSystemTheme.key, DynamicDarkTheme.key, DynamicLightTheme.key,
)

/** The scheme for the user's color, or null when they haven't chosen one. */
fun Context.seedKeyboardScheme(light: Boolean): KeyboardColorScheme? {
    val seed = getSettingBlocking(ThemeSeedColorSetting)
    if (seed == 0) return null

    val scheme = seedColorScheme(Color(seed), dark = !light)
    return if (light) wrapLightColorScheme(scheme) else wrapDarkColorScheme(scheme)
}

/** A tone like in Material's tonal palettes: fixed hue, varying lightness. */
private fun tone(h: Float, s: Float, l: Float): Color =
    Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

/** Material 3 scheme from one color. Only its hue and saturation are used: light or dark mode sets lightness. */
fun seedColorScheme(seed: Color, dark: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    val h = hsl[0]
    // A grey seed stays grey; other colors are kept lively enough to tell apart
    val grey = hsl[1] < 0.08f
    val s = if (grey) 0f else hsl[1].coerceIn(0.25f, 0.9f)
    val th = h + 60f
    val n = if (grey) 0f else 0.10f
    return if (!dark) lightColorScheme(
        primary = tone(h, s, 0.40f), onPrimary = Color.White,
        primaryContainer = tone(h, s * 0.95f, 0.88f), onPrimaryContainer = tone(h, s, 0.12f),
        inversePrimary = tone(h, s, 0.80f),
        secondary = tone(h, s * 0.3f, 0.40f), onSecondary = Color.White,
        secondaryContainer = tone(h, s * 0.45f, 0.88f), onSecondaryContainer = tone(h, s * 0.4f, 0.12f),
        tertiary = tone(th, s * 0.55f, 0.40f), onTertiary = Color.White,
        tertiaryContainer = tone(th, s * 0.6f, 0.88f), onTertiaryContainer = tone(th, s * 0.6f, 0.12f),
        background = tone(h, n, 0.975f), onBackground = tone(h, n, 0.11f),
        surface = tone(h, n, 0.975f), onSurface = tone(h, n, 0.11f),
        surfaceVariant = tone(h, n * 1.6f, 0.90f), onSurfaceVariant = tone(h, n * 1.6f, 0.30f),
        surfaceTint = tone(h, s, 0.40f),
        inverseSurface = tone(h, n, 0.19f), inverseOnSurface = tone(h, n, 0.95f),
        outline = tone(h, n, 0.50f), outlineVariant = tone(h, n, 0.80f),
        surfaceBright = tone(h, n, 0.985f), surfaceDim = tone(h, n, 0.86f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = tone(h, n * 1.4f, 0.955f),
        surfaceContainer = tone(h, n * 1.6f, 0.935f), surfaceContainerHigh = tone(h, n * 1.6f, 0.915f),
        surfaceContainerHighest = tone(h, n * 1.6f, 0.895f)
    ) else darkColorScheme(
        primary = tone(h, s * 0.85f, 0.80f), onPrimary = tone(h, s, 0.20f),
        primaryContainer = tone(h, s * 0.8f, 0.30f), onPrimaryContainer = tone(h, s * 0.9f, 0.90f),
        inversePrimary = tone(h, s, 0.40f),
        secondary = tone(h, s * 0.3f, 0.80f), onSecondary = tone(h, s * 0.3f, 0.20f),
        secondaryContainer = tone(h, s * 0.3f, 0.28f), onSecondaryContainer = tone(h, s * 0.35f, 0.90f),
        tertiary = tone(th, s * 0.5f, 0.80f), onTertiary = tone(th, s * 0.5f, 0.20f),
        tertiaryContainer = tone(th, s * 0.45f, 0.30f), onTertiaryContainer = tone(th, s * 0.5f, 0.90f),
        background = tone(h, n, 0.065f), onBackground = tone(h, n, 0.90f),
        surface = tone(h, n, 0.065f), onSurface = tone(h, n, 0.90f),
        surfaceVariant = tone(h, n * 1.5f, 0.28f), onSurfaceVariant = tone(h, n * 1.5f, 0.80f),
        surfaceTint = tone(h, s * 0.85f, 0.80f),
        inverseSurface = tone(h, n, 0.90f), inverseOnSurface = tone(h, n, 0.19f),
        outline = tone(h, n, 0.58f), outlineVariant = tone(h, n, 0.30f),
        surfaceBright = tone(h, n, 0.235f), surfaceDim = tone(h, n, 0.065f),
        surfaceContainerLowest = tone(h, n, 0.04f), surfaceContainerLow = tone(h, n * 1.3f, 0.10f),
        surfaceContainer = tone(h, n * 1.4f, 0.12f), surfaceContainerHigh = tone(h, n * 1.4f, 0.165f),
        surfaceContainerHighest = tone(h, n * 1.4f, 0.21f)
    )
}
