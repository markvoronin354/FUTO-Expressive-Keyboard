package org.futo.inputmethod.latin.uix.settings.pages

/*
 * Editor for the user's own long-press symbols: "g -> ғ", "d -> $ ₽ €". They come before everything else
 * a key would show. Ported from Expressive Keyboard (MIT), LongPressPage in EK:LongPress.kt.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.settings.SettingsRadius
import org.futo.inputmethod.latin.settings.LongPressKeySettings
import org.futo.inputmethod.latin.uix.PreferenceUtils
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SettingsCard
import org.futo.inputmethod.latin.uix.settings.SettingsGroup
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.theme.Typography

@Composable
fun CustomLongPressScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val prefs = remember { PreferenceUtils.getDefaultSharedPreferences(context) }
    var entries by remember {
        mutableStateOf(LongPressKeySettings.parseUserVariants(prefs.getString(LongPressKeySettings.PREF_USER_VARIANTS, null)))
    }
    var keyText by remember { mutableStateOf("") }
    var symbolsText by remember { mutableStateOf("") }

    fun save(map: Map<String, List<String>>) {
        entries = map
        prefs.edit().putString(LongPressKeySettings.PREF_USER_VARIANTS, LongPressKeySettings.serializeUserVariants(map)).apply()
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
    )

    ScrollableList {
        ScreenTitle(stringResource(R.string.custom_long_press_title), showBack = true, navController)

        Tip(stringResource(R.string.custom_long_press_tip))

        SettingsCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.custom_long_press_add),
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        value = keyText,
                        onValueChange = { keyText = it.take(3) },
                        singleLine = true,
                        label = { Text(stringResource(R.string.custom_long_press_key)) },
                        shape = RoundedCornerShape(SettingsRadius.Large),
                        colors = fieldColors,
                        modifier = Modifier.width(96.dp)
                    )
                    TextField(
                        value = symbolsText,
                        onValueChange = { symbolsText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.custom_long_press_symbols)) },
                        placeholder = { Text("$ ₽ €") },
                        shape = RoundedCornerShape(SettingsRadius.Large),
                        colors = fieldColors,
                        modifier = Modifier.weight(1.0f)
                    )
                }
                Button(
                    enabled = keyText.isNotBlank() && symbolsText.isNotBlank(),
                    shape = RoundedCornerShape(SettingsRadius.Large),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val symbols = LongPressKeySettings.splitSymbols(symbolsText)
                        if (symbols.isNotEmpty()) {
                            save(entries + (keyText.trim().lowercase() to symbols))
                            keyText = ""
                            symbolsText = ""
                        }
                    }
                ) { Text(stringResource(R.string.custom_long_press_save)) }
            }
        }

        if (entries.isEmpty()) {
            Text(
                stringResource(R.string.custom_long_press_empty),
                style = Typography.SmallMl,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp)
            )
        } else {
            SettingsGroup {
                entries.entries.sortedBy { it.key }.forEach { (key, symbols) ->
                    SettingsCard(onClick = {
                        // Tap to edit
                        keyText = key
                        symbolsText = symbols.joinToString(" ")
                    }) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                key,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(48.dp)
                            )
                            Text(
                                symbols.joinToString("   "),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1.0f)
                            )
                            IconButton(onClick = { save(entries - key) }) {
                                Icon(
                                    painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.custom_long_press_remove)
                                )
                            }
                        }
                    }
                }
            }
        }

        BottomSpacer()
    }
}
