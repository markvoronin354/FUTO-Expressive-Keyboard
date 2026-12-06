package org.futo.inputmethod.latin.uix.actions

/*
 * Incognito mode: no word learning, clipboard history or recent emojis while it is on.
 * Ported from Expressive Keyboard (MIT), EK:KeyboardHeader.kt (the incognito tool).
 */

import android.widget.Toast
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.setSetting

val IncognitoSetting = SettingsKey(booleanPreferencesKey("incognito"), false)

object Incognito {
    @JvmStatic
    fun isActive(): Boolean = DataStoreHelper.getSetting(IncognitoSetting)

    fun toggle(manager: KeyboardManagerForAction) {
        val context = manager.getContext()
        val turnOn = !context.getSetting(IncognitoSetting)
        manager.getLifecycleScope().launch { context.setSetting(IncognitoSetting, turnOn) }

        val message = context.getString(
            if (turnOn) R.string.action_incognito_on else R.string.action_incognito_off
        )
        manager.announce(message)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

val IncognitoAction = Action(
    icon = R.drawable.incognito,
    name = R.string.action_incognito_title,
    simplePressImpl = { manager, _ -> Incognito.toggle(manager) },
    windowImpl = null,
)
