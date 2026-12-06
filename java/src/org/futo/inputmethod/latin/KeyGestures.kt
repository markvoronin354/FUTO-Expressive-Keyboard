package org.futo.inputmethod.latin

/*
 * Optional key gestures: hold Enter to send, space bar up/down swipe and cursor speed, and choosing
 * what holding the space bar or the language key does.
 * Ported from Expressive Keyboard (MIT), EK:KeyView.kt and EK:KeyboardService.kt.
 */

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.PreferenceUtils
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.ActionIdToInt

val HoldEnterToSendSetting = SettingsKey(booleanPreferencesKey("hold_enter_send"), false)

/** One of the Settings.SPACEBAR_MODE_ values: nothing, move the cursor by lines, or switch language. */
val SpaceVerticalSwipeSetting =
    SettingsKey(intPreferencesKey("space_vertical_swipe"), Settings.SPACEBAR_MODE_OFF)
val SpaceCursorSpeedSetting = SettingsKey(floatPreferencesKey("space_cursor_speed"), 1.0f)
val SpaceLineSpeedSetting = SettingsKey(floatPreferencesKey("space_line_speed"), 1.0f)

/** An action id, [KeyGestures.HOLD_PICKER], [KeyGestures.HOLD_NOTHING], or empty for FUTO's own behaviour. */
val SpaceHoldActionSetting = SettingsKey(stringPreferencesKey("space_hold_action"), "")
/**
 * Dragging across the letter keys moves the cursor. Only in effect while swipe typing is off; use
 * [KeyGestures.setSwipeMode], which keeps the two in step.
 */
val SwipeCursorSetting = SettingsKey(booleanPreferencesKey("swipe_moves_cursor"), false)
val LanguageKeyHoldActionSetting = SettingsKey(stringPreferencesKey("language_key_hold_action"), "")

object KeyGestures {
    /** What dragging across the letter keys does. */
    const val SWIPE_TYPES = "type"
    const val SWIPE_CURSOR = "cursor"
    const val SWIPE_NOTHING = "nothing"

    @JvmStatic
    fun swipeMovesCursor(): Boolean = DataStoreHelper.getSetting(SwipeCursorSetting)
            && !Settings.getInstance().current.mGestureInputEnabled

    /** Sets both the swipe typing switch and the cursor flag, so that they can't disagree. */
    suspend fun setSwipeMode(context: Context, mode: String) {
        // The preference first: the toolbar icon is redrawn when the flag changes
        PreferenceUtils.getDefaultSharedPreferences(context).edit()
            .putBoolean(Settings.PREF_GESTURE_INPUT, mode == SWIPE_TYPES)
            .apply()
        context.setSetting(SwipeCursorSetting, mode == SWIPE_CURSOR)
    }

    fun swipeTypingOn(context: Context): Boolean =
        PreferenceUtils.getDefaultSharedPreferences(context)
            .getBoolean(Settings.PREF_GESTURE_INPUT, true)

    const val HOLD_PICKER = "picker"
    const val HOLD_NOTHING = "none"

    /** The actions offered for a long press. */
    val HoldActionIds =
        listOf("emoji", "clipboard_history", "voice_input", "translate", "text_edit", "settings")

    @JvmStatic
    fun holdEnterSends(): Boolean = DataStoreHelper.getSetting(HoldEnterToSendSetting)

    @JvmStatic
    fun verticalSwipeMode(): Int = DataStoreHelper.getSetting(SpaceVerticalSwipeSetting)

    @JvmStatic
    fun cursorSpeed(): Float =
        DataStoreHelper.getSetting(SpaceCursorSpeedSetting).coerceIn(0.25f, 4.0f)

    @JvmStatic
    fun lineSpeed(): Float =
        DataStoreHelper.getSetting(SpaceLineSpeedSetting).coerceIn(0.25f, 4.0f)

    @JvmStatic
    fun holdActionFor(keyCode: Int): String = when (keyCode) {
        Constants.CODE_SPACE -> DataStoreHelper.getSetting(SpaceHoldActionSetting)
        // Left unset, the language key does what the space bar does
        Constants.CODE_LANGUAGE_SWITCH -> DataStoreHelper.getSetting(LanguageKeyHoldActionSetting)
            .ifEmpty { DataStoreHelper.getSetting(SpaceHoldActionSetting) }
        else -> ""
    }

    /** The key code that activates the action, or NOT_A_CODE for an unknown id. */
    @JvmStatic
    fun actionKeyCode(id: String): Int =
        ActionIdToInt[id]?.let { Constants.CODE_ACTION_0 + it } ?: Constants.NOT_A_CODE
}
