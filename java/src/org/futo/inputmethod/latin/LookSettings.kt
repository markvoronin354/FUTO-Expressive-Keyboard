package org.futo.inputmethod.latin

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.theme.AccentShapeSetting
import org.futo.inputmethod.latin.uix.theme.ExpressiveShapeDrawable
import org.futo.inputmethod.latin.uix.theme.accentShapeOf

/** How the long-press popup looks. Ported from Expressive Keyboard (MIT), EK:KeyView.kt */
object PopupStyles {
    const val THEME = "theme"
    const val SHAPES = "shapes"
    const val CIRCLES = "circles"
    const val BOXES = "boxes"
    val ALL = listOf(THEME, SHAPES, CIRCLES, BOXES)

    /**
     * The outline of one popup key, drawn as a mask. Null keeps the theme's single panel.
     */
    @JvmStatic
    fun mask(context: Context): Drawable? {
        val density = context.resources.displayMetrics.density
        return when (DataStoreHelper.getSetting(PopupStyleSetting)) {
            SHAPES -> ExpressiveShapeDrawable(
                accentShapeOf(DataStoreHelper.getSetting(AccentShapeSetting)), Color.WHITE
            )
            CIRCLES -> GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            BOXES -> GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(Color.WHITE)
            }
            else -> null
        }
    }
}

val PopupStyleSetting = SettingsKey(stringPreferencesKey("popup_style"), PopupStyles.THEME)

/** The transition between letters, symbols and panels. Ported from EK:Animations.kt */
object PanelAnimations {
    const val NONE = "none"
    const val CENTER = "center"
    const val SPLIT = "split"
    const val FLIP = "flip"
    const val WAVE = "wave"
    const val WAVE_ZOOM = "wave_zoom"
    const val CASCADE = "cascade"
    const val SWEEP = "sweep"
    const val ZOOM = "zoom"
    const val SLIDE = "slide"
    const val FADE = "fade"
}

val PanelAnimationSetting = SettingsKey(stringPreferencesKey("panel_animation"), PanelAnimations.NONE)
val PanelAnimationSpeedSetting = SettingsKey(floatPreferencesKey("panel_animation_speed"), 1.0f)

/**
 * Turns off animations and the swipe trail to save battery. Ported from Expressive Keyboard (MIT),
 * EK:Common.kt and EK:KeyboardSettings.kt
 */
object PowerSaving {
    const val OFF = "off"
    const val WITH_BATTERY_SAVER = "system"
    const val ALWAYS = "always"
    val ALL = listOf(OFF, WITH_BATTERY_SAVER, ALWAYS)

    /** Cached because it is read while drawing keys; updated each time the keyboard is shown. */
    @JvmStatic
    var isActive = false
        private set

    @JvmStatic
    fun update(context: Context) {
        isActive = when (DataStoreHelper.getSetting(PowerSavingSetting)) {
            ALWAYS -> true
            WITH_BATTERY_SAVER ->
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
            else -> false
        }
    }
}

val PowerSavingSetting = SettingsKey(stringPreferencesKey("power_saving"), PowerSaving.OFF)
