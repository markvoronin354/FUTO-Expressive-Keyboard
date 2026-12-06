package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.futo.inputmethod.latin.PanelAnimationSetting
import org.futo.inputmethod.latin.PanelAnimationSpeedSetting
import org.futo.inputmethod.latin.PanelAnimations
import org.futo.inputmethod.latin.PopupStyleSetting
import org.futo.inputmethod.latin.PopupStyles
import org.futo.inputmethod.latin.PowerSaving
import org.futo.inputmethod.latin.PowerSavingSetting
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.settings.DropDownPickerSettingItem
import org.futo.inputmethod.latin.uix.settings.SettingSlider
import org.futo.inputmethod.latin.uix.settings.useDataStore
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun ChoiceSetting(label: String, setting: SettingsKey<String>, names: Map<String, String>) {
    val item = useDataStore(setting)
    DropDownPickerSettingItem(
        label = label,
        options = names.keys.toList(),
        selection = item.value,
        onSet = { item.setValue(it) },
        getDisplayName = { names[it] ?: "?" },
    )
}

@Composable
fun PopupStyleDropDown() = ChoiceSetting(
    stringResource(R.string.popup_style_setting),
    PopupStyleSetting,
    mapOf(
        PopupStyles.THEME to stringResource(R.string.popup_style_theme),
        PopupStyles.SHAPES to stringResource(R.string.popup_style_shapes),
        PopupStyles.CIRCLES to stringResource(R.string.popup_style_circles),
        PopupStyles.BOXES to stringResource(R.string.popup_style_boxes),
    )
)

@Composable
fun PanelAnimationDropDown() = ChoiceSetting(
    stringResource(R.string.panel_animation_setting),
    PanelAnimationSetting,
    mapOf(
        PanelAnimations.NONE to stringResource(R.string.panel_animation_none),
        PanelAnimations.CENTER to stringResource(R.string.panel_animation_center),
        PanelAnimations.SPLIT to stringResource(R.string.panel_animation_split),
        PanelAnimations.FLIP to stringResource(R.string.panel_animation_flip),
        PanelAnimations.WAVE to stringResource(R.string.panel_animation_wave),
        PanelAnimations.WAVE_ZOOM to stringResource(R.string.panel_animation_wave_zoom),
        PanelAnimations.CASCADE to stringResource(R.string.panel_animation_cascade),
        PanelAnimations.SWEEP to stringResource(R.string.panel_animation_sweep),
        PanelAnimations.ZOOM to stringResource(R.string.panel_animation_zoom),
        PanelAnimations.SLIDE to stringResource(R.string.panel_animation_slide),
        PanelAnimations.FADE to stringResource(R.string.panel_animation_fade),
    )
)

@Composable
fun PanelAnimationSpeedSlider() {
    SettingSlider(
        title = stringResource(R.string.panel_animation_speed_setting),
        setting = PanelAnimationSpeedSetting,
        range = 0.5f..2.0f,
        hardRange = 0.5f..2.0f,
        transform = { (it * 10).roundToInt() / 10f },
        indicator = { String.format(Locale.US, "%.1f×", it) },
    )
}

@Composable
fun PowerSavingDropDown() = ChoiceSetting(
    stringResource(R.string.power_saving_setting),
    PowerSavingSetting,
    mapOf(
        PowerSaving.OFF to stringResource(R.string.power_saving_off),
        PowerSaving.WITH_BATTERY_SAVER to stringResource(R.string.power_saving_system),
        PowerSaving.ALWAYS to stringResource(R.string.power_saving_always),
    )
)
