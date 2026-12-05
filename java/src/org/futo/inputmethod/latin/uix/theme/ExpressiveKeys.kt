package org.futo.inputmethod.latin.uix.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.booleanPreferencesKey
import org.futo.inputmethod.keyboard.Key
import org.futo.inputmethod.latin.uix.SettingsKey
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Material 3 Expressive key drawing, ported from Expressive Keyboard (MIT), EK:KeyView.kt, EK:KeyPalette.kt
 * (shapeFractions) and EK:Skins.kt (drawSkinKey, drawBevel, drawPixelBevel, drawGlassBody).
 *
 * Keys morph their corner radius when pressed (letters round towards a pill, Enter becomes squarer) and
 * blend towards the pressed fill, driven by a spring (KeyPressAnimator). Skins add materials: outline,
 * neumorph, bevel, glass, plus gradients, patterns, borders, shadows and glow.
 */

/** Turns the Material 3 Expressive key look (shape morphing, expressive palette) on or off. */
val ExpressiveKeysSetting = SettingsKey(booleanPreferencesKey("expressiveKeys"), true)

/**
 * How round the keys are, in percent of what the theme asks for (100 = unchanged, 0 = square corners).
 * Multiplies the theme's own roundness, so it works with every theme and key skin.
 */
val KeyCornerRoundnessSetting = SettingsKey(androidx.datastore.preferences.core.intPreferencesKey("keyCornerRoundness"), 100)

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
 * Instances are shared between keys of the same visual style, so [progress] is set by KeyboardView
 * right before each draw. [fixedProgress] pins the drawable to a given state, which is used where no
 * animation driver exists (flick overlays, previews, popups).
 */
class ExpressiveKeyDrawable(
    private val look: KeyLook,
    /** Screen density, for dp values in [look]. */
    private val density: Float,
    /** Roundness multiplier from the theme (FUTO's keyRoundness). */
    private val roundness: Float = 1f,
    private val fixedProgress: Float? = null,
    /** Key opacity (1 = opaque), so a photo behind the keys shows through. */
    private val opacity: Float = 1f,
) : Drawable() {
    var progress: Float = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private var alphaOverride = 255
    private var colorFilter: ColorFilter? = null

    /** Shaders depend on the key size; keys of a style come in only a few sizes. */
    private val shaderCache = HashMap<Any, Shader?>()
    /** Resting shadows/glow rendered once per key size (blurred shadows are expensive). */
    private val shadowCache = HashMap<Any, Bitmap>()

    /** A copy pinned to the given state. */
    fun pinned(p: Float) = ExpressiveKeyDrawable(look, density, roundness, fixedProgress = p, opacity = opacity)

    private fun dp(v: Float) = v * density

    private fun shaderFor(fill: SkinFill, w: Float, h: Float): Shader? {
        if (fill is SkinFill.Solid) return null
        val key = Triple(fill, w.roundToInt(), h.roundToInt())
        if (shaderCache.size > 32) shaderCache.clear()
        return shaderCache.getOrPut(key) { fill.shader(w, h, density) }
    }

    /** Fill [path] with [fill] at [alpha] (0..1). The rect origin is the drawable's origin. */
    private fun fillPath(canvas: Canvas, fill: SkinFill, alpha: Float, w: Float, h: Float) {
        if (alpha <= 0.001f) return
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.colorFilter = colorFilter
        val shader = shaderFor(fill, w, h)
        if (shader == null) {
            paint.color = fill.primary
            paint.alpha = (android.graphics.Color.alpha(fill.primary) * alpha * alphaOverride / 255f).roundToInt()
        } else {
            paint.shader = shader
            paint.alpha = (255 * alpha * alphaOverride / 255f).roundToInt()
        }
        canvas.drawPath(path, paint)
    }

    private fun strokePath(canvas: Canvas, @ColorInt color: Int, width: Float, alpha: Float = 1f, shader: Shader? = null) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.colorFilter = colorFilter
        if (shader != null) {
            paint.shader = shader
            paint.alpha = (255 * alpha * alphaOverride / 255f).roundToInt()
        } else {
            paint.color = color
            paint.alpha = (android.graphics.Color.alpha(color) * alpha * alphaOverride / 255f).roundToInt()
        }
        canvas.drawPath(path, paint)
    }

    private fun cornerRadius(m: Float, p: Float): Float {
        if (look.pill) return m / 2f
        val r = if (look.radiusDp != null) {
            val cap = m * 0.34f
            val r0 = min(dp(look.radiusDp) * roundness, cap)
            val r1 = look.pressedRadiusDp?.let { min(dp(it) * roundness, cap) } ?: r0
            r0 + (r1 - r0) * p
        } else {
            val f = look.fractions
            val rest = min(f.rest * roundness * m, look.maxRestRadiusDp?.let { dp(it) * roundness } ?: Float.MAX_VALUE)
            val pressed = f.pressed * roundness * m
            rest + (pressed - rest) * p.coerceIn(-0.25f, 1.25f)
        }
        return r.coerceIn(0f, m / 2f)
    }

    override fun draw(canvas: Canvas) {
        if (opacity >= 0.999f) return drawKey(canvas)
        // Every paint below reads alphaOverride, so scaling it fades the whole key (fills, borders, shadows)
        val saved = alphaOverride
        alphaOverride = (alphaOverride * opacity.coerceIn(0f, 1f)).roundToInt()
        try {
            drawKey(canvas)
        } finally {
            alphaOverride = saved
        }
    }

    private fun drawKey(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val p = fixedProgress ?: progress
        val pc = p.coerceIn(0f, 1f)

        val inset = dp(look.insetDp)
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        if (rect.width() <= 1f || rect.height() <= 1f) return

        val save = canvas.save()
        canvas.translate(rect.left, rect.top)
        val w = rect.width()
        val h = rect.height()
        rect.set(0f, 0f, w, h)

        val m = min(w, h)
        val r = cornerRadius(m, p)
        path.reset()
        path.addRoundRect(rect, r, r, Path.Direction.CW)

        val material = look.material
        val fill = look.fill
        val pressed = look.pressedFill
        val dark = look.dark ?: (fill == null || android.graphics.Color.alpha(fill.primary) < 13 ||
                Color(fill.primary).luminance() < 0.4f)

        drawShadows(canvas, w, h, r, p, dark)

        when (material) {
            SkinMaterial.Solid, SkinMaterial.Neumorph -> {
                fill?.let { fillPath(canvas, it, 1f, w, h) }
                pressed?.let { fillPath(canvas, it, pc, w, h) }
                if (material == SkinMaterial.Neumorph && look.borderWidthDp == null) {
                    val shadowColor = look.shadowColor ?: neumorphShadow(dark)
                    val edge = LinearGradient(
                        0f, 0f, w, h,
                        intArrayOf(
                            withAlpha(0xFFFFFFFF.toInt(), if (dark) 0.07f else 0.8f), 0,
                            withAlpha(shadowColor, alphaOf(shadowColor) * if (dark) 0.5f else 0.55f)
                        ),
                        null, Shader.TileMode.CLAMP
                    )
                    strokePath(canvas, 0, dp(1f), 1f - 0.6f * pc, edge)
                }
            }
            SkinMaterial.Outline, SkinMaterial.None -> {
                fill?.let { fillPath(canvas, it, 1f, w, h) }
                pressed?.let { fillPath(canvas, it, pc * if (material == SkinMaterial.None) 0.6f else 0.4f, w, h) }
            }
            SkinMaterial.Glass -> drawGlass(canvas, look.glass ?: GlassLook(), w, h, pc, dark)
            SkinMaterial.Bevel -> if (r < 0.5f) {
                drawPixelBevel(canvas, w, h, pc)
                canvas.restoreToCount(save)
                return
            } else {
                drawBevel(canvas, w, h, pc)
            }
        }

        val bw = look.borderWidthDp ?: if (material == SkinMaterial.Outline) 1.5f else 0f
        if (bw > 0f && look.border != null) {
            val width = dp(bw)
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
            paint.colorFilter = colorFilter
            when (look.borderStyle) {
                BorderStyle.Dots -> {
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.pathEffect = DashPathEffect(floatArrayOf(0.01f, width * 2.4f), 0f)
                }
                BorderStyle.Dashed -> paint.pathEffect = DashPathEffect(floatArrayOf(width * 3f, width * 2f), 0f)
                BorderStyle.Solid -> {}
            }
            val shader = shaderFor(look.border, w, h)
            if (shader != null) {
                paint.shader = shader
                paint.alpha = alphaOverride
            } else {
                paint.color = look.border.primary
                paint.alpha = alphaOf255(look.border.primary)
            }
            canvas.drawPath(path, paint)
        }

        canvas.restoreToCount(save)
    }

    // ---------------------------------------------------------------- shadows and glow

    private fun neumorphShadow(dark: Boolean) = withAlpha(0xFF000000.toInt(), if (dark) 0.55f else 0.22f)

    private fun drawShadows(canvas: Canvas, w: Float, h: Float, r: Float, p: Float, dark: Boolean) {
        // Blurred shadows on arbitrary paths need hardware support for shadow layers (Android 9+)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val material = look.material
        val shadow = look.shadowDp ?: if (material == SkinMaterial.Neumorph) 7f else 0f
        val glow = look.glow
        if (shadow <= 0f && glow == null) return

        val pad = (dp(shadow) * 2.5f + dp(12f) * 2f).coerceAtLeast(1f)
        if (p < 0.01f) {
            // At rest: cached bitmap of the shadows
            val key = listOf(w.roundToInt(), h.roundToInt(), r.roundToInt(), dark)
            val bmp = shadowCache.getOrPut(key) {
                if (shadowCache.size > 8) shadowCache.clear()
                val bw = (w + 2 * pad).roundToInt().coerceAtLeast(1)
                val bh = (h + 2 * pad).roundToInt().coerceAtLeast(1)
                Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    c.translate(pad, pad)
                    paintShadows(c, 0f, shadow, glow, dark)
                }
            }
            paint.reset()
            paint.alpha = alphaOverride
            canvas.drawBitmap(bmp, -pad, -pad, paint)
        } else {
            paintShadows(canvas, p.coerceIn(0f, 1f), shadow, glow, dark)
        }
    }

    private fun paintShadows(canvas: Canvas, p: Float, shadow: Float, @ColorInt glow: Int?, dark: Boolean) {
        val material = look.material
        if (shadow > 0f) {
            val blur = dp(shadow) * (1f - 0.5f * p)
            val off = dp(look.shadowYDp ?: (shadow * 0.45f)) * (1f - 0.7f * p)
            if (material == SkinMaterial.Neumorph) {
                shadowLayer(canvas, blur, off, off, look.shadowColor ?: neumorphShadow(dark))
                shadowLayer(canvas, blur, -off, -off, withAlpha(0xFFFFFFFF.toInt(), if (dark) 0.11f else 0.75f))
            } else {
                shadowLayer(canvas, blur, 0f, off, look.shadowColor ?: withAlpha(0xFF000000.toInt(), 0.3f))
            }
        }
        if (glow != null) {
            val k = if (material == SkinMaterial.Outline) 0.55f + 0.45f * p else p
            if (k > 0.01f) shadowLayer(canvas, dp(12f), 0f, 0f, withAlpha(glow, alphaOf(glow) * k))
        }
    }

    /** Draws only the shadow of [path], outside of it. */
    private fun shadowLayer(canvas: Canvas, blur: Float, dx: Float, dy: Float, @ColorInt color: Int) {
        if (blur <= 0.5f || android.graphics.Color.alpha(color) < 3) return
        val s = canvas.save()
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) canvas.clipOutPath(path) else canvas.clipPath(path, Region.Op.DIFFERENCE)
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.BLACK
        paint.setShadowLayer(blur, dx, dy, color)
        canvas.drawPath(path, paint)
        paint.clearShadowLayer()
        canvas.restoreToCount(s)
    }

    // ---------------------------------------------------------------- materials

    private fun drawBevel(canvas: Canvas, w: Float, h: Float, p: Float) {
        look.fill?.let { fillPath(canvas, it, 1f, w, h) }
        look.pressedFill?.let { fillPath(canvas, it, p, w, h) }
        val b = dp(look.bevelDp)
        val inverted = p > 0.5f
        val light = withAlpha(0xFFFFFFFF.toInt(), 0.42f)
        val darkC = withAlpha(0xFF000000.toInt(), 0.38f)
        val tl = if (inverted) darkC else light
        val br = if (inverted) light else darkC
        val s = canvas.save()
        canvas.clipPath(path)
        rectFill(canvas, tl, 0f, 0f, w, b)
        rectFill(canvas, tl, 0f, 0f, b, h)
        rectFill(canvas, br, 0f, h - b, w, h)
        rectFill(canvas, br, w - b, 0f, w, h)
        canvas.restoreToCount(s)
    }

    /** Square pixel button: everything aligned to whole pixels, no anti-aliasing. */
    private fun drawPixelBevel(canvas: Canvas, w0: Float, h0: Float, p: Float) {
        val w = w0.roundToInt().toFloat()
        val h = h0.roundToInt().toFloat()
        if (w < 2f || h < 2f) return
        path.reset()
        path.addRect(0f, 0f, w, h, Path.Direction.CW)
        look.fill?.let { fillPath(canvas, it, 1f, w, h) }
        look.pressedFill?.let { fillPath(canvas, it, p, w, h) }

        var l = 0f; var t = 0f; var r = w; var btm = h
        val bw = look.borderWidthDp ?: 0f
        if (bw > 0f && look.border != null) {
            val bpx = max(1f, dp(bw).roundToInt().toFloat())
            val c = look.border.primary
            rectFill(canvas, c, 0f, 0f, w, bpx)
            rectFill(canvas, c, 0f, h - bpx, w, h)
            rectFill(canvas, c, 0f, bpx, bpx, h - bpx)
            rectFill(canvas, c, w - bpx, bpx, w, h - bpx)
            l += bpx; t += bpx; r -= bpx; btm -= bpx
        }
        val b = max(1f, dp(look.bevelDp).roundToInt().toFloat())
        if (r - l <= 2 * b || btm - t <= 2 * b) return
        val inverted = p > 0.5f
        val light = withAlpha(0xFFFFFFFF.toInt(), 0.38f)
        val shade = withAlpha(0xFF000000.toInt(), 0.34f)
        val tl = if (inverted) shade else light
        val br = if (inverted) light else shade
        rectFill(canvas, tl, l, t, r - b, t + b)
        rectFill(canvas, tl, l, t + b, l + b, btm - b)
        rectFill(canvas, br, l, btm - b, r, btm)
        rectFill(canvas, br, r - b, t, r, btm - b)
    }

    private fun drawGlass(canvas: Canvas, g: GlassLook, w: Float, h: Float, p: Float, dark: Boolean) {
        // Tint
        val fill = look.fill
        if (fill != null) fillPath(canvas, fill, 1f, w, h)
        else fillPath(canvas, SkinFill.Solid(g.tint ?: withAlpha(0xFFFFFFFF.toInt(), if (dark) 0.08f else 0.22f)), 1f, w, h)

        // Frost: there is no blurred backdrop behind the keys, so keep a minimum haze
        val frost = max(g.frost, 0.35f)
        val k = if (dark) 0.55f else 1f
        strokeOrFillGradient(canvas, LinearGradient(
            0f, 0f, 0f, h,
            withAlpha(0xFFFFFFFF.toInt(), 0.26f * frost * k), withAlpha(0xFFFFFFFF.toInt(), 0.12f * frost * k),
            Shader.TileMode.CLAMP
        ))

        if (g.grain > 0.01f) {
            paint.reset()
            paint.isAntiAlias = true
            paint.shader = BitmapShader(PatternTiles.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            paint.alpha = (255 * (g.grain * if (dark) 0.7f else 0.9f).coerceAtMost(1f) * alphaOverride / 255f).roundToInt()
            canvas.drawPath(path, paint)
        }

        // Lens edge
        val lens = g.refraction
        if (lens > 0.01f) {
            val edge = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    withAlpha(0xFFFFFFFF.toInt(), 0.55f * lens), 0,
                    withAlpha(0xFF000000.toInt(), (if (dark) 0.4f else 0.25f) * lens)
                ),
                null, Shader.TileMode.CLAMP
            )
            val s = canvas.save()
            canvas.clipPath(path)
            val sw = min(w, h) * 0.6f * lens
            for (i in 1..3) strokePath(canvas, 0, sw * i / 3f, 0.4f, edge)
            canvas.restoreToCount(s)
        }

        look.pressedFill?.let { fillPath(canvas, it, 0.55f * p, w, h) }

        val hl = g.highlight
        if (hl > 0f) {
            strokeOrFillGradient(canvas, LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(withAlpha(0xFFFFFFFF.toInt(), 0.38f * hl), 0, 0, withAlpha(0xFFFFFFFF.toInt(), 0.12f * hl)),
                floatArrayOf(0f, 0.42f, 0.85f, 1f), Shader.TileMode.CLAMP
            ))
            strokeOrFillGradient(canvas, RadialGradient(
                w * 0.3f, h * 0.12f, (min(w, h) * 0.9f).coerceAtLeast(1f),
                withAlpha(0xFFFFFFFF.toInt(), 0.2f * hl), 0, Shader.TileMode.CLAMP
            ))
        }

        if (!dark) strokePath(canvas, withAlpha(0xFF1B2A4A.toInt(), 0.13f), dp(1f))
        val rim = g.rim
        if (rim > 0f) {
            strokePath(canvas, 0, dp(1.25f), 1f, LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    withAlpha(0xFFFFFFFF.toInt(), 0.9f * rim), withAlpha(0xFFFFFFFF.toInt(), 0.12f * rim),
                    withAlpha(0xFFFFFFFF.toInt(), 0.02f), withAlpha(0xFFFFFFFF.toInt(), 0.5f * rim)
                ),
                null, Shader.TileMode.CLAMP
            ))
        }
    }

    private fun strokeOrFillGradient(canvas: Canvas, shader: Shader) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.shader = shader
        paint.alpha = alphaOverride
        canvas.drawPath(path, paint)
    }

    private fun rectFill(canvas: Canvas, @ColorInt color: Int, l: Float, t: Float, r: Float, b: Float) {
        paint.reset()
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = alphaOf255(color)
        canvas.drawRect(l, t, r, b, paint)
    }

    private fun alphaOf255(@ColorInt c: Int) = android.graphics.Color.alpha(c) * alphaOverride / 255

    override fun setAlpha(alpha: Int) {
        alphaOverride = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        this.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getPadding(padding: Rect): Boolean {
        padding.set(0, 0, 0, 0)
        return false
    }

    companion object {
        /** Plain Expressive key: solid fill that blends to [pressedColor] and morphs by [fractions]. */
        fun simple(
            @ColorInt color: Int,
            @ColorInt pressedColor: Int,
            fractions: ExpressiveShapeFractions,
            density: Float,
            roundness: Float = 1f,
            maxRestRadiusDp: Float? = null,
        ) = ExpressiveKeyDrawable(
            KeyLook(
                fill = SkinFill.Solid(color),
                pressedFill = SkinFill.Solid(pressedColor),
                fractions = fractions,
                maxRestRadiusDp = maxRestRadiusDp,
            ),
            density, roundness
        )
    }
}

internal fun alphaOf(@ColorInt c: Int): Float = android.graphics.Color.alpha(c) / 255f

@ColorInt
internal fun withAlpha(@ColorInt c: Int, alpha: Float): Int =
    ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or (c and 0x00FFFFFF)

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

    @JvmOverloads
    fun progressFor(
        key: Key,
        now: Long = SystemClock.uptimeMillis(),
        pressStiffness: Float = PRESS_STIFFNESS,
        releaseStiffness: Float = RELEASE_STIFFNESS,
        releaseDamping: Float = RELEASE_DAMPING,
    ): Float {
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
            spring(s.from, target, t, stiffness = pressStiffness, dampingRatio = 1f)
        } else {
            spring(s.from, target, t, stiffness = releaseStiffness, dampingRatio = releaseDamping)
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
