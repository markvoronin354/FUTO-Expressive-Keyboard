package org.futo.inputmethod.latin.uix.settings.pages

/*
 * Settings for the AI writing tools: which service to use, API keys (stored encrypted), models and a
 * custom service. Layout modeled on Expressive Keyboard (MIT), EK:SettingsTyping.kt (AI section).
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.ai.AiClaudeKey
import org.futo.inputmethod.latin.uix.ai.AiClaudeModel
import org.futo.inputmethod.latin.uix.ai.AiConfig
import org.futo.inputmethod.latin.uix.ai.AiCustomFormat
import org.futo.inputmethod.latin.uix.ai.AiCustomKey
import org.futo.inputmethod.latin.uix.ai.AiCustomModel
import org.futo.inputmethod.latin.uix.ai.AiCustomUrl
import org.futo.inputmethod.latin.uix.ai.AiFix
import org.futo.inputmethod.latin.uix.ai.AiGeminiKey
import org.futo.inputmethod.latin.uix.ai.AiGeminiModel
import org.futo.inputmethod.latin.uix.ai.AiGroqKey
import org.futo.inputmethod.latin.uix.ai.AiGroqModel
import org.futo.inputmethod.latin.uix.ai.AiOpenAIKey
import org.futo.inputmethod.latin.uix.ai.AiOpenAIModel
import org.futo.inputmethod.latin.uix.ai.AiOpenRouterKey
import org.futo.inputmethod.latin.uix.ai.AiOpenRouterModel
import org.futo.inputmethod.latin.uix.ai.AiProvider
import org.futo.inputmethod.latin.uix.ai.AiProviderSetting
import org.futo.inputmethod.latin.uix.ai.SecretBox
import org.futo.inputmethod.latin.uix.settings.CollapsibleSection
import org.futo.inputmethod.latin.uix.settings.SettingRadio
import org.futo.inputmethod.latin.uix.settings.SettingTextField
import org.futo.inputmethod.latin.uix.settings.SettingsCard
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.userSettingDecorationOnly
import org.futo.inputmethod.latin.uix.theme.Typography

/** A text field for an API key: masked, and stored encrypted. */
@Composable
private fun SecretKeyField(title: String, setting: SettingsKey<String>, placeholder: String? = null) {
    val item = useDataStore(setting, blocking = true)
    var text by remember { mutableStateOf(SecretBox.decrypt(item.value)) }

    SettingsCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = Typography.Heading.RegularMl, color = MaterialTheme.colorScheme.onSurface)
            TextField(
                value = text,
                onValueChange = {
                    text = it
                    item.setValue(SecretBox.encrypt(it.trim()))
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                placeholder = placeholder?.let { { Text(it) } },
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ProviderPicker() {
    SettingRadio(
        title = stringResource(R.string.ai_settings_provider),
        options = AiProvider.entries.map { it.name },
        optionNames = AiProvider.entries.map { stringResource(it.title) },
        setting = useDataStore(AiProviderSetting),
    )
}

@Composable
private fun CustomServiceSection() {
    SettingTextField(
        title = stringResource(R.string.ai_settings_custom_url),
        placeholder = stringResource(R.string.ai_settings_custom_url_hint),
        field = AiCustomUrl
    )
    SecretKeyField(stringResource(R.string.ai_settings_custom_key), AiCustomKey)
    SettingTextField(
        title = stringResource(R.string.ai_settings_custom_model),
        placeholder = stringResource(R.string.ai_settings_model_hint),
        field = AiCustomModel
    )
    SettingRadio(
        title = stringResource(R.string.ai_settings_custom_format),
        options = listOf("openai", "anthropic"),
        optionNames = listOf(
            stringResource(R.string.ai_format_openai),
            stringResource(R.string.ai_format_anthropic)
        ),
        setting = useDataStore(AiCustomFormat),
    )
}

@Composable
private fun ModelsSection() {
    CollapsibleSection(stringResource(R.string.ai_settings_models)) {
        val hint = stringResource(R.string.ai_settings_model_hint)
        SettingTextField(stringResource(R.string.ai_settings_gemini_model), hint, AiGeminiModel)
        SettingTextField(stringResource(R.string.ai_settings_claude_model), hint, AiClaudeModel)
        SettingTextField(stringResource(R.string.ai_settings_openai_model), hint, AiOpenAIModel)
        SettingTextField(stringResource(R.string.ai_settings_groq_model), hint, AiGroqModel)
        SettingTextField(stringResource(R.string.ai_settings_openrouter_model), hint, AiOpenRouterModel)
    }
}

@Composable
private fun TestConnection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = !busy,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                result = null
                scope.launch {
                    val config = withContext(Dispatchers.IO) { AiConfig.load(context.applicationContext) }
                    AiFix.fix(context.applicationContext, "helo wrold", config, "en").fold(
                        onSuccess = { (text, who) ->
                            failed = false
                            result = context.getString(R.string.ai_settings_test_ok, text, who.displayName)
                        },
                        onFailure = {
                            failed = true
                            result = it.message
                        }
                    )
                    busy = false
                }
            }
        ) {
            Text(stringResource(if (busy) R.string.ai_settings_testing else R.string.ai_settings_test))
        }
        result?.let {
            Text(
                it,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style = Typography.SmallMl
            )
        }
    }
}

val AiSettingsMenu = UserSettingsMenu(
    title = R.string.ai_settings_title,
    navPath = "ai", registerNavPath = true,
    settings = listOf(
        userSettingDecorationOnly { Tip(stringResource(R.string.ai_settings_privacy)) },
        UserSetting(name = R.string.ai_settings_provider) { ProviderPicker() },
        UserSetting(name = R.string.ai_settings_gemini_key) { SecretKeyField(stringResource(R.string.ai_settings_gemini_key), AiGeminiKey) },
        UserSetting(name = R.string.ai_settings_claude_key) { SecretKeyField(stringResource(R.string.ai_settings_claude_key), AiClaudeKey) },
        UserSetting(name = R.string.ai_settings_openai_key) { SecretKeyField(stringResource(R.string.ai_settings_openai_key), AiOpenAIKey) },
        UserSetting(name = R.string.ai_settings_groq_key) { SecretKeyField(stringResource(R.string.ai_settings_groq_key), AiGroqKey) },
        UserSetting(name = R.string.ai_settings_openrouter_key) { SecretKeyField(stringResource(R.string.ai_settings_openrouter_key), AiOpenRouterKey) },
        UserSetting(name = R.string.ai_settings_custom_title) { CustomServiceSection() },
        UserSetting(name = R.string.ai_settings_models) { ModelsSection() },
        UserSetting(name = R.string.ai_settings_test, appearsInSearch = false) { TestConnection() },
    )
)
