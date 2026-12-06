package org.futo.inputmethod.latin.uix.actions.emoji

/*
 * Built-in emoji styles: pictures from 16x16 sprite sheets (64 px cells, 256 emoji per sheet), so no fonts
 * have to be downloaded. The emoji picker draws from them instead of the system font when a style is chosen.
 *
 * Ported from Expressive Keyboard (MIT), EK:Emoji.kt (EmojiCatalog.load index, EmojiStyles). The sheets are
 * Twemoji (CC-BY 4.0), Noto (Apache 2.0), Blob (Apache 2.0) and OpenMoji (CC BY-SA 4.0), see the credits.
 */

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSettingBlocking
import java.io.File
import java.util.BitSet
import java.util.concurrent.ConcurrentHashMap

val EmojiStyleSetting = SettingsKey(stringPreferencesKey("emoji_style"), EmojiStyles.SYSTEM)

class EmojiStyleInfo(val id: String, @StringRes val title: Int)

object EmojiStyles {
    const val SYSTEM = "SYSTEM"
    /** A font file picked by the user. Ported from Expressive Keyboard (MIT), EK:FontRepository.kt */
    const val CUSTOM = "CUSTOM"
    private const val CUSTOM_FONT_FILE = "emoji_font"
    private const val CELL = 64
    private const val GRID = 16
    private const val PER_SHEET = GRID * GRID

    val builtIn: List<EmojiStyleInfo> = listOf(
        EmojiStyleInfo("twemoji", R.string.emoji_style_twemoji),
        EmojiStyleInfo("noto", R.string.emoji_style_noto),
        EmojiStyleInfo("blob", R.string.emoji_style_blob),
        EmojiStyleInfo("openmoji", R.string.emoji_style_openmoji),
    )

    /** The style the picker draws with: refreshed from settings whenever the emoji window opens. */
    @Volatile var current: String = SYSTEM
        private set

    fun isImageStyle(style: String) = builtIn.any { it.id == style }

    /** Emoji (with and without variation selector) -> position in the sprite sheets. */
    @Volatile private var indices: Map<String, Int>? = null
    private val have = ConcurrentHashMap<String, BitSet>()
    private val sheets = object : LruCache<String, Bitmap>(6) {}
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    /** The user's emoji font while that style is chosen, else null. */
    @Volatile var customTypeface: Typeface? = null
        private set
    private var customLoadedAt = 0L
    private var customLoaded: Typeface? = null

    fun customFontFile(context: Context) = File(context.filesDir, CUSTOM_FONT_FILE)

    private fun loadCustom(context: Context): Typeface? {
        val file = customFontFile(context)
        if (!file.isFile) return null
        if (file.lastModified() != customLoadedAt) {
            customLoadedAt = file.lastModified()
            customLoaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
        }
        return customLoaded
    }

    /**
     * Copies a font picked by the user into app storage. Returns false if it isn't a readable font.
     * Call off the main thread.
     */
    fun importCustom(context: Context, uri: Uri): Boolean {
        val tmp = File(context.cacheDir, "$CUSTOM_FONT_FILE.tmp")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            } ?: return false
            // Rejects files that aren't fonts (createFromFile returns DEFAULT or throws on bad data)
            val typeface = Typeface.createFromFile(tmp)
            if (typeface == null ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && typeface == Typeface.DEFAULT)) return false
            tmp.copyTo(customFontFile(context), overwrite = true)
            true
        }.getOrDefault(false).also { tmp.delete() }
    }

    /** Read the chosen style and, if it is a picture style, load the emoji index. Call before showing emoji. */
    fun prepare(context: Context) {
        val style = context.getSettingBlocking(EmojiStyleSetting)
        current = style
        customTypeface = if (style == CUSTOM) loadCustom(context) else null
        if (isImageStyle(style)) {
            loadIndex(context)
            index(context, style)
        }
    }

    private fun loadIndex(context: Context): Map<String, Int> {
        indices?.let { return it }
        synchronized(this) {
            indices?.let { return it }
            val idx = HashMap<String, Int>(8192)
            var n = 0
            runCatching {
                context.assets.open("emoji/emoji.txt").bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (line.isEmpty()) continue
                        // A heading is "#symbols"; the keycap-hash row also starts with "#" but has a tab after it
                        if (line[0] == '#' && line.length > 1 && line.indexOf('\t') < 0 && line[1].isLetter()) continue
                        val p = line.split('\t')
                        if (p.size < 5) continue
                        val emoji = p[0]
                        val variants = if (p[1].isEmpty()) emptyList() else p[1].split(' ')
                        // Optional field: how many sprite slots the tone variants have, or -1 if even the
                        // base emoji was added after the sprite sheets were built
                        val spriteVariants = p.getOrNull(5)?.toIntOrNull() ?: variants.size
                        if (spriteVariants >= 0) {
                            idx[emoji] = n
                            idx.putIfAbsent(emoji.replace("️", ""), n)
                            n++
                        }
                        for ((i, v) in variants.withIndex()) {
                            if (i >= spriteVariants) continue
                            idx[v] = n
                            idx.putIfAbsent(v.replace("️", ""), n)
                            n++
                        }
                    }
                }
            }
            indices = idx
            return idx
        }
    }

    private fun index(context: Context, style: String): BitSet = have.getOrPut(style) {
        val bits = BitSet()
        runCatching {
            val s = context.assets.open("emoji/$style/index.txt").bufferedReader().use { it.readText() }
            for (i in s.indices) if (s[i] == '1') bits.set(i)
        }
        bits
    }

    private fun sheet(context: Context, style: String, sheet: Int): Bitmap? {
        val key = "$style/$sheet"
        synchronized(sheets) { sheets.get(key) }?.let { return it }
        val bitmap = runCatching {
            context.assets.open("emoji/$key.webp").use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        synchronized(sheets) { sheets.put(key, bitmap) }
        return bitmap
    }

    /** Draw [emoji] as a picture over the whole canvas. False: not in this style, draw it as text instead. */
    fun drawStyled(context: Context, emoji: String, canvas: Canvas): Boolean {
        val style = current
        if (!isImageStyle(style)) return false
        val map = indices ?: return false
        val position = map[emoji] ?: map[emoji.replace("️", "")] ?: return false
        if (!index(context, style).get(position)) return false
        val bitmap = sheet(context, style, position / PER_SHEET) ?: return false

        val i = position % PER_SHEET
        val left = (i % GRID) * CELL
        val top = (i / GRID) * CELL
        canvas.drawBitmap(
            bitmap,
            Rect(left, top, left + CELL, top + CELL),
            RectF(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat()),
            paint
        )
        return true
    }
}
