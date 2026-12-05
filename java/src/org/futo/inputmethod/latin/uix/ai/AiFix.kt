package org.futo.inputmethod.latin.uix.ai

/*
 * Text fixing and rewriting through Gemini Nano on the phone or an online service with the user's own key.
 * Ported from Expressive Keyboard (MIT), EK:AiFix.kt. Differences: Claude is called over plain HTTP (no
 * Anthropic SDK), and there is a single custom service instead of a list.
 *
 * Privacy: text only leaves the phone when the user presses an AI action, and only to the service they
 * chose (Gemini Nano never leaves the phone). Callers must not pass text from password fields.
 */

import android.content.Context
import android.os.Build
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.proofreading.Proofreader
import com.google.mlkit.genai.proofreading.ProofreaderOptions
import com.google.mlkit.genai.proofreading.Proofreading
import com.google.mlkit.genai.proofreading.ProofreadingRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Who answered: a built-in service or the custom one. */
data class AiTarget(val provider: AiProvider, val custom: CustomAi? = null) {
    val displayName: String
        get() = custom?.title?.ifBlank { null } ?: when (provider) {
            AiProvider.Auto -> "Auto"
            AiProvider.Nano -> "Gemini Nano"
            AiProvider.Gemini -> "Gemini"
            AiProvider.Claude -> "Claude"
            AiProvider.OpenAI -> "OpenAI"
            AiProvider.Groq -> "Groq"
            AiProvider.OpenRouter -> "OpenRouter"
            AiProvider.LanguageTool -> "LanguageTool"
            AiProvider.Custom -> "Custom service"
        }
}

class AiException(message: String) : Exception(message)

object AiFix {
    const val CLAUDE_MODEL = "claude-haiku-5-5"
    const val GEMINI_MODEL = "gemini-flash-latest"
    const val OPENAI_MODEL = "gpt-4.1-mini"
    const val GROQ_MODEL = "llama-3.3-70b-versatile"
    const val OPENROUTER_MODEL = "openrouter/auto"
    private const val MAX_CHARS = 8000
    private val THINK = Regex("(?s)<think>.*?</think>")

    private val SYSTEM = """
        You fix text typed on a phone keyboard. Correct spelling, typos, grammar, punctuation and capitalization.
        Keep the original language, meaning, tone, slang, emoji, line breaks and formatting. Do not translate,
        shorten, expand, explain or add anything. If the text is already correct, return it unchanged.
        Reply with the corrected text only.
    """.trimIndent()

    private val REWRITE = """
        You are a writing assistant built into a phone keyboard. You get text the user typed and a task.
        Always answer in the same language as the text (never translate unless the task explicitly asks).
        Keep names, numbers, links and facts. Fix typos along the way. No quotes around the answer, no comments,
        no explanations, no alternatives. Reply with the resulting text only.
    """.trimIndent()

    private val CUSTOM_SYSTEM = """
        You are a writing assistant built into a phone keyboard. Follow the user's instruction. If text is given,
        apply the instruction to that text (edit, rewrite, translate, reply to it, whatever is asked); if no text is
        given, write what the instruction asks for. Use the language of the text, or of the instruction if there is
        no text, unless the instruction asks otherwise. Reply with the resulting text only, without quotes,
        comments or explanations.
    """.trimIndent()

    private val CLOUD = listOf(AiProvider.Gemini, AiProvider.Claude, AiProvider.OpenAI, AiProvider.Groq, AiProvider.OpenRouter)

    private fun keyOf(c: AiConfig, p: AiProvider) = when (p) {
        AiProvider.Gemini -> c.gemini
        AiProvider.Claude -> c.claude
        AiProvider.OpenAI -> c.openai
        AiProvider.Groq -> c.groq
        AiProvider.OpenRouter -> c.openrouter
        else -> ""
    }

    /** Is there any AI service with a key (without one only plain fixing is available)? */
    fun hasLlm(c: AiConfig) = c.custom != null || CLOUD.any { keyOf(c, it).isNotBlank() }

    /** AI services in order: the chosen one first, then any other with a key. */
    private fun llmOrder(c: AiConfig): List<AiTarget> = buildList {
        when {
            c.provider == AiProvider.Custom && c.custom != null -> add(AiTarget(AiProvider.Custom, c.custom))
            c.provider in CLOUD -> add(AiTarget(c.provider))
        }
        CLOUD.filter { keyOf(c, it).isNotBlank() }.forEach { add(AiTarget(it)) }
        c.custom?.let { add(AiTarget(AiProvider.Custom, it)) }
    }.distinct()

    /** Any task of the AI tools. Everything except plain fixing needs an AI service with a key. */
    suspend fun run(
        context: Context, text: String, config: AiConfig, lang: String, task: AiTask, instruction: String = ""
    ): Result<Pair<String, AiTarget>> = withContext(Dispatchers.IO) {
        if (task == AiTask.Proofread) return@withContext fix(context, text, config, lang)
        if (text.isBlank() && task != AiTask.Custom) return@withContext Result.failure(AiException("No text"))
        if (text.length > MAX_CHARS) return@withContext Result.failure(AiException("The text is too long"))
        val order = llmOrder(config)
        if (order.isEmpty()) {
            return@withContext Result.failure(AiException("Add an AI key first: Settings → AI writing tools"))
        }
        val (system, user) = when (task) {
            AiTask.Custom -> CUSTOM_SYSTEM to (if (text.isBlank()) "Instruction: $instruction" else "Instruction: $instruction\n\nText:\n$text")
            else -> REWRITE to "Task: ${task.prompt}\n\nText:\n$text"
        }
        var last: Throwable? = null
        for (target in order) {
            try {
                val out = ask(target, system, user, config)
                return@withContext Result.success((if (task == AiTask.Continue) out.trimEnd() else out.trim()) to target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                last = if (e is AiException) e else AiException(e.message ?: e.javaClass.simpleName)
            }
        }
        Result.failure(last ?: AiException("Couldn't process the text"))
    }

    /** Fixed text and who fixed it, or a readable error. [lang] is the keyboard language code (en, de, ...). */
    suspend fun fix(context: Context, text: String, config: AiConfig, lang: String): Result<Pair<String, AiTarget>> =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext Result.failure(AiException("No text"))
            if (text.length > MAX_CHARS) return@withContext Result.failure(AiException("The text is too long"))
            val order = when (config.provider) {
                AiProvider.Auto -> listOf(AiTarget(AiProvider.Nano)) + llmOrder(config) + AiTarget(AiProvider.LanguageTool)
                AiProvider.Custom -> listOf(AiTarget(AiProvider.Custom, config.custom))
                else -> listOf(AiTarget(config.provider))
            }
            var last: Throwable? = null
            for (target in order) {
                try {
                    return@withContext Result.success(runFix(target, context, text, config, lang) to target)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // In Auto, try the next service (one failing must not block the others); with an
                    // explicit choice show the reason
                    last = if (e is AiException) e else AiException(e.message ?: e.javaClass.simpleName)
                    if (config.provider != AiProvider.Auto) break
                }
            }
            Result.failure(last ?: AiException("Couldn't fix the text"))
        }

    /** Connection test used by the settings page: fixes a short misspelled phrase. */
    suspend fun test(context: Context, config: AiConfig, target: AiTarget): Result<String> = withContext(Dispatchers.IO) {
        runCatching { runFix(target, context, "helo wrold", config, "en") }.recoverCatching { e ->
            if (e is CancellationException) throw e
            throw AiException(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun need(key: String, name: String) = key.trim().ifBlank { throw AiException("$name key is not set") }

    private fun runFix(t: AiTarget, context: Context, text: String, c: AiConfig, lang: String): String = when (t.provider) {
        AiProvider.Custom -> custom(t.custom ?: throw AiException("Custom service is not set up"), text, SYSTEM)
        AiProvider.Nano -> nano(context, text, lang)
        AiProvider.LanguageTool -> languageTool(text, lang)
        AiProvider.Auto -> throw AiException("auto")
        else -> ask(t, SYSTEM, text, c)
    }

    private fun ask(t: AiTarget, system: String, user: String, c: AiConfig): String = when (t.provider) {
        AiProvider.Gemini -> gemini(user, need(c.gemini, "Gemini"), system, c.models.gemini.ifBlank { GEMINI_MODEL })
        AiProvider.Claude -> anthropicHttp(
            "https://api.anthropic.com/v1", c.models.claude.ifBlank { CLAUDE_MODEL }, user, need(c.claude, "Claude"), "Claude", system
        )
        AiProvider.OpenAI -> openAiCompatible(
            "https://api.openai.com/v1", c.models.openai.ifBlank { OPENAI_MODEL }, user, need(c.openai, "OpenAI"), "OpenAI", system
        )
        AiProvider.Groq -> openAiCompatible(
            "https://api.groq.com/openai/v1", c.models.groq.ifBlank { GROQ_MODEL }, user, need(c.groq, "Groq"), "Groq", system
        )
        AiProvider.OpenRouter -> openAiCompatible(
            "https://openrouter.ai/api/v1", c.models.openrouter.ifBlank { OPENROUTER_MODEL }, user, need(c.openrouter, "OpenRouter"), "OpenRouter", system
        )
        AiProvider.Custom -> custom(t.custom ?: throw AiException("Custom service is not set up"), user, system)
        else -> throw AiException("unsupported")
    }

    private fun custom(c: CustomAi, text: String, system: String): String =
        if (c.format == "anthropic") anthropicHttp(c.base(), c.model.ifBlank { CLAUDE_MODEL }, text, c.key.trim(), c.title, system)
        else openAiCompatible(c.base(), c.model.trim(), text, c.key.trim(), c.title, system)

    // ------------------------------------------------------------------ Gemini Nano on the phone

    private val NANO_LANGS = mapOf(
        "en" to ProofreaderOptions.Language.ENGLISH, "ja" to ProofreaderOptions.Language.JAPANESE,
        "de" to ProofreaderOptions.Language.GERMAN, "fr" to ProofreaderOptions.Language.FRENCH,
        "it" to ProofreaderOptions.Language.ITALIAN, "es" to ProofreaderOptions.Language.SPANISH,
        "ko" to ProofreaderOptions.Language.KOREAN
    )

    @Volatile private var nanoClient: Proofreader? = null
    @Volatile private var nanoLang = -1
    /** Languages where on-device fixing isn't available: don't wait 10 s for the check on every press. */
    private val nanoUnavailable = ConcurrentHashMap.newKeySet<Int>()

    /** On-device fixing status (FeatureStatus) for a language, or null if the language isn't supported. */
    suspend fun nanoStatus(context: Context, lang: String): Int? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 26) return@withContext null
        val l = NANO_LANGS[lang] ?: return@withContext null
        runCatching { proofreader(context, l).checkFeatureStatus().get(10, TimeUnit.SECONDS) }.getOrNull()
    }

    private fun proofreader(context: Context, l: Int): Proofreader = synchronized(this) {
        nanoClient?.takeIf { nanoLang == l } ?: run {
            runCatching { nanoClient?.close() }
            Proofreading.getClient(
                ProofreaderOptions.builder(context.applicationContext)
                    .setInputType(ProofreaderOptions.InputType.KEYBOARD)
                    .setLanguage(l)
                    .build()
            ).also {
                nanoClient = it
                nanoLang = l
            }
        }
    }

    private fun nano(context: Context, text: String, lang: String): String {
        if (Build.VERSION.SDK_INT < 26) throw AiException("On-device fixing needs a newer Android version")
        val l = NANO_LANGS[lang] ?: throw AiException("On-device fixing doesn't support this language")
        if (l in nanoUnavailable) throw AiException("On-device fixing isn't available on this phone")
        val pr = try {
            proofreader(context, l)
        } catch (e: Throwable) {
            nanoUnavailable += l
            throw AiException("On-device fixing isn't available on this phone")
        }
        val status = runCatching { pr.checkFeatureStatus().get(5, TimeUnit.SECONDS) }.getOrNull()
        if (status == null || status == FeatureStatus.UNAVAILABLE) {
            nanoUnavailable += l
            throw AiException("On-device fixing isn't available on this phone")
        }
        // The model may still need downloading; the first request fetches it itself, so wait longer
        val wait = if (status == FeatureStatus.AVAILABLE) 30L else 180L
        val result = try {
            pr.runInference(ProofreadingRequest.builder(text).build()).get(wait, TimeUnit.SECONDS)
        } catch (e: Throwable) {
            throw AiException("On-device fixing didn't work")
        }
        return result.results.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() } ?: text
    }

    // ------------------------------------------------------------------ HTTP services

    /** Service doesn't know the model (or the key can't use it): HTTP 404. */
    private class ModelNotFound(message: String) : Exception(message)

    /** Model the service suggested after a 404: API base + model -> picked id. */
    private val pickedModel = ConcurrentHashMap<String, String>()

    private fun InputStream.readLimited(limit: Int = 1_000_000): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < limit) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }

    private fun post(url: String, body: JSONObject, headers: Map<String, String>, name: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10000
            readTimeout = 30000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)?.readLimited().orEmpty()
            // The service's own explanation, so the message shows the cause
            val detail = runCatching {
                JSONObject(raw).let { o -> o.optJSONObject("error")?.optString("message") ?: o.optString("message") }
            }.getOrNull().orEmpty().take(160)
            val suffix = if (detail.isNotEmpty()) " — $detail" else ""
            when {
                code == 401 || code == 403 || (code == 400 && raw.contains("API_KEY_INVALID")) ->
                    throw AiException("Invalid $name key")
                code == 429 -> throw AiException("Too many requests, try again in a minute")
                code == 404 -> throw ModelNotFound("$name error $code$suffix")
                code !in 200..299 -> throw AiException("$name error $code$suffix")
            }
            return JSONObject(raw)
        } catch (e: IOException) {
            throw AiException("Can't reach the server")
        } finally {
            conn.disconnect()
        }
    }

    /** Anthropic Messages API over HTTP: Claude, and compatible services at the user's own address. */
    private fun anthropicHttp(base: String, model: String, text: String, key: String, name: String, system: String): String {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 8000)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", text)))
        val headers = buildMap {
            put("anthropic-version", "2023-06-01")
            if (key.isNotEmpty()) {
                put("x-api-key", key)
                put("Authorization", "Bearer $key")
            }
        }
        val root = try {
            post("$base/messages", body, headers, name)
        } catch (e: ModelNotFound) {
            throw AiException(e.message ?: "$name error 404")
        }
        val content = root.optJSONArray("content") ?: throw AiException("Empty answer")
        return (0 until content.length())
            .mapNotNull { content.optJSONObject(it)?.takeIf { o -> o.optString("type") == "text" }?.optString("text") }
            .joinToString("").trim().ifEmpty { throw AiException("Empty answer") }
    }

    private fun gemini(text: String, key: String, system: String, model: String): String {
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", text)))))
        val root = post(
            "https://generativelanguage.googleapis.com/v1beta/models/${model.removePrefix("models/")}:generateContent",
            body, mapOf("x-goog-api-key" to key), "Gemini"
        )
        val parts = root.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw AiException("Empty answer")
        return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }.trim()
            .ifEmpty { throw AiException("Empty answer") }
    }

    /**
     * OpenAI and everything that speaks its language: /chat/completions. If the model is missing (404) we ask
     * the service for the models available to the key, pick a suitable one and remember it.
     */
    private fun openAiCompatible(base: String, model: String, text: String, key: String, name: String, system: String): String {
        val slot = "$base|$model"
        // No model given (custom service): take the first one the service lists
        val current = pickedModel[slot] ?: model.ifBlank {
            availableModel(base, key, preferred = emptyList())?.also { pickedModel[slot] = it }
                ?: throw AiException("$name: enter a model name")
        }
        return try {
            chat(base, current, text, key, name, system)
        } catch (e: ModelNotFound) {
            val other = availableModel(base, key, preferred = listOfNotNull(model.ifBlank { null }))
                ?: throw AiException(e.message ?: "$name error 404")
            if (other == current) throw AiException(e.message ?: "$name error 404")
            pickedModel[slot] = other
            try {
                chat(base, other, text, key, name, system)
            } catch (e2: ModelNotFound) {
                throw AiException(e2.message ?: "$name error 404")
            }
        }
    }

    /** Models available to the key (GET /models): familiar ones first, then any text model. */
    private fun availableModel(base: String, key: String, preferred: List<String>): String? = runCatching {
        val conn = (URL("$base/models").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 15000
            if (key.isNotEmpty()) setRequestProperty("Authorization", "Bearer $key")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val data = JSONObject(conn.inputStream.readLimited()).optJSONArray("data") ?: return@runCatching null
            val ids = (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id")?.takeIf { s -> s.isNotBlank() } }
            // Not chat models: speech recognition, speech synthesis, moderation, embeddings, images
            val chat = ids.filter { id ->
                listOf("whisper", "tts", "orpheus", "guard", "embed", "moderation", "dall-e", "image", "audio", "realtime", "transcribe", "search")
                    .none { id.contains(it, ignoreCase = true) }
            }
            val known = preferred + listOf(
                "openai/gpt-oss-120b", "llama-3.3-70b-versatile", "openai/gpt-oss-20b", "llama-3.1-8b-instant",
                "gpt-4.1-mini", "gpt-4o-mini", "gpt-5-mini", "gpt-4.1", "gpt-4o"
            )
            known.firstOrNull { it in chat } ?: chat.firstOrNull()
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun chat(base: String, model: String, text: String, key: String, name: String, system: String): String {
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", text))
            )
        val root = post("$base/chat/completions", body, if (key.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $key"), name)
        // Reasoning models (DeepSeek R1, Qwen in Ollama) send their train of thought in <think>...</think>
        return root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            ?.replace(THINK, "")?.trim()?.ifEmpty { null } ?: throw AiException("Empty answer")
    }

    // ------------------------------------------------------------------ LanguageTool (free, not an AI)

    private fun languageTool(text: String, lang: String): String {
        val l = when (lang) {
            "", "auto" -> "auto"
            "en" -> "en-US"
            "de" -> "de-DE"
            "pt" -> "pt-BR"
            "ru" -> "ru-RU"
            "uk" -> "uk-UA"
            "pl" -> "pl-PL"
            else -> lang
        }
        return try {
            languageTool(text, l, retry = l != "auto")
        } catch (e: UnsupportedLanguage) {
            // LanguageTool doesn't know the keyboard language: let it detect the language itself
            languageTool(text, "auto", retry = false)
        }
    }

    private class UnsupportedLanguage : Exception()

    private fun languageTool(text: String, l: String, retry: Boolean): String {
        val conn = (URL("https://api.languagetool.org/v2/check").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8000
            readTimeout = 12000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        }
        val body = "text=" + URLEncoder.encode(text, "UTF-8") + "&language=" + URLEncoder.encode(l, "UTF-8")
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            if (code == 429) throw AiException("Too many requests, try again in a minute")
            if (code == 400 && retry) throw UnsupportedLanguage()
            if (code !in 200..299) throw AiException("LanguageTool error $code")
            val root = JSONObject(conn.inputStream.readLimited())
            val matches = root.optJSONArray("matches") ?: return text
            val fixes = (0 until matches.length()).mapNotNull { i ->
                val m = matches.getJSONObject(i)
                val rep = m.optJSONArray("replacements")?.optJSONObject(0)?.optString("value") ?: return@mapNotNull null
                Triple(m.optInt("offset"), m.optInt("length"), rep)
            }.sortedByDescending { it.first }
            val sb = StringBuilder(text)
            var lastStart = Int.MAX_VALUE
            for ((off, len, rep) in fixes) {
                // Skip overlapping fixes
                if (off < 0 || off + len > sb.length || off + len > lastStart) continue
                sb.replace(off, off + len, rep)
                lastStart = off
            }
            return sb.toString()
        } catch (e: IOException) {
            throw AiException("Can't reach the server")
        } finally {
            conn.disconnect()
        }
    }
}
