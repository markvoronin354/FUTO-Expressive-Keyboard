package org.futo.inputmethod.latin.uix.actions

/*
 * Translator panel: type in the panel, see the translation as you type, send it into the app.
 * Ported from Expressive Keyboard (MIT), TranslatorBar in EK:Panels.kt and insertTranslation in
 * EK:KeyboardService.kt. The language is detected automatically; only the target language is chosen.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.delay
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionTextEditor
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.translate.Translator
import java.util.Locale

val TranslateTargetSetting = SettingsKey(
    stringPreferencesKey("translate_target"),
    // Someone typing English most likely wants to translate into another language
    if (Locale.getDefault().language == "en") "es" else "en"
)

private class TranslateLang(val code: String, val name: String)

/** Languages the translation service understands (Google codes). */
private val ServiceLanguages = listOf(
    "af", "sq", "am", "ar", "hy", "az", "eu", "be", "bn", "bs", "bg", "ca", "zh", "zh-tw", "hr", "cs", "da", "nl", "eo",
    "et", "tl", "fi", "fr", "gl", "ka", "de", "el", "gu", "ht", "ha", "iw", "hi", "hu", "is", "id", "ga", "it", "ja", "jv",
    "kn", "kk", "km", "ko", "ku", "ky", "lo", "la", "lv", "lt", "lb", "mk", "mg", "ms", "ml", "mt", "mi", "mr", "mn", "my",
    "ne", "no", "ps", "fa", "pl", "pt", "pa", "ro", "ru", "sm", "gd", "sr", "st", "sn", "sd", "si", "sk", "sl", "so", "es",
    "su", "sw", "sv", "tg", "ta", "te", "th", "tr", "uk", "ur", "uz", "vi", "cy", "xh", "yi", "yo", "zu"
)

private fun languageName(code: String): String {
    val shown = when (code) {
        "zh" -> return "Chinese (Simplified)"
        "zh-tw" -> return "Chinese (Traditional)"
        "en" -> "en-US"
        else -> code
    }
    return Locale.forLanguageTag(shown).getDisplayName(Locale.getDefault())
        .replaceFirstChar { it.uppercase() }
        .ifBlank { code.uppercase() }
}

/** "Your languages" (from the active keyboard layouts), the English varieties, and all the rest by name. */
private fun translateLanguages(active: List<Locale>): Triple<List<TranslateLang>, List<TranslateLang>, List<TranslateLang>> {
    fun lang(code: String) = TranslateLang(code, languageName(code))
    val english = listOf("en", "en-GB", "en-AU", "en-CA", "en-IN").map(::lang)
    val mine = active.map { it.language }
        .map { if (it == "he") "iw" else if (it == "nb" || it == "nn") "no" else it }
        .filter { it != "en" && it in ServiceLanguages }
        .distinct()
        .map(::lang)
    val mineCodes = mine.map { it.code }.toSet()
    val rest = ServiceLanguages
        .filter { it != "en" && it !in mineCodes }
        .map(::lang)
        .sortedBy { it.name }
    return Triple(mine, english, rest)
}

@Composable
private fun LanguagePill(lang: TranslateLang, selected: Boolean, onPick: (String) -> Unit) {
    val scheme = LocalKeyboardScheme.current
    Surface(
        color = if (selected) scheme.primary else scheme.keyboardContainer,
        contentColor = if (selected) scheme.onPrimary else scheme.onKeyboardContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onPick(lang.code) }
    ) {
        Text(
            lang.name,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun LanguagePicker(
    manager: KeyboardManagerForAction,
    target: String,
    onPick: (String) -> Unit,
) {
    val scheme = LocalKeyboardScheme.current
    val groups = remember { translateLanguages(manager.getActiveLocales()) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        fun section(title: Int, list: List<TranslateLang>) {
            if (list.isEmpty()) return
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
            }
            items(list) { LanguagePill(it, it.code == target, onPick) }
        }
        section(R.string.translate_your_languages, groups.first)
        section(R.string.translate_english, groups.second)
        section(R.string.translate_all_languages, groups.third)
    }
}

@Composable
private fun TranslateContents(manager: KeyboardManagerForAction, input: MutableState<String>) {
    val scheme = LocalKeyboardScheme.current
    val targetItem = useDataStore(TranslateTargetSetting)
    val target = targetItem.value
    var picking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val hints = remember { manager.getActiveLocales().map { it.language }.distinct() }
    val targetName = remember(target) {
        if (target.startsWith("en-")) "English (${target.removePrefix("en-")})" else languageName(target)
    }

    LaunchedEffect(input.value, target) {
        failed = false
        if (input.value.isBlank()) {
            result = ""
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(350L) // wait until the user pauses typing
        var r = Translator.translate(input.value, "auto", target, hints)
        if (r.isFailure) {
            delay(800L) // one more try before giving up (flaky connection)
            r = Translator.translate(input.value, "auto", target, hints)
        }
        result = r.getOrElse { "" }
        failed = r.isFailure
        loading = false
    }

    if (picking) {
        Column(Modifier.fillMaxSize()) {
            Text(
                stringResource(R.string.translate_target_language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
            )
            Box(Modifier.weight(1.0f)) {
                LanguagePicker(manager, target) {
                    targetItem.setValue(it)
                    picking = false
                }
            }
        }
        return
    }

    val insert = {
        val ic = manager.getLatinIMEForDebug().getBaseInputConnection()
        if (ic != null && result.isNotBlank()) {
            ic.finishComposingText()
            ic.commitText(result, 1)
            input.value = ""
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = scheme.keyboardContainer,
                contentColor = scheme.onKeyboardContainer,
                shape = CircleShape,
                modifier = Modifier.clip(CircleShape).clickable { picking = true }
            ) {
                Text(
                    stringResource(R.string.translate_auto) + " → " + targetName,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.weight(1.0f))
            Button(
                onClick = insert,
                enabled = result.isNotBlank() && !loading,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Icon(painterResource(R.drawable.check), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.translate_insert))
            }
        }

        Spacer(Modifier.height(6.dp))

        Surface(
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outline),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().height(72.dp)
        ) {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                ActionTextEditor(
                    text = input,
                    multiline = true,
                    autocorrect = true,
                    placeholder = stringResource(R.string.translate_hint),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.primaryTransparent)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.translate_translating), color = scheme.onSurfaceVariant)
                }
                failed -> Text(stringResource(R.string.translate_failed), color = scheme.error)
                result.isNotEmpty() -> Text(result, color = scheme.primary, fontWeight = FontWeight.Bold)
                else -> Text(stringResource(R.string.translate_privacy), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

val TranslateAction = Action(
    icon = R.drawable.translate,
    name = R.string.action_translate_title,
    simplePressImpl = null,
    canShowKeyboard = true,
    windowImpl = { manager, _ ->
        val input = mutableStateOf("")
        object : ActionWindow() {
            override val onlyShowAboveKeyboard: Boolean = true

            @Composable
            override fun windowName(): String = stringResource(R.string.action_translate_title)

            @Composable
            override fun WindowContents(keyboardShown: Boolean) {
                TranslateContents(manager, input)
            }
        }
    },
)
