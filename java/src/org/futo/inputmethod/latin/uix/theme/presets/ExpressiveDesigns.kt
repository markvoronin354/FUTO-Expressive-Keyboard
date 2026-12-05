package org.futo.inputmethod.latin.uix.theme.presets

/*
 * Design presets ported from Expressive Keyboard (MIT): EK:Design.kt (DesignStyle) and the built-in skins
 * in EK:app/src/main/assets/plugins (material, liquid_glass, classic, neon, neumorph, samsung, nothing,
 * minecraft). Each design follows the system light/dark mode where the original has both variants.
 *
 * Not ported yet (see docs/EXPRESSIVE_PLAN.md): dot-matrix labels and text shadows, the pixel font,
 * per-design press effects other than scale, and the blurred backdrop behind Liquid Glass keys.
 */

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyBordersSetting
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.theme.AdvancedThemeOptions
import org.futo.inputmethod.latin.uix.theme.ExpressiveShapeFractions
import org.futo.inputmethod.latin.uix.theme.GlassLook
import org.futo.inputmethod.latin.uix.theme.KeyLook
import org.futo.inputmethod.latin.uix.theme.KeyboardSkin
import org.futo.inputmethod.latin.uix.theme.PatternKind
import org.futo.inputmethod.latin.uix.theme.PopupLook
import org.futo.inputmethod.latin.uix.theme.SkinBackgroundBrush
import org.futo.inputmethod.latin.uix.theme.SkinFill
import org.futo.inputmethod.latin.uix.theme.SkinMaterial
import org.futo.inputmethod.latin.uix.theme.SkinOrb
import org.futo.inputmethod.latin.uix.theme.ThemeOption
import org.futo.inputmethod.latin.uix.theme.expressiveSkin
import org.futo.inputmethod.latin.uix.theme.gradient
import org.futo.inputmethod.latin.uix.theme.seedKeyboardScheme
import org.futo.inputmethod.latin.uix.theme.solid
import org.futo.inputmethod.latin.uix.wrapDarkColorScheme
import org.futo.inputmethod.latin.uix.wrapLightColorScheme

private fun Context.isLightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO

private fun c(v: Long) = Color(v)
private fun i(v: Long) = v.toInt()

/** Readable text on an arbitrary background. */
private fun contentColorFor(bg: Color): Color = if (bg.luminance() > 0.42f) Color(0xFF1B1B1F) else Color(0xFFF5F5F7)

/** The flat palette every Expressive skin defines (EK `colors` block). */
private data class DesignColors(
    val background: Long, val key: Long, val keyText: Long,
    val func: Long, val funcText: Long, val accent: Long, val accentText: Long,
)

/** Builds a FUTO color scheme for a skinned design: palette roles from [p], keys drawn by [skin]. */
private fun skinnedScheme(
    light: Boolean,
    p: DesignColors,
    skin: KeyboardSkin,
    density: Float,
    background: SkinFill? = null,
    orbs: List<SkinOrb> = emptyList(),
    textWeight: Float? = null,
    textScale: Float = 1f,
    font: android.graphics.Typeface? = null,
): KeyboardColorScheme {
    val bg = c(p.background)
    val key = c(p.key)
    val keyText = c(p.keyText)
    val func = c(p.func)
    val funcText = c(p.funcText)
    val accent = c(p.accent)
    val accentText = c(p.accentText)
    val accentSoft = lerp(accent, bg, 0.62f)

    val base = if (light) lightColorScheme(
            primary = accent, onPrimary = accentText,
            primaryContainer = accentSoft, onPrimaryContainer = contentColorFor(accentSoft),
            inversePrimary = accentSoft,
            secondary = funcText, onSecondary = func,
            secondaryContainer = func, onSecondaryContainer = funcText,
            tertiary = accent, onTertiary = accentText,
            background = bg, onBackground = keyText,
            surface = bg, onSurface = keyText,
            surfaceVariant = func, onSurfaceVariant = funcText,
            outline = keyText.copy(alpha = 0.45f), outlineVariant = keyText.copy(alpha = 0.16f),
            surfaceContainerLowest = key, surfaceContainerLow = lerp(bg, key, 0.5f),
            surfaceContainer = bg, surfaceContainerHigh = lerp(bg, key, 0.35f), surfaceContainerHighest = func,
            surfaceBright = key, surfaceDim = bg,
        ) else darkColorScheme(
            primary = accent, onPrimary = accentText,
            primaryContainer = accentSoft, onPrimaryContainer = contentColorFor(accentSoft),
            inversePrimary = accentSoft,
            secondary = funcText, onSecondary = func,
            secondaryContainer = func, onSecondaryContainer = funcText,
            tertiary = accent, onTertiary = accentText,
            background = bg, onBackground = keyText,
            surface = bg, onSurface = keyText,
            surfaceVariant = func, onSurfaceVariant = funcText,
            outline = keyText.copy(alpha = 0.45f), outlineVariant = keyText.copy(alpha = 0.16f),
            surfaceContainerLowest = bg, surfaceContainerLow = lerp(bg, key, 0.35f),
            surfaceContainer = bg, surfaceContainerHigh = lerp(bg, key, 0.6f), surfaceContainerHighest = key,
            surfaceBright = key, surfaceDim = bg,
        )
    val wrapped = if (light) wrapLightColorScheme(base) else wrapDarkColorScheme(base)
    val popupBg = skin.popup.background?.let { Color(it) } ?: key
    return wrapped.copy(
        extended = wrapped.extended.copy(
            keyboardSurface = bg,
            keyboardSurfaceDim = bg,
            keyboardContainer = key,
            keyboardContainerVariant = func,
            onKeyboardContainer = keyText,
            keyboardPress = popupBg,
            keyboardBackgroundGradient = if (background != null || orbs.isNotEmpty()) {
                SkinBackgroundBrush(background, i(p.background), orbs, density)
            } else null,
            advancedThemeOptions = AdvancedThemeOptions(
                keySkin = skin,
                textWeight = textWeight,
                textSizeMultiplier = textScale,
                font = font,
            )
        )
    )
}

/** The user's theme color if chosen, else Material You colors when available, FUTO's default scheme otherwise. */
private fun dynamicOrDefault(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    context.seedKeyboardScheme(light)?.let { return it }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (light) wrapLightColorScheme(dynamicLightColorScheme(context))
        else wrapDarkColorScheme(dynamicDarkColorScheme(context))
    } else {
        if (light) DefaultLightScheme.obtainColors(context) else DefaultDarkScheme.obtainColors(context)
    }
}

private fun KeyboardColorScheme.withSkin(skin: KeyboardSkin, textWeight: Float? = null, textScale: Float = 1f) = copy(
    extended = extended.copy(
        advancedThemeOptions = extended.advancedThemeOptions.copy(
            keySkin = skin, textWeight = textWeight, textSizeMultiplier = textScale
        )
    )
)

private val Context.density get() = resources.displayMetrics.density

// ---------------------------------------------------------------- Material 3 Expressive

val ExpressiveDesign = ThemeOption(
    dynamic = true,
    key = "ExpressiveDesign",
    name = R.string.theme_design_expressive,
    available = { true },
) { context ->
    val scheme = dynamicOrDefault(context)
    scheme.withSkin(expressiveSkin(scheme, context.getSettingBlocking(KeyBordersSetting)))
}

// ---------------------------------------------------------------- Material 3 (Google / Gboard-like)

val MaterialDesign = ThemeOption(
    dynamic = true,
    key = "MaterialDesign",
    name = R.string.theme_design_material,
    available = { true },
) { context ->
    val scheme = dynamicOrDefault(context)
    val e = expressiveSkin(scheme, keyBorders = true)
    fun KeyLook.gboard() = copy(radiusDp = 8f, pressedRadiusDp = 8f, pressScale = 0.97f)
    scheme.withSkin(
        e.copy(
            letter = e.letter.gboard(),
            functional = e.functional.gboard(),
            space = e.space.gboard(),
            action = e.action.copy(pill = true, pressScale = 0.97f),
            stickyOn = e.stickyOn?.gboard(),
            popup = e.popup.copy(radiusDp = 12f),
            plainChips = true,
            headerButton = KeyLook(material = SkinMaterial.None),
        ),
        textWeight = 400f, textScale = 1.05f
    )
}

// ---------------------------------------------------------------- Classic

private fun classicScheme(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    val p = if (light) DesignColors(0xFFD1D4DA, 0xFFFFFFFF, 0xFF1C1C1E, 0xFFACB1BB, 0xFF1C1C1E, 0xFF0A7AFF, 0xFFFFFFFF)
    else DesignColors(0xFF1C1C1E, 0xFF4A4A4E, 0xFFF2F2F7, 0xFF2E2E31, 0xFFF2F2F7, 0xFF0A84FF, 0xFFFFFFFF)
    val base = KeyLook(
        fill = solid(p.key),
        pressedFill = solid(if (light) 0xFFE6E8EC else 0xFF636366),
        text = i(p.keyText),
        pressedText = i(p.keyText),
        radiusDp = 6f, pressedRadiusDp = 6f,
        shadowDp = 0.6f, shadowYDp = 1f, shadowColor = i(if (light) 0x59000000 else 0x99000000),
    )
    val skin = KeyboardSkin(
        letter = base,
        functional = base.copy(fill = solid(p.func), pressedFill = solid(if (light) 0xFFFFFFFF else 0xFF4A4A4E), text = i(p.funcText)),
        space = base,
        action = base.copy(fill = solid(p.accent), pressedFill = solid(if (light) 0xFF3B95FF else 0xFF3B95FF), text = i(p.accentText), pressedText = i(p.accentText)),
        popup = PopupLook(
            radiusDp = 8f, background = i(if (light) 0xFFFFFFFF else 0xFF5A5A5E), text = i(p.keyText),
            pressedBackground = i(p.accent), pressedText = i(p.accentText)
        ),
        plainChips = true,
        headerButton = KeyLook(material = SkinMaterial.None, text = i(if (light) 0xFF4A4C52 else 0xFFAEAEB2)),
    )
    return skinnedScheme(light, p, skin, context.density, textWeight = 400f, textScale = 1.08f)
}

val ClassicDesign = ThemeOption(false, "ClassicDesign", R.string.theme_design_classic, { true }) { classicScheme(it) }

// ---------------------------------------------------------------- Neon

private fun neonScheme(context: Context): KeyboardColorScheme {
    val p = DesignColors(0xFF0B0818, 0xFF15122B, 0xFFECFDFF, 0xFF1B1433, 0xFFF0E5FF, 0xFF00E5FF, 0xFF06121A)
    val letter = KeyLook(
        material = SkinMaterial.Outline,
        fill = gradient(150f, 0xFF1A1736, 0xFF110E24),
        pressedFill = gradient(135f, 0xFF00E5FF, 0xFF38BDF8),
        text = i(0xFFECFDFF), pressedText = i(0xFF06121A),
        border = solid(0x8C00E5FF), borderWidthDp = 1.15f,
        glow = i(0x3300E5FF),
        radiusDp = 12f, insetDp = 1.5f, pressScale = 1.05f, dark = true,
    )
    val skin = KeyboardSkin(
        background = gradient(120f, 0xFF070610, 0xFF0E0A1F, 0xFF090B17),
        letter = letter,
        functional = letter.copy(
            fill = gradient(150f, 0xFF20163A, 0xFF150F29), border = solid(0x8CC084FC), glow = i(0x33C084FC),
            text = i(0xFFF0E5FF), pressedFill = solid(0xFFC084FC), pressedText = i(0xFF120B24)
        ),
        space = letter.copy(
            fill = gradient(90f, 0xFF171430, 0xFF120F26), border = solid(0x6600E5FF), glow = i(0x2200E5FF), text = i(0xFFA5F3FC)
        ),
        action = letter.copy(
            material = SkinMaterial.Solid,
            fill = gradient(135f, 0xFF00E5FF, 0xFF7C5CFF, 0xFFD946EF),
            border = solid(0x66FFFFFF), borderWidthDp = 0.8f, text = i(0xFFFFFFFF), glow = i(0x8000E5FF),
            pressedFill = solid(0xFFE6FBFF), pressedText = i(0xFF06121A)
        ),
        popup = PopupLook(14f, i(0xFF181330), i(0xFFECFDFF), i(0xFF00E5FF), i(0xFF06121A)),
        gestureTrail = i(0xFF00E5FF),
        plainChips = true,
        headerButton = letter.copy(
            fill = solid(0xFF171430), border = solid(0x8000E5FF), glow = i(0x2200E5FF), pill = true, insetDp = 0f
        ),
    )
    val orbs = listOf(SkinOrb(i(0x389D4EDD), 0.88f, 1.05f, 0.65f), SkinOrb(i(0x2E00E5FF), 0.12f, -0.08f, 0.58f))
    return skinnedScheme(false, p, skin, context.density, background = skin.background, orbs = orbs)
}

val NeonDesign = ThemeOption(false, "NeonDesign", R.string.theme_design_neon, { true }) { neonScheme(it) }

// ---------------------------------------------------------------- Neumorphism

private fun neumorphScheme(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    val p = if (light) DesignColors(0xFFE9EEF6, 0xFFEEF2F8, 0xFF2D3548, 0xFFE2E8F2, 0xFF5B6682, 0xFF5B6EF5, 0xFFFFFFFF)
    else DesignColors(0xFF1C2029, 0xFF232833, 0xFFE6EBF5, 0xFF1E232D, 0xFF9BA5BC, 0xFF7689FF, 0xFFFFFFFF)
    val letter = KeyLook(
        material = SkinMaterial.Neumorph,
        fill = if (light) gradient(135f, 0xFFF7F9FD, 0xFFE2E8F2) else gradient(135f, 0xFF282E3A, 0xFF1C2029),
        pressedFill = if (light) gradient(135f, 0xFFDCE3EE, 0xFFEEF2F8) else gradient(135f, 0xFF171A22, 0xFF242934),
        text = i(p.keyText), pressedText = i(p.keyText),
        border = solid(if (light) 0xB3FFFFFF else 0x1AFFFFFF), borderWidthDp = 0.8f,
        shadowDp = 7f, shadowYDp = 3.5f, shadowColor = i(if (light) 0x66A3B2C8 else 0xE60C0E14),
        radiusDp = 15f, pressedRadiusDp = 15f, insetDp = 2.5f, dark = !light,
    )
    val skin = KeyboardSkin(
        background = if (light) gradient(160f, 0xFFEEF2F8, 0xFFE4EAF3) else gradient(160f, 0xFF1E222B, 0xFF181B23),
        letter = letter,
        functional = letter.copy(
            fill = if (light) gradient(135f, 0xFFE8EEF7, 0xFFD9E1EE) else gradient(135f, 0xFF222732, 0xFF181C24),
            pressedFill = if (light) gradient(135f, 0xFFD2DBE9, 0xFFE5ECF6) else letter.pressedFill,
            border = solid(if (light) 0x80FFFFFF else 0x12FFFFFF),
            text = i(p.funcText), pressedText = i(p.funcText),
        ),
        space = letter,
        action = letter.copy(
            fill = if (light) gradient(135f, 0xFF7D90FF, 0xFF5265EC) else gradient(135f, 0xFF8597FF, 0xFF586CF0),
            pressedFill = solid(if (light) 0xFF4759DC else 0xFF4B5EE2),
            border = solid(if (light) 0x4DFFFFFF else 0x33FFFFFF),
            text = i(0xFFFFFFFF), pressedText = i(0xFFFFFFFF),
            shadowDp = 8f, shadowYDp = 4f, shadowColor = i(if (light) 0x735265EC else 0x80586CF0), dark = true,
        ),
        shiftText = i(p.accent),
        popup = PopupLook(
            16f, i(if (light) 0xFFF4F7FC else 0xFF2A303D), i(if (light) 0xFF2D3548 else 0xFFEEF2FA),
            i(p.accent), i(0xFFFFFFFF)
        ),
        plainChips = true,
        headerButton = letter.copy(pill = true, insetDp = 0f),
    )
    return skinnedScheme(light, p, skin, context.density, background = skin.background)
}

val NeumorphDesign = ThemeOption(false, "NeumorphDesign", R.string.theme_design_neumorph, { true }) { neumorphScheme(it) }

// ---------------------------------------------------------------- Samsung-like

private fun samsungScheme(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    val p = if (light) DesignColors(0xFFECECEF, 0xFFFFFFFF, 0xFF111111, 0xFFDCDCE2, 0xFF1A1A1A, 0xFF3E91FF, 0xFFFFFFFF)
    else DesignColors(0xFF101012, 0xFF2B2B2E, 0xFFF2F2F2, 0xFF202022, 0xFFE6E6E6, 0xFF3E91FF, 0xFFFFFFFF)
    val letter = KeyLook(
        fill = solid(p.key),
        pressedFill = solid(if (light) 0xFFD5D6DB else 0xFF46464B),
        text = i(p.keyText), pressedText = i(p.keyText),
        radiusDp = 9f, pressedRadiusDp = 9f, insetDp = 1f,
        shadowDp = 1.5f, shadowYDp = 1f, shadowColor = i(if (light) 0x1F000000 else 0x66000000),
    )
    val func = letter.copy(
        fill = solid(p.func), pressedFill = solid(if (light) 0xFFC7C8CE else 0xFF3A3A3E),
        text = i(p.funcText), pressedText = i(p.funcText)
    )
    val skin = KeyboardSkin(
        letter = letter,
        functional = func,
        space = letter,
        action = func,
        stickyOn = letter.copy(fill = solid(p.accent), pressedFill = solid(0xFF2F7BE6), text = i(p.accentText), pressedText = i(p.accentText)),
        popup = PopupLook(
            10f, i(if (light) 0xFFFFFFFF else 0xFF3A3A3E), i(if (light) 0xFF111111 else 0xFFFFFFFF),
            i(p.accent), i(0xFFFFFFFF)
        ),
        plainChips = true,
        headerButton = KeyLook(material = SkinMaterial.None, text = i(if (light) 0xFF55565C else 0xFFC2C3C8)),
    )
    return skinnedScheme(light, p, skin, context.density, textWeight = 400f, textScale = 1.06f)
}

val SamsungDesign = ThemeOption(false, "SamsungDesign", R.string.theme_design_samsung, { true }) { samsungScheme(it) }

// ---------------------------------------------------------------- Nothing-like

private fun nothingScheme(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    val p = if (light) DesignColors(0xFFF2F2F2, 0xFFFFFFFF, 0xFF000000, 0xFFE4E4E4, 0xFF000000, 0xFFD71921, 0xFFFFFFFF)
    else DesignColors(0xFF000000, 0xFF121212, 0xFFFFFFFF, 0xFF1C1C1C, 0xFFFFFFFF, 0xFFD71921, 0xFFFFFFFF)
    val letter = KeyLook(
        fill = solid(p.key),
        pressedFill = solid(if (light) 0xFF000000 else 0xFFFFFFFF),
        text = i(p.keyText), pressedText = i(if (light) 0xFFFFFFFF else 0xFF000000),
        radiusDp = 12f, pressedRadiusDp = 16f, pressScale = 0.95f, insetDp = 1.5f,
    )
    val skin = KeyboardSkin(
        background = SkinFill.Pattern(
            PatternKind.Dots,
            if (light) listOf(i(0xFFF2F2F2), i(0xFFE0E0E0)) else listOf(i(0xFF000000), i(0xFF161616)),
            cellDp = 10f
        ),
        letter = letter,
        functional = letter.copy(fill = solid(p.func)),
        space = letter.copy(text = i(0xFF8A8A8A)),
        action = letter.copy(fill = solid(0xFFD71921), pressedFill = solid(0xFFFF3B30), text = i(0xFFFFFFFF), pressedText = i(0xFFFFFFFF)),
        popup = PopupLook(
            14f, i(if (light) 0xFF000000 else 0xFFFFFFFF), i(if (light) 0xFFFFFFFF else 0xFF000000),
            i(0xFFD71921), i(0xFFFFFFFF)
        ),
        gestureTrail = i(0xFFD71921),
        plainChips = true,
        headerButton = KeyLook(material = SkinMaterial.None, text = i(p.keyText)),
    )
    return skinnedScheme(light, p, skin, context.density, background = skin.background, textWeight = 600f)
}

val NothingDesign = ThemeOption(false, "NothingDesign", R.string.theme_design_nothing, { true }) { nothingScheme(it) }

// ---------------------------------------------------------------- Pixel blocks

private fun pixelScheme(context: Context): KeyboardColorScheme {
    val p = DesignColors(0xFF3B2819, 0xFF6F6F6F, 0xFFFFFFFF, 0xFF555555, 0xFFFFFFFF, 0xFF5B8C32, 0xFFFFFFFF)
    fun pixels(seed: Int, vararg colors: Long) = SkinFill.Pattern(PatternKind.Pixels, colors.map { it.toInt() }, 3f, seed)
    val letter = KeyLook(
        material = SkinMaterial.Bevel,
        fill = pixels(5, 0xFF6F6F6F, 0xFF7A7A7A, 0xFF646464, 0xFF6A6A6A),
        pressedFill = pixels(5, 0xFF7C86C2, 0xFF8790CC, 0xFF717BB5),
        text = i(0xFFFFFFFF), pressedText = i(0xFFFFFFFF),
        bevelDp = 3f, radiusDp = 0f, pressedRadiusDp = 0f, insetDp = 0.5f,
    )
    val skin = KeyboardSkin(
        background = pixels(3, 0xFF3B2819, 0xFF4A3324, 0xFF2E1F14, 0xFF55402E),
        letter = letter,
        functional = letter.copy(fill = pixels(9, 0xFF555555, 0xFF5E5E5E, 0xFF4A4A4A, 0xFF515151)),
        space = letter,
        action = letter.copy(
            fill = pixels(2, 0xFF5B8C32, 0xFF679C3A, 0xFF4F7A2B, 0xFF47702A),
            pressedFill = pixels(2, 0xFF7DBA44, 0xFF88C64E, 0xFF6FA83C)
        ),
        shiftText = i(0xFFFFFF55),
        popup = PopupLook(0f, i(0xF0100010), i(0xFFFFFFFF), i(0xFF5B8C32), i(0xFFFFFFFF)),
        gestureTrail = i(0xFFFFFF55),
        plainChips = true,
        headerButton = letter.copy(insetDp = 0f),
    )
    return skinnedScheme(
        false, p, skin, context.density, background = skin.background, textWeight = 500f,
        font = org.futo.inputmethod.latin.uix.theme.KeyFonts.pixel(context)
    )
}

val PixelDesign = ThemeOption(false, "PixelDesign", R.string.theme_design_pixel, { true }) { pixelScheme(it) }

// ---------------------------------------------------------------- Liquid Glass

private fun glassScheme(context: Context): KeyboardColorScheme {
    val light = context.isLightMode()
    val p = if (light) DesignColors(0xFFE6EAF2, 0xFFFFFFFF, 0xFF15171C, 0xFFFFFFFF, 0xFF15171C, 0xFF2F6BFF, 0xFFFFFFFF)
    else DesignColors(0xFF12151F, 0xFF2A2E3A, 0xFFF4F6FB, 0xFF2A2E3A, 0xFFF4F6FB, 0xFF5C8DFF, 0xFFFFFFFF)
    val letter = KeyLook(
        material = SkinMaterial.Glass,
        glass = if (light) GlassLook(highlight = 0.75f, rim = 0.8f, frost = 0.2f, tint = i(0x8CFFFFFF), grain = 0.06f, refraction = 0.5f)
        else GlassLook(highlight = 0.55f, rim = 0.65f, frost = 0.3f, tint = i(0x24FFFFFF), grain = 0.22f, refraction = 0.55f),
        pressedFill = solid(if (light) 0xFFFFFFFF else 0x73FFFFFF),
        text = i(p.keyText), pressedText = i(p.keyText),
        shadowDp = 5f, shadowYDp = 2f, shadowColor = i(if (light) 0x1A1B2A4A else 0x59000000),
        radiusDp = 14f, pressedRadiusDp = 22f, dark = !light,
    )
    val skin = KeyboardSkin(
        background = if (light) gradient(90f, 0xFFF1F3F8, 0xFFE3E7EF) else gradient(90f, 0xFF151925, 0xFF0E111A),
        letter = letter,
        functional = letter.copy(
            glass = if (light) GlassLook(highlight = 0.6f, rim = 0.7f, frost = 0.2f, tint = i(0x59FFFFFF), grain = 0.06f, refraction = 0.5f)
            else GlassLook(highlight = 0.45f, rim = 0.55f, frost = 0.3f, tint = i(0x14FFFFFF), grain = 0.22f, refraction = 0.55f)
        ),
        space = letter,
        action = letter.copy(
            fill = gradient(90f, 0xE63D7BFF, 0xE62F5BFF),
            pressedFill = solid(0xFF5C8DFF),
            text = i(0xFFFFFFFF), pressedText = i(0xFFFFFFFF), dark = true,
        ),
        popup = PopupLook(
            14f, i(if (light) 0xE6FFFFFF else 0xB32A2E3A), i(if (light) 0xFF15171C else 0xFFFFFFFF),
            i(p.accent), i(0xFFFFFFFF)
        ),
        gestureTrail = i(if (light) 0x992F6BFF else 0xCCFFFFFF),
        plainChips = true,
        headerButton = letter.copy(pill = true, insetDp = 0f),
    )
    val orbs = if (light) listOf(SkinOrb(i(0x59B4C6FF), 0.12f, 0.15f, 0.55f), SkinOrb(i(0x4DFFC9DE), 0.9f, 0.45f, 0.5f))
    else listOf(SkinOrb(i(0x472E5BFF), 0.15f, 0.2f, 0.55f), SkinOrb(i(0x388E4DFF), 0.85f, 0.4f, 0.5f))
    return skinnedScheme(light, p, skin, context.density, background = skin.background, orbs = orbs)
}

val GlassDesign = ThemeOption(false, "GlassDesign", R.string.theme_design_glass, { true }) { glassScheme(it) }

/** Design presets, in the order shown on the theme screen. */
val ExpressiveDesigns = listOf(
    ExpressiveDesign, MaterialDesign, GlassDesign, ClassicDesign, NeonDesign,
    NeumorphDesign, SamsungDesign, NothingDesign, PixelDesign,
)
