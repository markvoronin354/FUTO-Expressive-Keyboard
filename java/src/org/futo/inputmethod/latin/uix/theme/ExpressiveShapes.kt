package org.futo.inputmethod.latin.uix.theme

/*
 * Material 3 Expressive shapes. Ported from Expressive Keyboard (MIT), EK:ExpressiveShapes.kt
 * (ExpressiveShapePreset, ShapeAmount, buildWavyPath, WavyShape, wavyBackground) and the cookie button
 * in EK:KeyboardSurfaces.kt.
 */

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

/** How many expressive shapes the UI uses. */
enum class ShapeAmount(@StringRes val title: Int) {
    /** Accent buttons and decorations (key popups, tiles). */
    Full(R.string.theme_settings_shapes_full),
    /** Only the main accent buttons; the rest stays round. */
    Accents(R.string.theme_settings_shapes_accents),
    /** No expressive shapes. */
    None(R.string.theme_settings_shapes_none),
}

val ShapeAmountSetting = SettingsKey(stringPreferencesKey("expressiveShapeAmount"), ShapeAmount.Full.name)
val AccentShapeSetting = SettingsKey(stringPreferencesKey("expressiveAccentShape"), ExpressiveShape.Cookie12.name)

fun shapeAmountOf(value: String): ShapeAmount = ShapeAmount.entries.firstOrNull { it.name == value } ?: ShapeAmount.Full
fun accentShapeOf(value: String): ExpressiveShape = ExpressiveShape.entries.firstOrNull { it.name == value } ?: ExpressiveShape.Cookie12

/** Shapes offered for accents: compact, roughly round MaterialShapes that work behind an icon or a letter. */
enum class ExpressiveShape(val polygon: () -> RoundedPolygon) {
    Cookie12({ MaterialShapes.Cookie12Sided }),
    Sunny({ MaterialShapes.Sunny }),
    Flower({ MaterialShapes.Flower }),
    Clover4({ MaterialShapes.Clover4Leaf }),
    Cookie6({ MaterialShapes.Cookie6Sided }),
    Cookie7({ MaterialShapes.Cookie7Sided }),
    Cookie9({ MaterialShapes.Cookie9Sided }),
    Clover8({ MaterialShapes.Clover8Leaf }),
    SoftBurst({ MaterialShapes.SoftBurst }),
    VerySunny({ MaterialShapes.VerySunny }),
    Puffy({ MaterialShapes.Puffy }),
    Gem({ MaterialShapes.Gem }),
    Pentagon({ MaterialShapes.Pentagon }),
    Square({ MaterialShapes.Square }),
    Circle({ MaterialShapes.Circle }),
}

/** Normalized (0..1) shape paths, built once per shape. */
private val unitPaths = ConcurrentHashMap<ExpressiveShape, Path>()

private fun unitPath(shape: ExpressiveShape): Path = unitPaths.getOrPut(shape) {
    Path().also { p ->
        runCatching { shape.polygon().normalized().toPath(p) }
            .onFailure { p.reset(); p.addOval(0f, 0f, 1f, 1f, Path.Direction.CW) }
    }
}

private val shapeMatrix = ThreadLocal.withInitial { Matrix() }

/** [shape] scaled to a circle of [radius] around ([cx], [cy]), written into [out]. */
fun buildShapePath(shape: ExpressiveShape, cx: Float, cy: Float, radius: Float, out: Path = Path()): Path {
    out.reset()
    val m = shapeMatrix.get()!!
    m.setScale(radius * 2f, radius * 2f)
    m.postTranslate(cx - radius, cy - radius)
    unitPath(shape).transform(m, out)
    return out
}

/** Compose shape fitted to the smaller side. */
class ExpressiveComposeShape(private val shape: ExpressiveShape) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(
            buildShapePath(shape, size.width / 2f, size.height / 2f, min(size.width, size.height) / 2f).asComposePath()
        )
}

/** Shape background, optionally rotating (read at draw time only). */
fun Modifier.expressiveShapeBackground(shape: ExpressiveShape, color: Color, rotation: () -> Float = { 0f }): Modifier =
    this.drawWithCache {
        val path = buildShapePath(shape, size.width / 2f, size.height / 2f, min(size.width, size.height) / 2f).asComposePath()
        onDrawBehind {
            rotate(rotation(), center) { drawPath(path, color) }
        }
    }

/** The accent shape to use for main accent buttons, or null when shapes are off. */
@androidx.compose.runtime.Composable
fun accentShapeOrNull(): ExpressiveShape? {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return ExpressiveShape.Cookie12
    val amount = shapeAmountOf(org.futo.inputmethod.latin.uix.settings.useDataStoreValue(ShapeAmountSetting))
    val shape = accentShapeOf(org.futo.inputmethod.latin.uix.settings.useDataStoreValue(AccentShapeSetting))
    return if (amount == ShapeAmount.None) null else shape
}

/** Shape behind a key preview letter: fitted to the smaller side, centered. */
class ExpressiveShapeDrawable(
    private val shape: ExpressiveShape,
    @ColorInt private val color: Int,
    /** Fraction of the smaller side the shape occupies. */
    private val scale: Float = 1f,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val r = min(b.width(), b.height()) / 2f * scale
        buildShapePath(shape, b.exactCenterX(), b.exactCenterY(), r, path)
        paint.color = color
        canvas.drawPath(path, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
