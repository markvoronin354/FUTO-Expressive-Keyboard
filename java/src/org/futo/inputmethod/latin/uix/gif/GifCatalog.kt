package org.futo.inputmethod.latin.uix.gif

/*
 * GIFs from the web. KLIPY (a free, Tenor-compatible replacement for the closed Tenor API) or GIPHY, with
 * the user's own key from settings: no key is baked into the app. Without any key a small built-in
 * selection (direct GIPHY links) is shown.
 *
 * Ported from Expressive Keyboard (MIT), EK:KeyboardData.kt (GifCatalog, GifImageLoader).
 *
 * Privacy: searching sends the search words (and your IP address) to KLIPY or GIPHY. Nothing is requested
 * until the GIF panel is opened.
 */

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.stringPreferencesKey
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.uix.SettingsKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

val GifKlipyKey = SettingsKey(stringPreferencesKey("gif_klipy_key"), "")
val GifGiphyKey = SettingsKey(stringPreferencesKey("gif_giphy_key"), "")

@Immutable
data class GifResult(val id: String, val title: String, val previewUrl: String, val fullGifUrl: String, val category: String)

/** One page of results: GIFs and where to continue from (null: nothing more). */
@Immutable
data class GifPage(val items: List<GifResult>, val next: String?, val error: String? = null)

object GifImageLoader {
    @Volatile private var loader: ImageLoader? = null

    fun get(context: Context): ImageLoader = loader ?: synchronized(this) {
        loader ?: ImageLoader.Builder(context.applicationContext)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
            }
            .crossfade(true)
            .build()
            .also { loader = it }
    }
}

object GifCatalog {
    /** Label to search words ("" is the service's trending list). */
    val categories: List<Pair<String, String>> = listOf(
        "🔥 Top" to "",
        "👋 Hello" to "hello",
        "😂 Funny" to "lol funny",
        "❤️ Love" to "love",
        "👍 Yes" to "yes",
        "🙅 No" to "no",
        "🙏 Thanks" to "thank you",
        "😢 Sad" to "sad",
        "😮 Wow" to "wow",
        "🎉 Party" to "party celebrate",
        "💃 Dance" to "dance",
        "😎 Memes" to "meme",
        "🐱 Cats" to "cute cat",
        "🐶 Dogs" to "cute dog",
        "🤔 Hmm" to "thinking",
        "😴 Sleepy" to "sleepy tired"
    )

    private fun g(id: String, title: String, cat: String): GifResult {
        val url = "https://media.giphy.com/media/$id/giphy.gif"
        return GifResult(id, title, url, url, cat)
    }

    private val builtIn = listOf(
        g("Ju7l5y9osyymQ", "Rickroll Dance", "💃 Dance"),
        g("3o7abKhOpu0NwenH3O", "Awesome Thumbs Up", "👍 Yes"),
        g("l0MYt5jPR6QX5pnqM", "Party Celebration", "🎉 Party"),
        g("26ufdipQqU2lhNA4g", "Mind Blown Galaxy", "😮 Wow"),
        g("xT5LMHxhOfscxPfIfm", "Homer Simpson Yes", "👍 Yes"),
        g("5GoVLqeAOo6PK", "Excited Jonah Hill", "😮 Wow"),
        g("QMHoU66sBXqqLqYvGO", "This Is Fine Dog", "😎 Memes"),
        g("YnkMcHgNIMW4Yfmjxr", "Stonks Up", "😎 Memes"),
        g("a93jwI0wkWTQs", "Homer Backing Into Bushes", "😎 Memes"),
        g("3o7527pa7qs9kCG78A", "Confused Dog", "🤔 Hmm"),
        g("d3mlE7uhX8KFgEmY", "Smart Thinking", "🤔 Hmm"),
        g("10UeedrT5MIfPG", "Laughing Hysterically", "😂 Funny"),
        g("pUeXcg80cO8I8", "Michael Jackson Popcorn", "😂 Funny"),
        g("7rj2ZgttvgomY", "Slow Clap Applause", "🎉 Party"),
        g("JIX9t2j0ZTN9S", "Hacker Cat Typing", "🐱 Cats"),
        g("MDJ9IbxxvDUQM", "Cat Sending Love Kiss", "🐱 Cats"),
        g("VbnUQpnihPSIgIXuZv", "Computer Cat Glasses", "🐱 Cats"),
        g("3M4NpbLCTxBqU", "Warm Ghost Hug", "❤️ Love"),
        g("l4pTdcifPZLpDjL1e", "Sending Big Love Hearts", "❤️ Love")
    )

    /** The built-in selection, by category or by words of the title. */
    fun fallback(category: String, query: String = ""): List<GifResult> {
        val q = query.trim().lowercase()
        if (q.isNotEmpty()) return builtIn.filter { g -> q.split(' ').any { it.isNotBlank() && g.title.lowercase().contains(it) } }
        return builtIn.filter { it.category == category }.ifEmpty { builtIn }
    }

    /** Can we search the web at all? */
    fun online(klipyKey: String, giphyKey: String) = klipyKey.isNotBlank() || giphyKey.isNotBlank()

    private const val PAGE = 30

    suspend fun fetch(category: String, query: String, next: String?, klipyKey: String, giphyKey: String): GifPage =
        withContext(Dispatchers.IO) {
            val klipy = klipyKey.trim()
            val giphy = giphyKey.trim()
            if (klipy.isBlank() && giphy.isBlank()) {
                return@withContext GifPage(if (next == null) fallback(category, query) else emptyList(), null)
            }
            val r = if (klipy.isNotBlank()) runCatching { klipy(klipy, category, query, next) } else null
            if (r != null && r.isSuccess && r.getOrThrow().items.isNotEmpty()) return@withContext r.getOrThrow()
            val g = if (giphy.isNotBlank()) runCatching { giphy(giphy, category, query, next) } else null
            if (g != null && g.isSuccess) return@withContext g.getOrThrow()
            val err = (g?.exceptionOrNull() ?: r?.exceptionOrNull())?.message ?: "no answer"
            GifPage(if (next == null) fallback(category, query) else emptyList(), null, err)
        }

    private fun InputStream.readLimited(limit: Int = 2_000_000): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < limit) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }

    private fun get(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("User-Agent", "FUTOExpressiveKeyboard")
        }
        try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.readLimited().orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun locale(): String = Locale.getDefault().let { "${it.language}_${it.country.ifEmpty { it.language.uppercase() }}" }

    /** KLIPY in Tenor v2 format: results[].media_formats.{tinygif, gif...}; continue with the "next" field. */
    private fun klipy(key: String, category: String, query: String, next: String?): GifPage {
        val k = URLEncoder.encode(key, "UTF-8")
        val base = if (query.isBlank()) "https://api.klipy.com/v2/featured?key=$k"
        else "https://api.klipy.com/v2/search?key=$k&q=${URLEncoder.encode(query, "UTF-8")}"
        val url = "$base&limit=$PAGE&client_key=futo_expressive_keyboard&contentfilter=medium&locale=${locale()}" +
            "&media_filter=tinygif,gif,mediumgif" + (next?.let { "&pos=" + URLEncoder.encode(it, "UTF-8") } ?: "")
        val root = get(url)
        val results = root.optJSONArray("results") ?: JSONArray()
        val items = (0 until results.length()).mapNotNull { i ->
            val item = results.optJSONObject(i) ?: return@mapNotNull null
            val f = item.optJSONObject("media_formats") ?: return@mapNotNull null
            fun u(name: String) = f.optJSONObject(name)?.optString("url").orEmpty()
            val preview = u("tinygif").ifEmpty { u("nanogif") }.ifEmpty { u("gif") }
            val full = u("mediumgif").ifEmpty { u("gif") }.ifEmpty { preview }
            if (preview.isEmpty()) null
            else GifResult(item.optString("id", "k$i"), item.optString("content_description", item.optString("title", "GIF")), preview, full, category)
        }
        val nxt = root.optString("next").takeIf { it.isNotBlank() && it != "0" && items.isNotEmpty() }
        return GifPage(items, nxt)
    }

    /** GIPHY: continue with an offset, preview is fixed_width_downsampled. */
    private fun giphy(key: String, category: String, query: String, next: String?): GifPage {
        val k = URLEncoder.encode(key, "UTF-8")
        val offset = next?.toIntOrNull() ?: 0
        val lang = Locale.getDefault().language
        val url = if (query.isBlank()) "https://api.giphy.com/v1/gifs/trending?api_key=$k&limit=$PAGE&offset=$offset&rating=pg-13"
        else "https://api.giphy.com/v1/gifs/search?api_key=$k&q=${URLEncoder.encode(query, "UTF-8")}&limit=$PAGE&offset=$offset&rating=pg-13&lang=$lang"
        val root = get(url)
        val data = root.optJSONArray("data") ?: JSONArray()
        val items = (0 until data.length()).mapNotNull { i ->
            val item = data.getJSONObject(i)
            val images = item.optJSONObject("images")
            val preview = images?.optJSONObject("fixed_width_downsampled")?.optString("url")
                ?: images?.optJSONObject("fixed_height")?.optString("url").orEmpty()
            val full = images?.optJSONObject("downsized")?.optString("url")
                ?: images?.optJSONObject("original")?.optString("url") ?: preview
            if (preview.isNullOrEmpty()) null
            else GifResult(item.optString("id", "g$i"), item.optString("title", "GIF"), preview, full, category)
        }
        val p = root.optJSONObject("pagination")
        val total = p?.optInt("total_count", 0) ?: 0
        val end = offset + (p?.optInt("count", items.size) ?: items.size)
        return GifPage(items, if (items.isNotEmpty() && end < total && end < 4999) end.toString() else null)
    }
}
