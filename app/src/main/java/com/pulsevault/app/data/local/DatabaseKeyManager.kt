package com.pulsevault.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreKeyLostException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

object KeystoreExceptionClassifier {
    fun isKeyLoss(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 8) {
            when (current) {
                is KeystoreKeyLostException,
                is KeyPermanentlyInvalidatedException,
                is UnrecoverableKeyException,
                is AEADBadTagException,
                is InvalidKeyException -> return true
            }
            current = current.cause
            depth++
        }
        return false
    }
}

/**
 * Generates and stores a cryptographically random 256-bit SQLCipher passphrase wrapped
 * by a non-exportable Android Keystore AES/GCM/NoPadding key.
 *
 * If the Keystore key is invalidated or removed, throws [KeystoreKeyLostException] instead of
 * silently generating a mismatched key or crashing in an unrecoverable loop.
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

    @Synchronized
    fun resetKeyAndMetadata() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                keyStore.deleteEntry(KEYSTORE_ALIAS)
            }
        }
        prefs.edit().clear().commit()
    }

    private fun loadOrGenerateRawKey(): ByteArray {
        val encodedIv = prefs.getString(KEY_IV, null)
        val encodedCiphertext = prefs.getString(KEY_CIPHERTEXT, null)

        if (encodedIv != null && encodedCiphertext != null) {
            if (!hasMasterKey()) {
                throw KeystoreKeyLostException(
                    "Android Keystore master key is missing for the existing encrypted database."
                )
            }
            return try {
                decrypt(
                    iv = Base64.decode(encodedIv, Base64.NO_WRAP),
                    ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
                )
            } catch (e: Exception) {
                if (e is GeneralSecurityException || KeystoreExceptionClassifier.isKeyLoss(e)) {
                    throw KeystoreKeyLostException("Unable to unwrap local database key.", e)
                }
                throw e
            }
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

    private fun hasMasterKey(): Boolean {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.containsAlias(KEYSTORE_ALIAS)
        } catch (e: GeneralSecurityException) {
            throw KeystoreKeyLostException("Unable to inspect Android Keystore.", e)
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = try {
            keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        } catch (e: UnrecoverableKeyException) {
            throw KeystoreKeyLostException("Android Keystore master key is unrecoverable.", e)
        }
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
        try {
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw KeystoreKeyLostException("Android Keystore key permanently invalidated.", e)
        } catch (e: UnrecoverableKeyException) {
            throw KeystoreKeyLostException("Android Keystore key unrecoverable.", e)
        }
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
