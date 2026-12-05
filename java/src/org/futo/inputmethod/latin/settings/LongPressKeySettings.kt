package org.futo.inputmethod.latin.settings

import android.content.Context
import android.content.res.Resources
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyHintsSetting
import org.futo.inputmethod.latin.uix.PreferenceUtils
import org.futo.inputmethod.latin.uix.SettingsKey
import org.json.JSONArray
import org.json.JSONObject
import org.futo.inputmethod.latin.uix.getSettingBlocking

enum class LongPressKey {
    Numbers,
    LanguageKeys,
    Symbols,
    QuickActions,
    MiscLetters
}

fun LongPressKey.name(resources: Resources): String {
    return when(this) {
        LongPressKey.Numbers -> resources.getString(R.string.morekey_settings_kind_numbers)
        LongPressKey.LanguageKeys -> resources.getString(R.string.morekey_settings_kind_language_keys)
        LongPressKey.Symbols -> resources.getString(R.string.morekey_settings_kind_symbols)
        LongPressKey.QuickActions -> resources.getString(R.string.morekey_settings_kind_actions)
        LongPressKey.MiscLetters -> resources.getString(R.string.morekey_settings_kind_misc_common)
    }
}
fun LongPressKey.description(resources: Resources): String {
    return when(this) {
        LongPressKey.Numbers -> resources.getString(R.string.morekey_settings_kind_numbers_example)
        LongPressKey.LanguageKeys -> resources.getString(R.string.morekey_settings_kind_language_keys_example)
        LongPressKey.Symbols -> resources.getString(R.string.morekey_settings_kind_symbols_example)
        LongPressKey.QuickActions -> resources.getString(R.string.morekey_settings_kind_actions_example)
        LongPressKey.MiscLetters -> resources.getString(R.string.morekey_settings_kind_misc_common_example)
    }
}

val LongPressKeyLayoutSetting = SettingsKey(
    stringPreferencesKey("longPressKeyOrdering"),
    "${LongPressKey.LanguageKeys.ordinal},${LongPressKey.Numbers.ordinal},${LongPressKey.Symbols.ordinal},${LongPressKey.QuickActions.ordinal},${LongPressKey.MiscLetters.ordinal}"
)

fun String.toLongPressKeyLayoutItems(): List<LongPressKey> {
    return this.split(",").mapNotNull {
        val id = it.toIntOrNull() ?: return@mapNotNull null

        LongPressKey.entries[id]
    }
}

fun List<LongPressKey>.toEncodedString(): String {
    return this.joinToString(separator = ",") {
        "${it.ordinal}"
    }
}

/**
 * [userVariants] are the user's own long-press symbols per key (key label in lower case -> symbols), which
 * come before everything else the key would show. Ported from Expressive Keyboard (MIT), EK:LongPress.kt
 * (UserVariants). It is part of this class so that changing it rebuilds the keyboard layouts.
 */
data class LongPressKeySettings(
    val currentOrder: List<LongPressKey>,
    val showHints: Boolean,
    val userVariants: Map<String, List<String>> = emptyMap()
) {
    companion object {
        /** SharedPreferences key holding the user's symbols as JSON: {"d": ["$", "€"], ...}. */
        const val PREF_USER_VARIANTS = "pref_user_long_press_variants"

        @JvmStatic
        fun load(context: Context): LongPressKeySettings =
            LongPressKeySettings(
                context.getSettingBlocking(LongPressKeyLayoutSetting).toLongPressKeyLayoutItems(),
                context.getSettingBlocking(KeyHintsSetting),
                parseUserVariants(
                    PreferenceUtils.getDefaultSharedPreferences(context).getString(PREF_USER_VARIANTS, null)
                )
            )

        fun parseUserVariants(json: String?): Map<String, List<String>> = runCatching {
            if (json.isNullOrBlank()) return emptyMap()
            val o = JSONObject(json)
            buildMap {
                for (k in o.keys()) {
                    val a = o.optJSONArray(k) ?: continue
                    val list = (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() }
                    if (k.isNotEmpty() && list.isNotEmpty()) put(k, list)
                }
            }
        }.getOrDefault(emptyMap())

        fun serializeUserVariants(map: Map<String, List<String>>): String {
            val o = JSONObject()
            for ((k, v) in map) if (v.isNotEmpty()) o.put(k, JSONArray(v))
            return o.toString()
        }

        /**
         * "$ ₽ €", "$₽€" or "$, ₽, €" -> symbols. A string without spaces is split into single characters
         * (emoji included).
         */
        fun splitSymbols(text: String): List<String> {
            val t = text.trim()
            if (t.isEmpty()) return emptyList()
            val parts = t.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
            if (parts.size > 1) return parts.distinct().take(12)
            val out = ArrayList<String>()
            val it = java.text.BreakIterator.getCharacterInstance()
            it.setText(t)
            var start = it.first()
            var end = it.next()
            while (end != java.text.BreakIterator.DONE) {
                out += t.substring(start, end)
                start = end
                end = it.next()
            }
            return out.distinct().take(12)
        }

        @JvmStatic
        fun joinMoreKeys(keys: List<String>): String =
            keys.map {
                it.replace("\\", "\\\\")
                    .replace(",", "\\,")
            }.joinToString(",")

        @JvmStatic
        fun forTest(): LongPressKeySettings =
            LongPressKeySettings(listOf(LongPressKey.Numbers, LongPressKey.LanguageKeys), false)
    }
}