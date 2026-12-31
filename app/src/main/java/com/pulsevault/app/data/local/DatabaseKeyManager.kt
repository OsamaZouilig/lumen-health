package com.pulsevault.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Generates and stores a cryptographically random 256-bit SQLCipher passphrase wrapped
 * by a non-exportable Android Keystore AES/GCM/NoPadding key.
 *
 * Zero hardcoded secrets are present anywhere in source or resources.
 */
class DatabaseKeyManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getOrCreatePassphrase(): ByteArray {
        val rawKey = loadOrGenerateRawKey()
        return try {
            toAsciiHexBytes(rawKey)
        } finally {
            rawKey.fill(0)
        }
    }

    private fun loadOrGenerateRawKey(): ByteArray {
        val encodedIv = prefs.getString(KEY_IV, null)
        val encodedCiphertext = prefs.getString(KEY_CIPHERTEXT, null)

        if (encodedIv != null && encodedCiphertext != null) {
            return decrypt(
                iv = Base64.decode(encodedIv, Base64.NO_WRAP),
                ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
            )
        }

        val randomKey = ByteArray(PASSPHRASE_BYTES)
        SecureRandom().nextBytes(randomKey)
        val (iv, ciphertext) = encrypt(randomKey)

        prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .apply()

        return randomKey
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        return cipher.iv to cipher.doFinal(plaintext)
    }

    private fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
        return cipher.doFinal(ciphertext)
    }

    /**
     * Converts 32 random bytes into 64 ASCII hex bytes so SQLCipher always receives
     * a full 256-bit passphrase with no embedded NUL bytes.
     */
    private fun toAsciiHexBytes(bytes: ByteArray): ByteArray {
        val hexDigits = "0123456789abcdef"
        val out = ByteArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexDigits[v ushr 4].code.toByte()
            out[i * 2 + 1] = hexDigits[v and 0x0F].code.toByte()
        }
        return out
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "pulsevault_sqlcipher_kek"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PASSPHRASE_BYTES = 32
        private const val PREFS_NAME = "pulsevault_keystore_prefs"
        private const val KEY_IV = "db_key_iv"
        private const val KEY_CIPHERTEXT = "db_key_ciphertext"
    }
}
