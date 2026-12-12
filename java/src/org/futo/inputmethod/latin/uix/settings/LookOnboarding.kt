package org.futo.inputmethod.latin.uix.settings

/*
 * One-time "make it yours" step shown after the keyboard has been enabled and selected: pick a design
 * and how many Material 3 Expressive shapes to use. Modeled on Expressive Keyboard (MIT), EK:Onboarding.kt.
 */

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.THEME_KEY
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.theme.ShapeAmount
import org.futo.inputmethod.latin.uix.theme.ShapeAmountSetting
import org.futo.inputmethod.latin.uix.theme.presets.ExpressiveDesigns
import org.futo.inputmethod.latin.uix.theme.selector.ThemePreview

val LOOK_ONBOARDING_DONE = SettingsKey(booleanPreferencesKey("look_onboarding_done"), false)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun LookOnboarding(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentTheme = useDataStore(THEME_KEY.key, "").value.trimEnd('_')
    val designs = remember { ExpressiveDesigns.filter { it.available(context) } }
    val amount = useDataStore(ShapeAmountSetting)

    Column(Modifier.fillMaxSize()) {
        ScrollableList(Modifier.weight(1.0f)) {
            Text(
                stringResource(R.string.look_onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp)
            )
            Text(
                stringResource(R.string.look_onboarding_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)
            )

            ScreenTitle(stringResource(R.string.theme_settings_designs))
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                designs.forEach { design ->
                    ThemePreview(
                        design,
                        isSelected = design.key == currentTheme,
                        modifier = Modifier.width(172.dp)
                    ) {
                        scope.launch { context.setSetting(THEME_KEY, design.key) }
                    }
                }
            }

            SettingRadio(
                title = stringResource(R.string.theme_settings_shapes),
                options = ShapeAmount.entries.map { it.name },
                optionNames = ShapeAmount.entries.map { stringResource(it.title) },
                setting = amount,
            )
            BottomSpacer()
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(SettingsRadius.Large),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Text(stringResource(R.string.look_onboarding_continue), fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onDone) {
                Text(stringResource(R.string.look_onboarding_skip))
            }
        }
    }
}
