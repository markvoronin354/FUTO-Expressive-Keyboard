package com.expressive.keyboard

import android.content.Context

/**
 * Integration points between the Expressive Keyboard UI and the app that hosts it (FUTO Keyboard).
 * The Expressive UI lives in this library module; the host app provides the input method service and
 * the typing engine.
 */
object ExpressiveHost {
    /** FileProvider authority declared in this module's manifest; unique so it can't clash with the host's providers. */
    fun fileProviderAuthority(context: Context): String = "${context.packageName}.expressive.fileprovider"
}
