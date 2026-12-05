package org.futo.inputmethod.latin.uix.theme

/*
 * Key skins: how each kind of key is drawn (fill, material, border, shadow, glow, glass, bevel, shape).
 * Ported from Expressive Keyboard (MIT), EK:Skins.kt (SkinFill, SkinMaterial, KeyStyle, PatternTiles,
 * drawSkinBackground). Drawing lives in ExpressiveKeyDrawable (ExpressiveKeys.kt).
 */

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SkinMaterial {
    /** Flat fill. */
    Solid,
    /** Fill (optional) with an always-visible border; glow is lit at rest. */
    Outline,
    /** Soft extruded key: dark shadow bottom-right, light shadow top-left, subtle edge. */
    Neumorph,
    /** Raised block: light edge top-left, dark edge bottom-right, inverted when pressed. */
    Bevel,
    /** Frosted glass: tint, frost, grain, highlight and rim. */
    Glass,
    /** No plate; only a press highlight. */
    None,
}

enum class BorderStyle { Solid, Dots, Dashed }

enum class PatternKind { Dots, Pixels, Planks }

sealed interface SkinFill {
    data class Solid(@ColorInt val color: Int) : SkinFill

    /** Linear gradient. [angle] in degrees: 0 = left to right, 90 = top to bottom. */
    data class Gradient(val colors: List<Int>, val angle: Float) : SkinFill

    /**
     * Repeating tile. Dots: dot colors[1] on colors[0]. Pixels: random cells, colors[0] most common.
     * Planks: boards with seams and grain. [cellDp] is the cell size.
     */
    data class Pattern(val kind: PatternKind, val colors: List<Int>, val cellDp: Float, val seed: Int = 0) : SkinFill

    @get:ColorInt
    val primary: Int
        get() = when (this) {
            is Solid -> color
            is Gradient -> colors.first()
            is Pattern -> colors.first()
        }
}

fun solid(@ColorInt c: Long) = SkinFill.Solid(c.toInt())
fun gradient(angle: Float, vararg colors: Long) = SkinFill.Gradient(colors.map { it.toInt() }, angle)

data class GlassLook(
    /** 0..1, top highlight. */
    val highlight: Float = 0.7f,
    /** 0..1, bright rim. */
    val rim: Float = 0.7f,
    /** 0..1, milky haze. */
    val frost: Float = 0f,
    @ColorInt val tint: Int? = null,
    /** 0..1, matte grain. */
    val grain: Float = 0f,
    /** 0..1, lens edge strength. */
    val refraction: Float = 0.5f,
)

/** How one kind of key looks. Unset values fall back to the theme palette. */
data class KeyLook(
    val material: SkinMaterial = SkinMaterial.Solid,
    val fill: SkinFill? = null,
    val pressedFill: SkinFill? = null,
    @ColorInt val text: Int? = null,
    @ColorInt val pressedText: Int? = null,
    val border: SkinFill? = null,
    val borderWidthDp: Float? = null,
    val borderStyle: BorderStyle = BorderStyle.Solid,
    @ColorInt val glow: Int? = null,
    val shadowDp: Float? = null,
    val shadowYDp: Float? = null,
    @ColorInt val shadowColor: Int? = null,
    val bevelDp: Float = 2.5f,
    val insetDp: Float = 0f,
    /** Fixed corner radius at rest / pressed (dp), capped at a third of the shorter side. */
    val radiusDp: Float? = null,
    val pressedRadiusDp: Float? = null,
    /** Used when [radiusDp] is null: radius as a fraction of the shorter side (Expressive shape morph). */
    val fractions: ExpressiveShapeFractions = ExpressiveShapeFractions.Letter,
    /** Upper bound of the resting radius when using [fractions]. */
    val maxRestRadiusDp: Float? = null,
    /** Fully rounded ends, regardless of radius settings. */
    val pill: Boolean = false,
    val glass: GlassLook? = null,
    /** Size of the whole key when fully pressed, used by the "From the design" press animation (1 = default). */
    val pressScale: Float = 1f,
    /** Whether the key reads as dark (affects glass/neumorph highlights); null = from the fill's luminance. */
    val dark: Boolean? = null,
)

data class SkinOrb(@ColorInt val color: Int, val x: Float, val y: Float, val r: Float)

/** Key popup (preview and long-press menu) look. */
data class PopupLook(
    val radiusDp: Float? = null,
    @ColorInt val background: Int? = null,
    @ColorInt val text: Int? = null,
    @ColorInt val pressedBackground: Int? = null,
    @ColorInt val pressedText: Int? = null,
)

/** A complete keyboard skin, as used by a design preset. */
data class KeyboardSkin(
    val background: SkinFill? = null,
    val orbs: List<SkinOrb> = emptyList(),
    val letter: KeyLook,
    val functional: KeyLook = letter,
    val space: KeyLook = letter,
    val action: KeyLook = letter,
    /** Shift (and other sticky keys) when active; null derives it from [action] colors. */
    val stickyOn: KeyLook? = null,
    @ColorInt val shiftText: Int? = null,
    val popup: PopupLook = PopupLook(),
    @ColorInt val gestureTrail: Int? = null,
    /** Plain text suggestions separated by thin dividers instead of rounded chips. */
    val plainChips: Boolean = false,
    /** Look for the action bar's round side buttons; null uses the Expressive accent shape button. */
    val headerButton: KeyLook? = null,
)

// ------------------------------------------------------------------ shaders

/** Pattern tiles are rendered once per pattern and density. */
object PatternTiles {
    private val cache = ConcurrentHashMap<Pair<SkinFill.Pattern, Float>, Bitmap>()

    fun shader(p: SkinFill.Pattern, density: Float): Shader {
        val tile = cache.getOrPut(p to density) {
            if (cache.size > 24) cache.clear()
            render(p, density)
        }
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun render(p: SkinFill.Pattern, density: Float): Bitmap {
        val cell = max(1, (p.cellDp * density).roundToInt())
        val rnd = Random(p.seed.toLong())
        val colors = p.colors
        return when (p.kind) {
            PatternKind.Dots -> {
                val bmp = Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888)
                val cv = Canvas(bmp)
                cv.drawColor(colors[0])
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.getOrElse(1) { android.graphics.Color.WHITE } }
                cv.drawCircle(cell / 2f, cell / 2f, cell * 0.17f, paint)
                bmp
            }
            PatternKind.Planks -> {
                val n = 16
                val px = IntArray(n * n)
                for (row in 0 until n) {
                    val board = row / 4
                    val base = colors[(board + p.seed) % colors.size.coerceAtLeast(1)]
                    for (col in 0 until n) {
                        px[row * n + col] = when {
                            row % 4 == 3 -> shade(base, 0.62f)
                            rnd.nextInt(9) == 0 -> shade(base, 0.86f)
                            (col + board * 5) % 16 == 0 -> shade(base, 0.7f)
                            else -> base
                        }
                    }
                }
                scaleCells(px, n, cell)
            }
            PatternKind.Pixels -> {
                val n = 16
                val px = IntArray(n * n) {
                    val r = rnd.nextInt(100)
                    if (r < 45 || colors.size == 1) colors[0] else colors[1 + rnd.nextInt(colors.size - 1)]
                }
                scaleCells(px, n, cell)
            }
        }
    }

    private fun shade(argb: Int, k: Float): Int {
        val a = argb ushr 24
        val r = (((argb shr 16) and 0xFF) * k).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * k).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * k).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun scaleCells(px: IntArray, n: Int, cell: Int): Bitmap {
        val size = n * cell
        val out = IntArray(size * size)
        for (y in 0 until size) {
            val row = (y / cell) * n
            for (x in 0 until size) out[y * size + x] = px[row + x / cell]
        }
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Fine matte-glass grain: light and dark specks. */
    val grain: Bitmap by lazy {
        val cells = 96
        val cell = 2
        val n = cells * cell
        val rnd = Random(11)
        val noise = IntArray(cells * cells) {
            val v = rnd.nextInt(256)
            val a = rnd.nextInt(80) + 16
            (a shl 24) or (if (v > 128) 0xFFFFFF else 0x000000)
        }
        val px = IntArray(n * n) { i -> noise[(i / n / cell) * cells + (i % n) / cell] }
        Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
    }
}

/** Shader for a fill over a [w]×[h] area at the origin; null for solid fills (use the paint color). */
fun SkinFill.shader(w: Float, h: Float, density: Float): Shader? = when (this) {
    is SkinFill.Solid -> null
    is SkinFill.Pattern -> PatternTiles.shader(this, density)
    is SkinFill.Gradient -> {
        val rad = angle * PI / 180.0
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        val half = (abs(dx) * w + abs(dy) * h) / 2f
        val cx = w / 2f
        val cy = h / 2f
        if (colors.size == 1) {
            LinearGradient(0f, 0f, 0f, 1f, colors[0], colors[0], Shader.TileMode.CLAMP)
        } else {
            LinearGradient(
                cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half,
                colors.toIntArray(), null, Shader.TileMode.CLAMP
            )
        }
    }
}

/** Keyboard background: base fill with soft colored orbs on top, sized to the keyboard area. */
class SkinBackgroundBrush(
    private val base: SkinFill?,
    @ColorInt private val fallback: Int,
    private val orbs: List<SkinOrb>,
    private val density: Float,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        var shader: Shader = (base ?: SkinFill.Solid(fallback)).shader(w, h, density)
            ?: (base ?: SkinFill.Solid(fallback)).primary.let { LinearGradient(0f, 0f, 0f, 1f, it, it, Shader.TileMode.CLAMP) }
        for (o in orbs) {
            val r = (o.r * max(w, h)).coerceAtLeast(1f)
            val orb = RadialGradient(o.x * w, o.y * h, r, o.color, o.color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            shader = ComposeShader(shader, orb, PorterDuff.Mode.SRC_OVER)
        }
        return shader
    }

    override fun equals(other: Any?): Boolean =
        other is SkinBackgroundBrush && other.base == base && other.fallback == fallback && other.orbs == orbs && other.density == density

    override fun hashCode(): Int = ((base.hashCode() * 31 + fallback) * 31 + orbs.hashCode()) * 31 + density.hashCode()
}
