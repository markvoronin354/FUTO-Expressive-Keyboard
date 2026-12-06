package org.futo.inputmethod.latin

import androidx.datastore.preferences.core.booleanPreferencesKey
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey

/** Typing conveniences that are off unless turned on, read by the input logic. */
val DashMergeSetting = SettingsKey(booleanPreferencesKey("dash_merge"), false)

object TypingExtras {
    @JvmStatic
    fun mergesDashes(): Boolean = DataStoreHelper.getSetting(DashMergeSetting)
}
