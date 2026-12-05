package org.futo.inputmethod.latin.uix.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import org.futo.inputmethod.latin.uix.FlickClipDrawable
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.VisualStyleDescriptor
import org.futo.inputmethod.v2keyboard.Direction
import org.futo.inputmethod.v2keyboard.KeyVisualStyle

/*
 * Turns a KeyboardSkin into FUTO key visual styles. Ported from Expressive Keyboard (MIT),
 * EK:KeyPalette.kt (buildKeyPalette, keyColors) and EK:Skins.kt (styleFor).
 */

/**
 * The Material 3 Expressive skin derived from any theme's colors: letters press to primary, functional
 * keys sit on secondaryContainer, Shift-on is primary and the action key is primary.
 * Without key borders, letters and functional keys have no plate (accent keys keep theirs).
 */
fun expressiveSkin(scheme: KeyboardColorScheme, keyBorders: Boolean): KeyboardSkin {
    val transparent = Color.Transparent.toArgb()
    val primary = scheme.primary.toArgb()
    val onPrimary = scheme.onPrimary.toArgb()

    val letter = if (keyBorders) scheme.keyboardContainer.toArgb() else transparent
    val onLetter = if (keyBorders) scheme.onKeyboardContainer.toArgb() else scheme.onBackground.toArgb()
    val func = if (keyBorders) scheme.secondaryContainer.toArgb() else transparent
    val onFunc = if (keyBorders) scheme.onSecondaryContainer.toArgb() else scheme.onBackground.toArgb()

    val base = KeyLook(
        fill = SkinFill.Solid(letter),
        pressedFill = SkinFill.Solid(primary),
        text = onLetter,
        pressedText = onPrimary,
        fractions = ExpressiveShapeFractions.Letter,
        maxRestRadiusDp = 16f,
    )
    return KeyboardSkin(
        letter = base,
        functional = base.copy(
            fill = SkinFill.Solid(func), text = onFunc,
            fractions = ExpressiveShapeFractions.Functional, maxRestRadiusDp = null
        ),
        space = base.copy(
            fill = SkinFill.Solid(if (keyBorders) func else scheme.keyboardContainerPressed.toArgb()),
            pressedFill = SkinFill.Solid(scheme.primaryContainer.toArgb()),
            text = onFunc, pressedText = scheme.onPrimaryContainer.toArgb(),
            fractions = ExpressiveShapeFractions.Spacebar, maxRestRadiusDp = null
        ),
        action = base.copy(
            fill = SkinFill.Solid(primary),
            pressedFill = SkinFill.Solid(lerp(scheme.primary, scheme.onPrimary, 0.18f).toArgb()),
            text = onPrimary, pressedText = onPrimary,
            fractions = ExpressiveShapeFractions.Action, maxRestRadiusDp = null
        ),
        stickyOn = base.copy(
            fill = SkinFill.Solid(primary),
            pressedFill = SkinFill.Solid(scheme.primaryContainer.toArgb()),
            text = onPrimary, pressedText = scheme.onPrimaryContainer.toArgb()
        ),
        shiftText = null,
        popup = PopupLook(
            radiusDp = null,
            background = scheme.primaryContainer.toArgb(),
            text = scheme.onPrimaryContainer.toArgb(),
            pressedBackground = primary,
            pressedText = onPrimary
        ),
    )
}

/** FUTO visual styles for a skin. Missing colors fall back to the scheme's palette roles. */
fun skinStyles(
    skin: KeyboardSkin,
    scheme: KeyboardColorScheme,
    density: Float,
    roundness: Float,
    /** Opacity of letter, functional and space keys; accent keys stay opaque, as in Expressive. */
    keyOpacity: Float = 1f,
): Map<KeyVisualStyle, VisualStyleDescriptor> {
    val onKey = scheme.onKeyboardContainer.toArgb()
    val primary = scheme.primary.toArgb()
    val onPrimary = scheme.onPrimary.toArgb()

    fun style(look: KeyLook, defaultText: Int, defaultPressedText: Int, textOverride: Int? = null, accent: Boolean = false): VisualStyleDescriptor {
        val drawable = ExpressiveKeyDrawable(look, density, roundness, opacity = if (accent) 1f else keyOpacity)
        val pressedDrawable = drawable.pinned(1f)
        val fg = textOverride ?: look.text ?: defaultText
        val flick = Color(fg).let { it.copy(alpha = it.alpha * 0.92f) }.toArgb()
        val flickInner = ExpressiveKeyDrawable(
            look.copy(material = SkinMaterial.Solid, fill = SkinFill.Solid(flick), pressedFill = null, glass = null,
                border = null, glow = null, shadowDp = 0f),
            density, roundness
        )
        return VisualStyleDescriptor(
            backgroundDrawable = drawable,
            foregroundColor = fg,
            // Same instance: KeyboardView animates the press via ExpressiveKeyDrawable.progress
            backgroundDrawablePressed = drawable,
            foregroundColorPressed = look.pressedText ?: defaultPressedText,
            backgroundDrawableFlicking = buildMap {
                Direction.entries.forEach { put(it, FlickClipDrawable(pressedDrawable, flickInner, it)) }
                put(null, pressedDrawable)
            }
        )
    }

    val action = skin.action
    val stickyOn = skin.stickyOn ?: skin.letter.copy(
        fill = action.fill ?: SkinFill.Solid(primary),
        pressedFill = action.pressedFill,
        text = action.text ?: onPrimary,
        pressedText = action.pressedText ?: onPrimary,
    )

    val popupPressed = skin.popup.pressedBackground ?: primary
    val popupPressedLook = KeyLook(
        fill = SkinFill.Solid(popupPressed),
        radiusDp = skin.popup.radiusDp,
        fractions = ExpressiveShapeFractions.Popup,
        maxRestRadiusDp = 16f,
    )

    return mapOf(
        KeyVisualStyle.Normal to style(skin.letter, onKey, onPrimary),
        KeyVisualStyle.Functional to style(skin.functional, onKey, onPrimary),
        KeyVisualStyle.StickyOff to style(skin.functional, onKey, onPrimary, textOverride = skin.shiftText),
        KeyVisualStyle.StickyOn to style(stickyOn, onPrimary, onPrimary, accent = true),
        KeyVisualStyle.Action to style(action, onPrimary, onPrimary, accent = true),
        KeyVisualStyle.Spacebar to style(skin.space, onKey, onKey),
        KeyVisualStyle.NoBackground to style(
            skin.letter.copy(material = SkinMaterial.None, fill = null, border = null, glow = null, shadowDp = 0f, glass = null),
            scheme.onBackground.toArgb(), onPrimary
        ),
        KeyVisualStyle.MoreKey to VisualStyleDescriptor(
            backgroundDrawable = null,
            foregroundColor = skin.popup.text ?: onKey,
            backgroundDrawablePressed = ExpressiveKeyDrawable(popupPressedLook, density, roundness, fixedProgress = 0f),
            foregroundColorPressed = skin.popup.pressedText ?: onPrimary,
        ),
    )
}

/** Background of key previews and long-press menus for a skin. */
fun skinPopupDrawable(skin: KeyboardSkin, scheme: KeyboardColorScheme, density: Float, roundness: Float) =
    ExpressiveKeyDrawable(
        KeyLook(
            fill = SkinFill.Solid(skin.popup.background ?: scheme.keyboardPress.toArgb()),
            radiusDp = skin.popup.radiusDp,
            fractions = ExpressiveShapeFractions.Popup,
            maxRestRadiusDp = 20f,
        ),
        density, roundness, fixedProgress = 0f
    )
