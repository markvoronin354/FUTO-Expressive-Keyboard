package org.futo.inputmethod.latin.uix.theme

/*
 * Key fonts: built-in families, the pixel font and a user-imported .ttf/.otf, plus label weight.
 * Ported from Expressive Keyboard (MIT), EK:FontRepository.kt.
 */

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSettingBlocking
import java.io.File

enum class KeyFont(@StringRes val title: Int) {
    /** Whatever the theme/design uses. */
    Theme(R.string.theme_settings_font_theme),
    System(R.string.theme_settings_font_system),
    Serif(R.string.theme_settings_font_serif),
    Monospace(R.string.theme_settings_font_monospace),
    Condensed(R.string.theme_settings_font_condensed),
    Pixel(R.string.theme_settings_font_pixel),
    Custom(R.string.theme_settings_font_custom),
}

val KeyFontSetting = SettingsKey(stringPreferencesKey("expressiveKeyFont"), KeyFont.Theme.name)
/** Bumped whenever a new custom font file is imported, so caches reload it. */
val KeyFontVersionSetting = SettingsKey(longPreferencesKey("expressiveKeyFontVersion"), 0L)
/** Label weight 100..900; 0 = the theme's weight. */
val KeyFontWeightSetting = SettingsKey(intPreferencesKey("expressiveKeyFontWeight"), 0)

fun keyFontOf(value: String) = KeyFont.entries.firstOrNull { it.name == value } ?: KeyFont.Theme

object KeyFonts {
    private const val CUSTOM_FONT_FILE = "expressive_key_font"

    private var customVersion = -1L
    private var custom: Typeface? = null
    private var pixel: Typeface? = null

    fun customFontFile(context: Context) = File(context.filesDir, CUSTOM_FONT_FILE)

    /** Pixelify Sans (OFL), used by the Pixel Blocks design and the "Pixel" choice. */
    fun pixel(context: Context): Typeface? {
        if (pixel == null) pixel = runCatching { ResourcesCompat.getFont(context, R.font.pixelify) }.getOrNull()
        return pixel
    }

    private fun custom(context: Context, version: Long): Typeface? {
        if (version != customVersion) {
            customVersion = version
            val f = customFontFile(context)
            custom = if (f.exists() && f.length() > 0L) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
        }
        return custom
    }

    /** The typeface for a font choice; null means "keep the theme's". */
    fun resolve(context: Context, font: KeyFont, version: Long): Typeface? = when (font) {
        KeyFont.Theme -> null
        KeyFont.System -> Typeface.DEFAULT
        KeyFont.Serif -> Typeface.SERIF
        KeyFont.Monospace -> Typeface.MONOSPACE
        KeyFont.Condensed -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        KeyFont.Pixel -> pixel(context)
        KeyFont.Custom -> custom(context, version)
    }

    /**
     * Copies a font picked by the user into app storage. Returns false if it isn't a readable font.
     * Call off the main thread.
     */
    fun importCustom(context: Context, uri: Uri): Boolean {
        val tmp = File(context.cacheDir, "$CUSTOM_FONT_FILE.tmp")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            } ?: return false
            // Rejects files that aren't fonts (createFromFile returns DEFAULT or throws on bad data)
            val tf = Typeface.createFromFile(tmp)
            if (tf == null || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && tf == Typeface.DEFAULT)) return false
            tmp.copyTo(customFontFile(context), overwrite = true)
            true
        }.getOrDefault(false).also { tmp.delete() }
    }
}

/** Applies the user's key font and label weight on top of a theme. */
fun KeyboardColorScheme.withUserFont(context: Context): KeyboardColorScheme {
    val font = keyFontOf(context.getSettingBlocking(KeyFontSetting))
    val weight = context.getSettingBlocking(KeyFontWeightSetting)
    val typeface = KeyFonts.resolve(context, font, context.getSettingBlocking(KeyFontVersionSetting))
    if (typeface == null && weight == 0) return this
    val advanced = extended.advancedThemeOptions
    return copy(
        extended = extended.copy(
            advancedThemeOptions = advanced.copy(
                font = typeface ?: advanced.font,
                textWeight = if (weight > 0) weight.toFloat() else advanced.textWeight,
            )
        )
    )
}
