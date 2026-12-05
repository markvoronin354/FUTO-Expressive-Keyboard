package org.futo.inputmethod.latin.uix.theme

/*
 * Key press and key popup animations. Ported from Expressive Keyboard (MIT), EK:Animations.kt
 * (PressAnim, Anims.presets, Anims.apply) and the popup appear styles in EK:KeyView.kt (PopupBubbles).
 */

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Canvas
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.annotation.StringRes
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import kotlin.math.roundToInt

/**
 * One press animation: how much the key scales, lifts, turns and fades at full press, and how springy
 * the release is.
 */
data class PressAnim(
    val scaleX: Float = 0.94f,
    val scaleY: Float = 0.94f,
    /** Vertical shift, dp: positive pushes down, negative jumps up. */
    val lift: Float = 0f,
    val rotate: Float = 0f,
    val alpha: Float = 1f,
    /** Release springiness: 0.2 wobbles for long, 1 doesn't overshoot. */
    val damping: Float = 0.5f,
    val stiffness: Float = 600f,
)

enum class PressAnimation(@StringRes val title: Int, val anim: PressAnim?) {
    /** From the theme/design (scale by default). */
    Theme(R.string.theme_settings_press_theme, null),
    Scale(R.string.theme_settings_press_scale, PressAnim(0.94f, 0.94f, damping = 0.8f, stiffness = 1400f)),
    Jelly(R.string.theme_settings_press_jelly, PressAnim(1.07f, 0.93f, damping = 0.45f, stiffness = 1100f)),
    Bounce(R.string.theme_settings_press_bounce, PressAnim(1.07f, 1.07f, damping = 0.55f, stiffness = 1200f)),
    Sink(R.string.theme_settings_press_sink, PressAnim(0.98f, 0.98f, lift = 2.5f, damping = 0.85f, stiffness = 1400f)),
    Pop(R.string.theme_settings_press_pop, PressAnim(1.1f, 1.1f, lift = -5f, damping = 0.5f, stiffness = 1000f)),
    Squish(R.string.theme_settings_press_squish, PressAnim(1.12f, 0.82f, lift = 2f, damping = 0.5f, stiffness = 1000f)),
    Tilt(R.string.theme_settings_press_tilt, PressAnim(0.95f, 0.95f, rotate = -6f, damping = 0.55f, stiffness = 1000f)),
    Fade(R.string.theme_settings_press_fade, PressAnim(0.97f, 0.97f, alpha = 0.5f, damping = 1f, stiffness = 1200f)),
    Twist(R.string.theme_settings_press_twist, PressAnim(0.87f, 0.87f, lift = -3f, rotate = 16f, damping = 0.56f, stiffness = 1250f)),
    Stretch(R.string.theme_settings_press_stretch, PressAnim(0.83f, 1.19f, lift = -2f, damping = 0.48f, stiffness = 1150f)),
    None(R.string.theme_settings_press_none, PressAnim(1f, 1f, damping = 1f, stiffness = 1500f)),
}

enum class PopupAnimation(@StringRes val title: Int) {
    /** FUTO's original key preview animation. */
    Default(R.string.theme_settings_popup_default),
    Pop(R.string.theme_settings_popup_pop),
    Zoom(R.string.theme_settings_popup_zoom),
    Slide(R.string.theme_settings_popup_slide),
    Fade(R.string.theme_settings_popup_fade),
    None(R.string.theme_settings_popup_none),
}

val PressAnimationSetting = SettingsKey(stringPreferencesKey("expressivePressAnimation"), PressAnimation.Theme.name)
val PopupAnimationSetting = SettingsKey(stringPreferencesKey("expressivePopupAnimation"), PopupAnimation.Pop.name)
val AnimationSpeedSetting = SettingsKey(floatPreferencesKey("expressiveAnimationSpeed"), 1.0f)

fun pressAnimationOf(value: String) = PressAnimation.entries.firstOrNull { it.name == value } ?: PressAnimation.Theme
fun popupAnimationOf(value: String) = PopupAnimation.entries.firstOrNull { it.name == value } ?: PopupAnimation.Pop

/** Resolved press animation for the current theme, plus the global animation speed. */
data class KeyPressStyle(val anim: PressAnim, val speed: Float) {
    private val speed2 get() = speed * speed
    val pressStiffness get() = 4000f * speed2
    val releaseStiffness get() = anim.stiffness * speed2
    val releaseDamping get() = anim.damping

    /**
     * Transforms [canvas] for a key of size [w]×[h] (origin at the key's top-left) at press progress [p].
     * Returns the alpha (0..1) the key should be drawn with.
     */
    fun apply(canvas: Canvas, w: Float, h: Float, p: Float, density: Float): Float {
        if (p == 0f) return 1f
        val a = anim
        canvas.translate(w / 2f, h / 2f + a.lift * density * p)
        if (a.rotate != 0f) canvas.rotate(a.rotate * p)
        canvas.scale(1f + (a.scaleX - 1f) * p, 1f + (a.scaleY - 1f) * p)
        canvas.translate(-w / 2f, -h / 2f)
        return if (a.alpha < 1f) (1f - (1f - a.alpha) * p.coerceIn(0f, 1f)).coerceIn(0f, 1f) else 1f
    }

    companion object {
        /** The press animation a design asks for: its press scale, or Expressive's default scale. */
        fun forTheme(skin: KeyboardSkin, speed: Float): KeyPressStyle {
            val s = skin.letter.pressScale
            val anim = when {
                s > 1f -> PressAnimation.Bounce.anim!!.copy(scaleX = s, scaleY = s)
                s < 1f -> PressAnimation.Scale.anim!!.copy(scaleX = s, scaleY = s)
                else -> PressAnimation.Scale.anim!!
            }
            return KeyPressStyle(anim, speed)
        }
    }
}

/** Show-up animator for a key preview in the given style, or null for FUTO's default. */
fun createPopupShowUpAnimator(target: View, style: PopupAnimation, speed: Float): Animator? {
    val duration = (when (style) {
        PopupAnimation.Pop -> 220f
        PopupAnimation.Zoom -> 260f
        PopupAnimation.Slide, PopupAnimation.Fade -> 160f
        else -> 0f
    } / speed.coerceAtLeast(0.25f)).roundToInt().toLong()

    // Previews are reused: always set every property the styles touch
    val set = AnimatorSet()
    when (style) {
        PopupAnimation.Default -> return null
        PopupAnimation.None -> {
            set.playTogether(
                ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, 0f),
            )
            set.duration = 0
        }
        PopupAnimation.Pop, PopupAnimation.Zoom -> {
            val from = if (style == PopupAnimation.Zoom) 0.1f else 0.5f
            set.playTogether(
                ObjectAnimator.ofFloat(target, View.SCALE_X, from, 1f),
                ObjectAnimator.ofFloat(target, View.SCALE_Y, from, 1f),
                ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, 0f),
            )
            set.interpolator = OvershootInterpolator(if (style == PopupAnimation.Zoom) 2.2f else 1.6f)
            set.duration = duration
        }
        PopupAnimation.Slide, PopupAnimation.Fade -> {
            val lift = if (style == PopupAnimation.Slide) 14f * target.resources.displayMetrics.density else 0f
            set.playTogether(
                ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1f),
                ObjectAnimator.ofFloat(target, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, lift, 0f),
            )
            set.interpolator = DecelerateInterpolator()
            set.duration = duration
        }
    }
    return set
}
