package org.futo.inputmethod.latin.uix.theme

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import org.futo.inputmethod.keyboard.Key
import org.futo.inputmethod.latin.uix.SettingsKey
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Material 3 Expressive key style, ported from Expressive Keyboard (MIT, github.com/kotlalipopus/Expressive-Keyboard).
 *
 * Keys are rounded rectangles whose corner radius is a fraction of the key's shorter side. When a key
 * is pressed, the shape morphs between the "rest" and "pressed" fraction (letters round towards a pill,
 * Enter becomes squarer) and the fill blends towards the pressed color, driven by a spring.
 */

/** Turns the Material 3 Expressive key look (shape morphing, expressive palette) on or off. */
val ExpressiveKeysSetting = SettingsKey(booleanPreferencesKey("expressiveKeys"), true)

/** Corner radius as a fraction of the shorter side: at rest, and when fully pressed. */
data class ExpressiveShapeFractions(val rest: Float, val pressed: Float) {
    companion object {
        val Letter = ExpressiveShapeFractions(0.38f, 0.5f)
        val Functional = ExpressiveShapeFractions(0.33f, 0.5f)
        val Action = ExpressiveShapeFractions(0.42f, 0.24f)
        val Spacebar = ExpressiveShapeFractions(0.4f, 0.5f)
        val Popup = ExpressiveShapeFractions(0.38f, 0.38f)
    }
}

/**
 * Key background that can be drawn at any point of the press animation.
 *
 * Instances are shared between keys of the same visual style, so [progress] is set by
 * KeyboardView right before each draw. [fixedProgress] pins the drawable to a given state, which is
 * used where no animation driver exists (flick overlays, previews).
 */
class ExpressiveKeyDrawable(
    @ColorInt private val color: Int,
    @ColorInt private val pressedColor: Int,
    private val fractions: ExpressiveShapeFractions,
    /** Upper bound for the resting radius of letter-like keys, so wide keys don't turn into pills. */
    private val maxRestRadiusPx: Float = Float.MAX_VALUE,
    @ColorInt private val outlineColor: Int? = null,
    private val outlineWidthPx: Float = 0f,
    private val fixedProgress: Float? = null,
) : Drawable() {
    var progress: Float = 0f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private var alphaOverride = 255

    /** A copy pinned to the given state. */
    fun pinned(p: Float) = ExpressiveKeyDrawable(
        color, pressedColor, fractions, maxRestRadiusPx, outlineColor, outlineWidthPx, fixedProgress = p
    )

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val p = fixedProgress ?: progress

        val minSide = min(b.width(), b.height()).toFloat()
        val rest = min(fractions.rest * minSide, maxRestRadiusPx)
        val pressed = fractions.pressed * minSide
        val radius = rest + (pressed - rest) * p.coerceIn(-0.25f, 1.25f)

        val fill = if (p <= 0f) color else lerp(Color(color), Color(pressedColor), p.coerceIn(0f, 1f)).toArgb()
        if (android.graphics.Color.alpha(fill) == 0 && outlineColor == null) return

        rect.set(b)
        fillPaint.color = fill
        fillPaint.alpha = android.graphics.Color.alpha(fill) * alphaOverride / 255
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        if (outlineColor != null && outlineWidthPx > 0f) {
            val inset = outlineWidthPx / 2f
            rect.inset(inset, inset)
            outlinePaint.color = outlineColor
            outlinePaint.strokeWidth = outlineWidthPx
            outlinePaint.alpha = android.graphics.Color.alpha(outlineColor) * alphaOverride / 255
            canvas.drawRoundRect(rect, radius - inset, radius - inset, outlinePaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        alphaOverride = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        outlinePaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Spring-driven press progress for each key (0 = rest, 1 = pressed), matching Expressive Keyboard's
 * feel: a fast critically-damped press and a bouncy release.
 */
class KeyPressAnimator {
    private class State(var pressed: Boolean, var from: Float, var start: Long, var value: Float)

    private val states = WeakHashMap<Key, State>()
    private val animating = HashSet<Key>()

    /** Keys whose animation has not settled yet; they need another frame. */
    val animatingKeys: Set<Key> get() = animating

    fun progressFor(key: Key, now: Long = SystemClock.uptimeMillis()): Float {
        val pressed = key.pressed
        val s = states[key] ?: State(pressed, if (pressed) 1f else 0f, now, if (pressed) 1f else 0f).also {
            states[key] = it
        }

        if (s.pressed != pressed) {
            s.from = s.value
            s.start = now
            s.pressed = pressed
        }

        val target = if (pressed) 1f else 0f
        val t = (now - s.start) / 1000f
        val value = if (pressed) {
            spring(s.from, target, t, stiffness = PRESS_STIFFNESS, dampingRatio = 1f)
        } else {
            spring(s.from, target, t, stiffness = RELEASE_STIFFNESS, dampingRatio = RELEASE_DAMPING)
        }

        val settled = abs(value - target) < 0.004f && t > 0.03f
        s.value = if (settled) target else value
        if (settled) animating.remove(key) else animating.add(key)
        return s.value
    }

    fun reset() {
        states.clear()
        animating.clear()
    }

    companion object {
        private const val PRESS_STIFFNESS = 4000f
        private const val RELEASE_STIFFNESS = 600f
        private const val RELEASE_DAMPING = 0.5f

        /** Closed-form damped spring starting at rest (zero velocity). */
        internal fun spring(from: Float, to: Float, t: Float, stiffness: Float, dampingRatio: Float): Float {
            val omega = sqrt(stiffness)
            val delta = from - to
            return if (dampingRatio < 1f) {
                val wd = omega * sqrt(1f - dampingRatio * dampingRatio)
                val decay = exp(-dampingRatio * omega * t)
                to + delta * decay * (cos(wd * t) + (dampingRatio * omega / wd) * sin(wd * t))
            } else {
                to + delta * exp(-omega * t) * (1f + omega * t)
            }
        }
    }
}
