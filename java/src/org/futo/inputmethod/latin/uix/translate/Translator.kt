package org.futo.inputmethod.latin.uix.translate

/*
 * Translation through free web endpoints, tried in turn: the main Google Translate address is blocked or
 * rate-limited for some carriers and countries, so we fall back to the next one.
 *
 * Ported from Expressive Keyboard (MIT), EK:KeyboardData.kt (Translator, EnglishVariants).
 *
 * Privacy: the text is sent to Google Translate (or MyMemory as the last resort) for as long as the
 * translator panel is open and something is typed in it. Nothing is sent from anywhere else.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

object Translator {
    suspend fun translate(text: String, from: String, target: String, hints: List<String> = emptyList()): Result<String> =
        withContext(Dispatchers.IO) {
            val clean = text.trim()
            if (clean.isEmpty()) return@withContext Result.success("")
            // "en-GB" and other English varieties: the service gives English, spelling is adjusted afterwards
            val to = serviceCode(target)
            val src = if (from == "auto") guessSource(clean, to, hints) else from
            var last: Throwable? = null
            for ((attempt, limit) in listOf(::viaGtx to 4500, ::viaDictExt to 1500, ::viaMyMemory to 450)) {
                // Long messages are cut at paragraphs and sentences: the fallbacks accept only hundreds of characters
                val r = runCatching {
                    splitText(clean, limit).joinToString("") { piece ->
                        val trail = piece.takeLastWhile { it.isWhitespace() }
                        attempt(piece.trim(), src, to).trim() + trail
                    }
                }
                val out = r.getOrNull()?.trim()
                if (!out.isNullOrEmpty()) return@withContext Result.success(EnglishVariants.apply(out, target))
                last = r.exceptionOrNull() ?: last
            }
            Result.failure(last ?: IOException("empty translation"))
        }

    /** Cuts text into pieces of at most [max] at paragraphs, sentences and spaces; joined they give the original. */
    internal fun splitText(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text)
        val out = ArrayList<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + max, text.length)
            if (end < text.length) {
                val window = text.substring(start, end)
                val cut = listOf(
                    window.lastIndexOf('\n'), window.lastIndexOf(". "), window.lastIndexOf("! "),
                    window.lastIndexOf("? "), window.lastIndexOf(' ')
                ).firstOrNull { it > max / 3 }
                if (cut != null) end = start + cut + 1
            }
            // Spaces after a piece stay with it, so joining doesn't change the text
            while (end < text.length && text[end].isWhitespace() && text[end] != '\n') end++
            out += text.substring(start, end)
            start = end
        }
        return out
    }

    /** Language code of the picker -> code for the translation service. */
    fun serviceCode(target: String): String = when {
        target.startsWith("en-") -> "en"
        target == "zh" -> "zh-CN"
        target == "zh-tw" -> "zh-TW"
        else -> target
    }

    private val CYRILLIC_LANGS = setOf("ru", "uk", "be", "bg", "sr", "mk", "kk", "ky", "tg", "tt", "ba", "mn")

    /**
     * Guess the source language ourselves when the letters make it clear: Google guesses short words at
     * random. Cyrillic means one of the user's keyboard languages (hints), not any Cyrillic language of the
     * world. If unsure, let the service decide ("auto").
     */
    private fun guessSource(text: String, to: String, hints: List<String>): String {
        val guess = when {
            text.any { it in 'Ѐ'..'ӿ' } -> when {
                text.any { it in "іїєґІЇЄҐ" } -> "uk"
                text.any { it in "ўЎ" } -> "be"
                else -> hints.firstOrNull { it in CYRILLIC_LANGS && it != "uk" && it != "be" } ?: "ru"
            }
            else -> return "auto"
        }
        // Translating into the same language means the text is probably in another one
        return if (guess == to) "auto" else guess
    }

    private fun InputStream.readLimited(limit: Int = 1_000_000): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < limit) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 6000
        readTimeout = 8000
        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
    }

    private fun HttpURLConnection.body(): String = try {
        if (responseCode !in 200..299) throw IOException("HTTP $responseCode")
        inputStream.readLimited()
    } finally {
        disconnect()
    }

    /** Main address; the text goes in the request body so long phrases don't hit the URL length limit. */
    private fun viaGtx(text: String, from: String, to: String): String {
        val conn = open("https://translate.googleapis.com/translate_a/single?client=gtx&sl=$from&tl=$to&dt=t&ie=UTF-8&oe=UTF-8")
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
        conn.outputStream.use { it.write(("q=" + URLEncoder.encode(text, "UTF-8")).toByteArray()) }
        val parts = JSONArray(conn.body()).optJSONArray(0) ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                val p = parts.optJSONArray(i) ?: continue
                if (!p.isNull(0)) append(p.optString(0))
            }
        }
    }

    /** Second Google address (the browser extension's): the answer is [["translation","lang"]] or ["translation"]. */
    private fun viaDictExt(text: String, from: String, to: String): String {
        val raw = open(
            "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=$from&tl=$to&q=" + URLEncoder.encode(text, "UTF-8")
        ).body()
        val root = JSONArray(raw)
        return buildString {
            for (i in 0 until root.length()) {
                when (val v = root.opt(i)) {
                    is String -> append(v)
                    is JSONArray -> append(v.optString(0))
                }
            }
        }
    }

    /** Not Google: MyMemory. It needs the source language, so we guess it from the alphabet. */
    private fun viaMyMemory(text: String, from: String, to: String): String {
        val src = if (from != "auto") from else when {
            text.any { it in 'Ѐ'..'ӿ' } -> if (text.any { it in "іїєґІЇЄҐ" }) "uk" else "ru"
            text.any { it in '一'..'鿿' } -> "zh"
            text.any { it in '぀'..'ヿ' } -> "ja"
            text.any { it in '가'..'힯' } -> "ko"
            text.any { it in '؀'..'ۿ' } -> "ar"
            else -> "en"
        }
        if (src == to) return text
        val raw = open(
            "https://api.mymemory.translated.net/get?langpair=$src%7C$to&q=" + URLEncoder.encode(text, "UTF-8")
        ).body()
        val o = JSONObject(raw)
        if (o.optInt("responseStatus", 200) != 200) return ""
        return o.optJSONObject("responseData")?.optString("translatedText").orEmpty()
    }
}

/**
 * English varieties for the translator. The service gives American English, so British, Australian,
 * Canadian and Indian spelling is produced by replacing words: -or -> -our, -er -> -re, -ize -> -ise, etc.
 */
object EnglishVariants {
    /** Code -> region name. "en" is American, as the service returns it. */
    val CODES = listOf("en", "en-GB", "en-AU", "en-CA", "en-IN")

    private class Rules(
        val our: Boolean, val re: Boolean, val ise: Boolean, val ence: Boolean,
        val ogue: Boolean, val ll: Boolean, val misc: Boolean, val vocab: Boolean
    )

    private val rules = mapOf(
        "en-GB" to Rules(our = true, re = true, ise = true, ence = true, ogue = true, ll = true, misc = true, vocab = true),
        "en-AU" to Rules(our = true, re = true, ise = true, ence = true, ogue = true, ll = true, misc = true, vocab = true),
        "en-IN" to Rules(our = true, re = true, ise = true, ence = true, ogue = true, ll = true, misc = true, vocab = false),
        "en-CA" to Rules(our = true, re = true, ise = false, ence = true, ogue = true, ll = true, misc = true, vocab = false)
    )

    private val OUR = "color favor honor humor labor neighbor behavior flavor harbor rumor savior vapor odor armor rigor vigor valor endeavor clamor tumor parlor splendor".split(' ')
    private val OUR_SUFFIX = listOf("", "s", "ed", "ing", "ful", "less", "able", "ably", "ite", "ites")
    private val IZE = ("organize realize recognize apologize criticize emphasize summarize specialize optimize customize utilize minimize maximize " +
        "authorize categorize centralize finalize generalize legalize memorize normalize personalize prioritize standardize visualize civilize " +
        "colonize modernize harmonize symbolize synchronize hospitalize familiarize materialize mobilize neutralize patronize penalize privatize " +
        "publicize randomize rationalize revolutionize scrutinize socialize stabilize sterilize stigmatize sympathize terrorize theorize " +
        "trivialize vandalize capitalize characterize commercialize computerize criminalize democratize digitize dramatize economize energize " +
        "equalize evangelize fertilize globalize hypothesize idealize immunize industrialize internalize italicize jeopardize localize magnetize " +
        "marginalize monetize naturalize notarize").split(' ')
    private val IZE_SUFFIX = listOf("e", "es", "ed", "ing", "ation", "ations", "er", "ers")
    private val YZE = "analyze paralyze catalyze".split(' ')
    private val RE = "center theater liter fiber caliber somber luster centimeter millimeter kilometer".split(' ')
    private val ENCE = "defense offense pretense".split(' ')
    private val OGUE = "catalog dialog analog".split(' ')
    private val LL = ("traveler travelers traveling traveled canceled canceling labeled labeling modeling modeled fueled fueling signaled signaling " +
        "marveled marveling counselor counselors leveled leveling totaled totaling").split(' ')
    private val MISC = mapOf(
        "gray" to "grey", "jewelry" to "jewellery", "pajamas" to "pyjamas", "aluminum" to "aluminium", "plow" to "plough", "plowed" to "ploughed",
        "mold" to "mould", "skeptic" to "sceptic", "skeptical" to "sceptical", "sulfur" to "sulphur", "cozy" to "cosy", "donut" to "doughnut",
        "donuts" to "doughnuts", "aging" to "ageing", "artifact" to "artefact", "mustache" to "moustache", "maneuver" to "manoeuvre"
    )
    private val VOCAB = mapOf(
        "mom" to "mum", "moms" to "mums", "gotten" to "got", "sidewalk" to "pavement", "sidewalks" to "pavements",
        "vacation" to "holiday", "vacations" to "holidays"
    )

    private val cache = ConcurrentHashMap<String, Pair<Regex, Map<String, String>>>()

    private fun build(code: String): Pair<Regex, Map<String, String>>? {
        val r = rules[code] ?: return null
        val m = LinkedHashMap<String, String>()
        if (r.our) for (w in OUR) for (s in OUR_SUFFIX) m[w + s] = w.dropLast(2) + "our" + s
        if (r.re) for (w in RE) { m[w] = w.dropLast(2) + "re"; m[w + "s"] = w.dropLast(2) + "res" }
        if (r.ise) {
            for (w in IZE) { val st = w.dropLast(1); for (s in IZE_SUFFIX) m[st + s] = st.dropLast(1) + "s" + s }
            for (w in YZE) { val st = w.dropLast(1); for (s in listOf("e", "es", "ed", "ing")) m[st + s] = st.dropLast(1) + "s" + s }
        }
        if (r.ence) for (w in ENCE) { m[w] = w.dropLast(2) + "ce"; m[w + "s"] = w.dropLast(2) + "ces" }
        if (r.ogue) for (w in OGUE) { m[w] = w + "ue"; m[w + "s"] = w + "ues" }
        if (r.ll) for (w in LL) m[w] = ll(w)
        if (r.misc) m.putAll(MISC)
        if (r.vocab) m.putAll(VOCAB)
        val re = Regex("\\b(" + m.keys.sortedByDescending { it.length }.joinToString("|") + ")\\b", RegexOption.IGNORE_CASE)
        return re to m
    }

    /** traveler -> traveller, canceled -> cancelled, counselor -> counsellor. */
    private fun ll(w: String): String = when {
        w.startsWith("counselor") -> w.replaceFirst("counselor", "counsellor")
        w.endsWith("ed") -> w.dropLast(2) + "led"
        w.endsWith("ing") -> w.dropLast(3) + "ling"
        w.endsWith("ers") -> w.dropLast(3) + "lers"
        w.endsWith("er") -> w.dropLast(2) + "ler"
        else -> w
    }

    fun apply(text: String, code: String): String {
        val (re, map) = cache[code] ?: (build(code) ?: return text).also { cache[code] = it }
        return re.replace(text) { mr ->
            val src = mr.value
            val to = map[src.lowercase()] ?: return@replace src
            when {
                src.length > 1 && src.all { !it.isLetter() || it.isUpperCase() } -> to.uppercase()
                src.first().isUpperCase() -> to.replaceFirstChar { it.uppercase() }
                else -> to
            }
        }
    }
}
