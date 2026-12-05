package org.futo.inputmethod.latin.uix.ai

/*
 * Settings and models for the AI writing tools (AI Fix and friends).
 * Ported from Expressive Keyboard (MIT), EK:AiFix.kt (AiProvider, AiTask, AiKeys).
 */

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSettingBlocking

/** Which service fixes and rewrites the text. */
enum class AiProvider(@StringRes val title: Int) {
    /** Gemini Nano if it can, else the first service with a key, else LanguageTool. */
    Auto(R.string.ai_provider_auto),
    /** Gemini Nano on the phone (AICore): no key, no internet, but only some phones and languages. */
    Nano(R.string.ai_provider_nano),
    Gemini(R.string.ai_provider_gemini),
    Claude(R.string.ai_provider_claude),
    OpenAI(R.string.ai_provider_openai),
    Groq(R.string.ai_provider_groq),
    OpenRouter(R.string.ai_provider_openrouter),
    /** Free, no key, but not an AI: fixes spelling and grammar only. */
    LanguageTool(R.string.ai_provider_languagetool),
    /** The user's own OpenAI-compatible (or Anthropic-compatible) endpoint. */
    Custom(R.string.ai_provider_custom),
}

fun aiProviderOf(value: String): AiProvider = AiProvider.entries.firstOrNull { it.name == value } ?: AiProvider.Auto

/** What to do with the text. Fixing works with every service; the rest needs an AI service with a key. */
enum class AiTask(@StringRes val title: Int, val icon: String, val prompt: String) {
    Proofread(R.string.ai_task_proofread, "✓", ""),
    Professional(R.string.ai_task_professional, "💼",
        "Rewrite the text in a professional, polite and clear business tone. Keep every fact and the meaning."),
    Casual(R.string.ai_task_casual, "😊",
        "Rewrite the text in a relaxed, friendly, conversational tone, as if writing to a friend. Keep the meaning."),
    Concise(R.string.ai_task_concise, "✂️",
        "Make the text noticeably shorter and clearer: remove filler and repetition, keep every important point."),
    Emotive(R.string.ai_task_emotive, "🔥",
        "Rewrite the text to be warmer, more expressive and emotional, while keeping the meaning."),
    Emojify(R.string.ai_task_emojify, "✨",
        "Keep the text as it is (fix obvious typos only) and add fitting emoji in natural places. Do not overdo it."),
    Elaborate(R.string.ai_task_elaborate, "📝",
        "Expand the text a little: make it more complete and detailed, keeping the same tone and meaning."),
    Continue(R.string.ai_task_continue, "✍️",
        "Continue the text naturally with the most likely next words: from a few words up to one sentence, in the same " +
            "language, voice and style. Reply with the continuation only, do not repeat the given text."),
    Custom(R.string.ai_task_custom, "🪄", ""),
    ;

    companion object {
        /** The buttons of the tools window, in order. */
        val Tools = listOf(Proofread, Professional, Casual, Concise, Emotive, Emojify, Elaborate, Continue)
    }
}

val AiProviderSetting = SettingsKey(stringPreferencesKey("ai_provider"), AiProvider.Auto.name)

// Keys are stored encrypted (see SecretBox) and are left out of settings backups
val AiGeminiKey = SettingsKey(stringPreferencesKey("ai_key_gemini"), "")
val AiClaudeKey = SettingsKey(stringPreferencesKey("ai_key_claude"), "")
val AiOpenAIKey = SettingsKey(stringPreferencesKey("ai_key_openai"), "")
val AiGroqKey = SettingsKey(stringPreferencesKey("ai_key_groq"), "")
val AiOpenRouterKey = SettingsKey(stringPreferencesKey("ai_key_openrouter"), "")
val AiCustomKey = SettingsKey(stringPreferencesKey("ai_key_custom"), "")

// Optional model overrides (blank = the built-in default)
val AiGeminiModel = SettingsKey(stringPreferencesKey("ai_model_gemini"), "")
val AiClaudeModel = SettingsKey(stringPreferencesKey("ai_model_claude"), "")
val AiOpenAIModel = SettingsKey(stringPreferencesKey("ai_model_openai"), "")
val AiGroqModel = SettingsKey(stringPreferencesKey("ai_model_groq"), "")
val AiOpenRouterModel = SettingsKey(stringPreferencesKey("ai_model_openrouter"), "")

// The custom service
val AiCustomUrl = SettingsKey(stringPreferencesKey("ai_custom_url"), "")
val AiCustomModel = SettingsKey(stringPreferencesKey("ai_custom_model"), "")
/** "openai" (/chat/completions) or "anthropic" (/messages). */
val AiCustomFormat = SettingsKey(stringPreferencesKey("ai_custom_format"), "openai")

/** Preference keys that hold secrets: excluded from settings backups. */
val AiSecretPreferenceKeys: List<Preferences.Key<String>> = listOf(
    AiGeminiKey, AiClaudeKey, AiOpenAIKey, AiGroqKey, AiOpenRouterKey, AiCustomKey,
).map { it.key }

data class CustomAi(val url: String, val key: String, val model: String, val format: String) {
    val title get() = url.substringAfter("://").substringBefore('/')

    /** API base without a trailing /chat/completions; a bare domain gets /v1. */
    fun base(): String {
        var u = url.trim().trimEnd('/')
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        u = u.removeSuffix("/chat/completions").removeSuffix("/messages").removeSuffix("/models").trimEnd('/')
        val path = u.substringAfter("://").substringAfter('/', "")
        return if (path.isEmpty()) "$u/v1" else u
    }
}

data class AiModels(
    val gemini: String = "", val claude: String = "", val openai: String = "", val groq: String = "", val openrouter: String = ""
)

/** The user's choice of service plus their keys, read once per request. */
data class AiConfig(
    val provider: AiProvider,
    val gemini: String, val claude: String, val openai: String, val groq: String, val openrouter: String,
    val models: AiModels,
    val custom: CustomAi?,
) {
    companion object {
        private fun secret(context: Context, key: SettingsKey<String>) =
            SecretBox.decrypt(context.getSettingBlocking(key.key, key.default))

        private fun plain(context: Context, key: SettingsKey<String>) = context.getSettingBlocking(key.key, key.default)

        fun load(context: Context): AiConfig {
            val customUrl = plain(context, AiCustomUrl)
            return AiConfig(
                provider = aiProviderOf(plain(context, AiProviderSetting)),
                gemini = secret(context, AiGeminiKey),
                claude = secret(context, AiClaudeKey),
                openai = secret(context, AiOpenAIKey),
                groq = secret(context, AiGroqKey),
                openrouter = secret(context, AiOpenRouterKey),
                models = AiModels(
                    plain(context, AiGeminiModel), plain(context, AiClaudeModel), plain(context, AiOpenAIModel),
                    plain(context, AiGroqModel), plain(context, AiOpenRouterModel)
                ),
                custom = customUrl.takeIf { it.isNotBlank() }?.let {
                    CustomAi(it, secret(context, AiCustomKey), plain(context, AiCustomModel), plain(context, AiCustomFormat))
                },
            )
        }
    }
}
