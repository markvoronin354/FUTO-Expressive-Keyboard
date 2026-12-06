package org.futo.inputmethod.latin.uix.theme.serialization

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable
import org.futo.inputmethod.latin.uix.theme.BorderStyle
import org.futo.inputmethod.latin.uix.theme.KeyLook
import org.futo.inputmethod.latin.uix.theme.KeyboardSkin
import org.futo.inputmethod.latin.uix.theme.PopupLook
import org.futo.inputmethod.latin.uix.theme.SkinFill
import org.futo.inputmethod.latin.uix.theme.SkinMaterial

/*
 * The optional "skin" section of a custom theme file: how keys are drawn, with the same materials
 * as the built-in designs (see KeySkin.kt). Colors are written as in the rest of the file. A list of
 * several colors is a gradient. Numbers left at -1 keep the default. Example:
 * docs/skinned-theme-example/theme.txt
 */

@Suppress("PropertyName")
@Serializable
data class SerializedKeyLook(
    /** solid, outline, neumorph, bevel, glass or none */
    val material: String = "solid",
    val fill: List<String> = emptyList(),
    val pressed_fill: List<String> = emptyList(),
    /** Degrees: 0 = left to right, 90 = top to bottom */
    val gradient_angle: LFloat = 90.0f,
    val text: String? = null,
    val pressed_text: String? = null,
    val border: List<String> = emptyList(),
    val border_width: LFloat = -1.0f,
    /** solid, dots or dashed */
    val border_style: String = "solid",
    val glow: String? = null,
    val shadow: LFloat = -1.0f,
    val shadow_color: String? = null,
    val radius: LFloat = -1.0f,
    val pressed_radius: LFloat = -1.0f,
    val pill: Boolean = false,
    val press_scale: LFloat = 1.0f,
)

@Suppress("PropertyName")
@Serializable
data class SerializedPopupLook(
    val radius: LFloat = -1.0f,
    val background: String? = null,
    val text: String? = null,
    val pressed_background: String? = null,
    val pressed_text: String? = null,
)

@Suppress("PropertyName")
@Serializable
data class SerializedSkin(
    /** Behind the keys; ignored when the theme has a background image */
    val background: List<String> = emptyList(),
    val background_angle: LFloat = 90.0f,
    val letter: SerializedKeyLook = SerializedKeyLook(),
    /** These three look like [letter] when left out */
    val functional: SerializedKeyLook? = null,
    val space: SerializedKeyLook? = null,
    val action: SerializedKeyLook? = null,
    val popup: SerializedPopupLook = SerializedPopupLook(),
    val gesture_trail: String? = null,
    val plain_chips: Boolean = false,
) {
    /** Throws IllegalArgumentException on a color or name that can't be read. */
    fun toKeyboardSkin(color: (String) -> Color): KeyboardSkin {
        fun argb(value: String?): Int? = value?.let { color(it).toArgb() }

        fun fill(colors: List<String>, angle: Float): SkinFill? = when (colors.size) {
            0 -> null
            1 -> SkinFill.Solid(color(colors[0]).toArgb())
            else -> SkinFill.Gradient(colors.map { color(it).toArgb() }, angle)
        }

        fun Float.orUnset(): Float? = takeIf { it >= 0.0f }

        fun SerializedKeyLook.toLook() = KeyLook(
            material = requireNotNull(SkinMaterial.entries.find { it.name.equals(material, true) }) {
                "Unknown key material $material"
            },
            fill = fill(fill, gradient_angle),
            pressedFill = fill(pressed_fill, gradient_angle),
            text = argb(text),
            pressedText = argb(pressed_text),
            border = fill(border, gradient_angle),
            borderWidthDp = border_width.orUnset(),
            borderStyle = requireNotNull(BorderStyle.entries.find { it.name.equals(border_style, true) }) {
                "Unknown border style $border_style"
            },
            glow = argb(glow),
            shadowDp = shadow.orUnset(),
            shadowColor = argb(shadow_color),
            radiusDp = radius.orUnset(),
            pressedRadiusDp = pressed_radius.orUnset(),
            pill = pill,
            pressScale = press_scale,
        )

        val letterLook = letter.toLook()
        return KeyboardSkin(
            background = fill(background, background_angle),
            letter = letterLook,
            functional = functional?.toLook() ?: letterLook,
            space = space?.toLook() ?: letterLook,
            action = action?.toLook() ?: letterLook,
            popup = PopupLook(
                radiusDp = popup.radius.orUnset(),
                background = argb(popup.background),
                text = argb(popup.text),
                pressedBackground = argb(popup.pressed_background),
                pressedText = argb(popup.pressed_text),
            ),
            gestureTrail = argb(gesture_trail),
            plainChips = plain_chips,
        )
    }
}
