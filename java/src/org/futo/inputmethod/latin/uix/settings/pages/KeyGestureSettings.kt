package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import org.futo.inputmethod.latin.KeyGestures
import org.futo.inputmethod.latin.LanguageKeyHoldActionSetting
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.SpaceCursorSpeedSetting
import org.futo.inputmethod.latin.SpaceHoldActionSetting
import org.futo.inputmethod.latin.SpaceLineSpeedSetting
import org.futo.inputmethod.latin.SpaceVerticalSwipeSetting
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.AllActionsMap
import org.futo.inputmethod.latin.uix.settings.DropDownPickerSettingItem
import org.futo.inputmethod.latin.uix.settings.SettingSlider
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useSharedPrefsInt
import java.util.Locale
import kotlin.math.roundToInt

private const val HOLD_CURSOR = "cursor"
private const val HOLD_LANGUAGE = "language"

@Composable
private fun holdOptionName(option: String): String = when (option) {
    "" -> stringResource(R.string.language_key_hold_same_as_space)
    HOLD_CURSOR -> stringResource(R.string.morekey_settings_spacebar_hold_shortcut_cursor)
    HOLD_LANGUAGE -> stringResource(R.string.morekey_settings_spacebar_hold_shortcut_language)
    KeyGestures.HOLD_PICKER -> stringResource(R.string.language_key_hold_picker)
    KeyGestures.HOLD_NOTHING -> stringResource(R.string.hold_action_nothing)
    else -> AllActionsMap[option]?.let { stringResource(it.name) } ?: option
}

@Composable
private fun HoldDropDown(
    label: String,
    options: List<String>,
    selection: String,
    onSet: (String) -> Unit
) {
    // The picker needs names that don't call composables
    val names = options.associateWith { holdOptionName(it) }
    DropDownPickerSettingItem(
        label = label,
        options = options,
        selection = selection,
        onSet = onSet,
        getDisplayName = { names[it] ?: "?" },
    )
}

/** Holding the space bar: FUTO's cursor and language choices, extended with actions. */
@Composable
fun SpaceHoldSetting() {
    val mode = useSharedPrefsInt(
        key = Settings.PREF_SPACEBAR_HOLD_MODE,
        default = remember { Settings.getInstance().current.mSpacebarHoldMode }
    )
    val action = useDataStore(SpaceHoldActionSetting)

    val selection = action.value.ifEmpty {
        if (mode.value == Settings.SPACEBAR_MODE_CURSOR) HOLD_CURSOR else HOLD_LANGUAGE
    }

    HoldDropDown(
        label = stringResource(R.string.morekey_settings_spacebar_hold_shortcut),
        options = listOf(HOLD_CURSOR, HOLD_LANGUAGE) +
                KeyGestures.HoldActionIds + KeyGestures.HOLD_NOTHING,
        selection = selection,
        onSet = {
            when (it) {
                HOLD_CURSOR, HOLD_LANGUAGE -> {
                    mode.setValue(
                        if (it == HOLD_CURSOR) Settings.SPACEBAR_MODE_CURSOR
                        else Settings.SPACEBAR_MODE_LANGUAGE
                    )
                    action.setValue("")
                }

                else -> action.setValue(it)
            }
        }
    )
}

@Composable
fun LanguageKeyHoldSetting() {
    val action = useDataStore(LanguageKeyHoldActionSetting)
    HoldDropDown(
        label = stringResource(R.string.language_key_hold_title),
        options = listOf("", KeyGestures.HOLD_PICKER) +
                KeyGestures.HoldActionIds + KeyGestures.HOLD_NOTHING,
        selection = action.value,
        onSet = { action.setValue(it) }
    )
}

@Composable
fun SpaceVerticalSwipeDropDown() {
    val setting = useDataStore(SpaceVerticalSwipeSetting)
    val modes = mapOf(
        Settings.SPACEBAR_MODE_OFF to stringResource(R.string.morekey_settings_spacebar_swipe_shortcut_off),
        Settings.SPACEBAR_MODE_CURSOR to stringResource(R.string.morekey_settings_spacebar_swipe_shortcut_cursor),
        Settings.SPACEBAR_MODE_LANGUAGE to stringResource(R.string.morekey_settings_spacebar_swipe_shortcut_language),
    )
    DropDownPickerSettingItem(
        label = stringResource(R.string.space_vertical_swipe_title),
        options = modes.keys.toList(),
        selection = setting.value,
        onSet = { setting.setValue(it) },
        getDisplayName = { modes[it] ?: "?" },
    )
}

@Composable
private fun SpeedSlider(title: String, setting: SettingsKey<Float>) {
    SettingSlider(
        title = title,
        setting = setting,
        range = 0.25f..4.0f,
        // Steps of 0.05
        transform = { (it * 20).roundToInt() / 20f },
        indicator = { String.format(Locale.US, "%.2f×", it) },
        power = 2.0f
    )
}

@Composable
fun SpaceCursorSpeedSlider() {
    SpeedSlider(stringResource(R.string.space_cursor_speed_title), SpaceCursorSpeedSetting)
}

@Composable
fun SpaceLineSpeedSlider() {
    SpeedSlider(stringResource(R.string.space_line_speed_title), SpaceLineSpeedSetting)
}
