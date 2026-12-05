package org.futo.inputmethod.latin.uix.ai

/*
 * API keys are stored encrypted (AES-GCM) with a key that lives in the Android Keystore and never
 * leaves the device: reading the settings file alone does not reveal them. If the Keystore doesn't work
 * on a device the value is stored as is, so the keyboard keeps working.
 *
 * Ported from Expressive Keyboard (MIT), EK:SecretBox.kt.
 */

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecretBox {
    private const val ALIAS = "futo_expressive_secrets"
    private const val PREFIX = "enc1:"

    private val plainCache = ConcurrentHashMap<String, String>()

    @Volatile private var cachedKey: SecretKey? = null

    private fun key(): SecretKey {
        cachedKey?.let { return it }
        synchronized(this) {
            cachedKey?.let { return it }
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val k = (ks.getKey(ALIAS, null) as? SecretKey) ?: run {
                val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                gen.init(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                gen.generateKey()
            }
            cachedKey = k
            return k
        }
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        return runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
            (PREFIX + Base64.encodeToString(out, Base64.NO_WRAP)).also { plainCache[it] = plain }
        }.getOrDefault(plain)
    }

    /** Encrypted values are decrypted (cached: settings are re-read often); plain ones returned as is. */
    fun decrypt(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        plainCache[stored]?.let { return it }
        return runCatching {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
            String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8).also { plainCache[stored] = it }
        }.getOrDefault("")
    }
}
