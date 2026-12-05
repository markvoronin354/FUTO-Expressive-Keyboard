package org.futo.inputmethod.latin.uix.theme

/*
 * A photo from the gallery behind the keys, on top of any theme or design, with dim, blur, fit, zoom and
 * position, plus key opacity so it shows through. Ported from Expressive Keyboard (MIT), EK:KeyboardPhoto.kt
 * (PhotoFit, PhotoFrame, backgroundFrame, drawKeyboardPhoto, blurPhotoOnce).
 */

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PhotoFit(@StringRes val title: Int) {
    Cover(R.string.theme_settings_photo_fit_cover),
    Fit(R.string.theme_settings_photo_fit_fit),
    Stretch(R.string.theme_settings_photo_fit_stretch),
}

/** 0 = no photo; otherwise bumped on every import so caches reload. */
val PhotoVersionSetting = SettingsKey(longPreferencesKey("expressivePhotoVersion"), 0L)
val PhotoDimSetting = SettingsKey(floatPreferencesKey("expressivePhotoDim"), 0.35f)
val PhotoBlurSetting = SettingsKey(floatPreferencesKey("expressivePhotoBlur"), 0f)
val PhotoFitSetting = SettingsKey(stringPreferencesKey("expressivePhotoFit"), PhotoFit.Cover.name)
val PhotoZoomSetting = SettingsKey(floatPreferencesKey("expressivePhotoZoom"), 1f)
val PhotoOffsetYSetting = SettingsKey(floatPreferencesKey("expressivePhotoOffsetY"), 0f)
/** Opacity of skinned keys (1 = opaque); lets a photo show through. */
val KeyOpacitySetting = SettingsKey(floatPreferencesKey("expressiveKeyOpacity"), 1f)

fun photoFitOf(value: String) = PhotoFit.entries.firstOrNull { it.name == value } ?: PhotoFit.Cover

object KeyboardPhotos {
    private const val PHOTO_FILE = "expressive_keyboard_photo.jpg"
    private const val MAX_SIDE = 1600

    fun file(context: Context) = File(context.filesDir, PHOTO_FILE)

    /** Decodes, downsizes and stores a picked photo. Call off the main thread. */
    fun import(context: Context, uri: Uri): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return false
        file(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        true
    }.getOrDefault(false)

    fun remove(context: Context) {
        file(context).delete()
    }

    fun load(context: Context): Bitmap? = runCatching {
        file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }.getOrNull()

    /** Cheap box blur on a small copy: the result is scaled up when drawn, which smooths it further. */
    fun blurred(bitmap: Bitmap, strength: Float): Bitmap {
        val scale = (144f / max(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val sampled = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(sampled).drawBitmap(bitmap, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        val pixels = IntArray(width * height)
        val scratch = IntArray(pixels.size)
        sampled.getPixels(pixels, 0, width, 0, 0, width, height)
        val radius = (strength / 24f * 9f).roundToInt().coerceAtLeast(1)
        val count = 2 * radius + 1
        fun pass(source: IntArray, target: IntArray, horizontal: Boolean) {
            for (y in 0 until height) for (x in 0 until width) {
                var a = 0; var r = 0; var g = 0; var b = 0
                for (offset in -radius..radius) {
                    val sx = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                    val sy = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                    val color = source[sy * width + sx]
                    a += color ushr 24
                    r += (color ushr 16) and 255
                    g += (color ushr 8) and 255
                    b += color and 255
                }
                target[y * width + x] = (a / count shl 24) or (r / count shl 16) or (g / count shl 8) or (b / count)
            }
        }
        repeat(2) {
            pass(pixels, scratch, horizontal = true)
            pass(scratch, pixels, horizontal = false)
        }
        sampled.setPixels(pixels, 0, width, 0, 0, width, height)
        return sampled
    }
}

/** Where the photo lands in the keyboard area. */
private fun photoBounds(source: Size, area: Size, fit: PhotoFit, zoom: Float, offsetY: Float): androidx.compose.ui.geometry.Rect {
    val scaleX = area.width / source.width
    val scaleY = area.height / source.height
    val scale = when (fit) {
        PhotoFit.Cover -> max(scaleX, scaleY)
        PhotoFit.Fit -> min(scaleX, scaleY)
        PhotoFit.Stretch -> 1f
    }
    val width = (if (fit == PhotoFit.Stretch) area.width else source.width * scale) * zoom
    val height = (if (fit == PhotoFit.Stretch) area.height else source.height * scale) * zoom
    val left = (area.width - width) / 2f
    val top = (area.height - height + area.height * offsetY) / 2f
    return androidx.compose.ui.geometry.Rect(left, top, left + width, top + height)
}

private fun DrawScope.drawPhoto(image: ImageBitmap, fit: PhotoFit, zoom: Float, offsetY: Float) {
    val bounds = photoBounds(Size(image.width.toFloat(), image.height.toFloat()), size, fit, zoom, offsetY)
    clipRect(right = size.width, bottom = size.height) {
        drawImage(
            image,
            dstOffset = IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()),
            dstSize = IntSize(bounds.width.roundToInt().coerceAtLeast(1), bounds.height.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium
        )
    }
}

/**
 * Draws the user's photo behind the keyboard, dimmed with [dimColor]. Returns false (and draws nothing)
 * when no photo is set, so the caller can draw the theme background instead.
 */
@Composable
fun BoxScope.keyboardPhotoBackground(dimColor: Color): Boolean {
    val context = LocalContext.current
    val version = useDataStoreValue(PhotoVersionSetting)
    if (version == 0L) return false
    val dim = useDataStoreValue(PhotoDimSetting)
    val blur = useDataStoreValue(PhotoBlurSetting)
    val fit = photoFitOf(useDataStoreValue(PhotoFitSetting))
    val zoom = useDataStoreValue(PhotoZoomSetting)
    val offsetY = useDataStoreValue(PhotoOffsetYSetting)

    val image by produceState<ImageBitmap?>(null, version, blur) {
        value = withContext(Dispatchers.IO) {
            KeyboardPhotos.load(context)?.let { if (blur > 0.5f) KeyboardPhotos.blurred(it, blur) else it }?.asImageBitmap()
        }
    }
    val img = image ?: return false

    Canvas(Modifier.matchParentSize()) {
        drawRect(dimColor.copy(alpha = 1f))
        drawPhoto(img, fit, zoom, offsetY)
        if (dim > 0f) drawRect(dimColor.copy(alpha = dim.coerceIn(0f, 0.9f)))
    }
    return true
}
