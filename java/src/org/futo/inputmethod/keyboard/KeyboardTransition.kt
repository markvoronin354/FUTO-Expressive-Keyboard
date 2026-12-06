package org.futo.inputmethod.keyboard

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Matrix
import android.os.SystemClock
import android.view.animation.PathInterpolator
import org.futo.inputmethod.latin.PanelAnimationSetting
import org.futo.inputmethod.latin.PanelAnimationSpeedSetting
import org.futo.inputmethod.latin.PanelAnimations
import org.futo.inputmethod.latin.PowerSaving
import org.futo.inputmethod.latin.uix.DataStoreHelper
import kotlin.math.abs
import kotlin.math.max

private val FastOutSlowIn = PathInterpolator(0.4f, 0.0f, 0.2f, 1.0f)
private val LinearOutSlowIn = PathInterpolator(0.0f, 0.0f, 0.2f, 1.0f)

// The original starts keys late, while the old ones are still leaving. Here nothing is leaving,
// so that wait is cut out.
private const val KEY_HEAD_START = 0.16f
private const val KEY_REVEAL_MS = 340.0f
private const val KEY_SPAN = 0.34f
private const val ROW_STAGGER_MS = 14.0f

/**
 * Brings in the keys of a keyboard that has just been switched to, one by one, by rows or all at
 * once. Ported from Expressive Keyboard (MIT), EK:KeyboardUi.kt
 */
class KeyboardTransition private constructor(
    private val style: String,
    private val speed: Float
) {
    // Set on the first frame, so that building the keyboard doesn't eat into the animation
    private var startedAt = 0L
    private var elapsed = 0.0f
    private val camera = Camera()
    private val matrix = Matrix()

    private val duration = when (style) {
        PanelAnimations.WAVE, PanelAnimations.WAVE_ZOOM, PanelAnimations.CENTER,
        PanelAnimations.SPLIT, PanelAnimations.FLIP -> KEY_REVEAL_MS
        PanelAnimations.CASCADE, PanelAnimations.SWEEP -> 195.0f + 5 * ROW_STAGGER_MS
        PanelAnimations.FADE -> 145.0f
        else -> 175.0f
    }

    val isFinished: Boolean get() = elapsed >= duration

    /** To be called once before the keys of each frame are drawn. */
    fun onFrame() {
        val now = SystemClock.uptimeMillis()
        if (startedAt == 0L) startedAt = now
        elapsed = (now - startedAt) * speed
    }

    /**
     * Transforms [canvas], whose origin is the key's top left corner, and returns the opacity to
     * draw the key with.
     */
    fun apply(
        canvas: Canvas,
        keyLeft: Float, keyTop: Float, keyWidth: Float, keyHeight: Float,
        keyboardWidth: Float, keyboardHeight: Float,
        density: Float
    ): Float {
        if (isFinished) return 1.0f

        val column = ((keyLeft + keyWidth / 2) / keyboardWidth).coerceIn(0.0f, 1.0f)
        val row = ((keyTop + keyHeight / 2) / keyboardHeight).coerceIn(0.0f, 1.0f)
        // The keyboard's middle, in the key's coordinates
        val middleX = keyboardWidth / 2 - keyLeft
        val middleY = keyboardHeight / 2 - keyTop

        return when (style) {
            PanelAnimations.WAVE, PanelAnimations.WAVE_ZOOM, PanelAnimations.CENTER,
            PanelAnimations.SPLIT, PanelAnimations.FLIP ->
                applyPerKey(canvas, column, row, keyWidth, keyHeight, density)

            PanelAnimations.CASCADE, PanelAnimations.SWEEP -> {
                val since = elapsed - (row * 4).toInt() * ROW_STAGGER_MS
                val remaining = 1.0f - progress(since, 195.0f, LinearOutSlowIn)
                if (style == PanelAnimations.SWEEP) {
                    canvas.translate(keyboardWidth / 15 * remaining, 0.0f)
                } else {
                    canvas.translate(0.0f, keyHeight / 2 * remaining)
                }
                progress(since, 145.0f, FastOutSlowIn)
            }

            else -> {
                val remaining = 1.0f - progress(elapsed, 175.0f, FastOutSlowIn)
                if (style == PanelAnimations.SLIDE) {
                    canvas.translate(0.0f, keyboardHeight / 5 * remaining)
                } else if (style == PanelAnimations.ZOOM) {
                    val scale = 1.0f - 0.06f * remaining
                    canvas.scale(scale, scale, middleX, middleY)
                }
                progress(elapsed, 145.0f, FastOutSlowIn)
            }
        }
    }

    private fun applyPerKey(
        canvas: Canvas,
        column: Float, row: Float,
        keyWidth: Float, keyHeight: Float,
        density: Float
    ): Float {
        val x = column * 2 - 1
        val y = row * 2 - 1
        val start = when (style) {
            PanelAnimations.CENTER -> 0.17f + 0.41f * max(abs(x), abs(y))
            PanelAnimations.SPLIT -> 0.19f + 0.27f * (1 - abs(x)) + 0.08f * row
            PanelAnimations.FLIP -> 0.16f + 0.39f * (1 - row)
            else -> 0.23f + 0.26f * row + 0.17f * column
        } - KEY_HEAD_START
        val shown = progress(elapsed - start * KEY_REVEAL_MS, KEY_SPAN * KEY_REVEAL_MS, FastOutSlowIn)
        val remaining = 1.0f - shown

        val centerX = keyWidth / 2
        val centerY = keyHeight / 2
        when (style) {
            PanelAnimations.CENTER -> {
                canvas.translate(-x * 24 * density * remaining, -y * 16 * density * remaining)
                val scale = 1.0f - 0.36f * remaining
                canvas.scale(scale, scale, centerX, centerY)
            }

            PanelAnimations.SPLIT -> {
                val side = if (column < 0.5f) -1.0f else 1.0f
                canvas.translate(side * 36 * density * remaining, 0.0f)
                canvas.rotate(side * 9 * remaining, centerX, centerY)
            }

            PanelAnimations.FLIP -> {
                canvas.translate(0.0f, 10 * density * remaining)
                camera.save()
                camera.rotateX(76 * remaining)
                camera.getMatrix(matrix)
                camera.restore()
                matrix.preTranslate(-centerX, -keyHeight * 0.85f)
                matrix.postTranslate(centerX, keyHeight * 0.85f)
                canvas.concat(matrix)
            }

            else -> {
                canvas.translate(0.0f, 14 * density * remaining)
                if (style == PanelAnimations.WAVE_ZOOM) {
                    val scale = 1.0f - 0.30f * remaining
                    canvas.scale(scale, scale, centerX, centerY)
                }
            }
        }
        return shown
    }

    private fun progress(time: Float, length: Float, easing: PathInterpolator): Float =
        easing.getInterpolation((time / length).coerceIn(0.0f, 1.0f))

    companion object {
        /** Null when the user has no transition set, or is saving power. */
        @JvmStatic
        fun create(): KeyboardTransition? {
            val style = DataStoreHelper.getSetting(PanelAnimationSetting)
            if (style == PanelAnimations.NONE || PowerSaving.isActive) return null
            val speed = DataStoreHelper.getSetting(PanelAnimationSpeedSetting).coerceIn(0.5f, 2.0f)
            return KeyboardTransition(style, speed)
        }
    }
}
