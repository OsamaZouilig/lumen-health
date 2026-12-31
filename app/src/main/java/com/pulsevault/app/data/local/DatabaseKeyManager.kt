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

internal interface KeyMetadataStore {
    fun readIv(): String?
    fun readCiphertext(): String?
    fun write(ivBase64: String, ciphertextBase64: String)
    fun clear()
}

internal interface KeystoreBackend {
    fun hasMasterKey(): Boolean
    fun encrypt(plaintext: ByteArray): Pair<ByteArray, ByteArray>
    fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray
    fun deleteMasterKey()
}

private class SharedPrefsKeyMetadataStore(
    private val appContext: Context
) : KeyMetadataStore {
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readIv(): String? = prefs.getString(KEY_IV, null)

    override fun readCiphertext(): String? = prefs.getString(KEY_CIPHERTEXT, null)

    override fun write(ivBase64: String, ciphertextBase64: String) {
        prefs.edit()
            .putString(KEY_IV, ivBase64)
            .putString(KEY_CIPHERTEXT, ciphertextBase64)
            .commit()
    }

    override fun clear() {
        prefs.edit().clear().commit()
        runCatching { appContext.deleteSharedPreferences(PREFS_NAME) }
    }

    companion object {
        const val PREFS_NAME = "pulsevault_keystore_prefs"
        private const val KEY_IV = "db_key_iv"
        private const val KEY_CIPHERTEXT = "db_key_ciphertext"
    }
}

private class AndroidKeystoreBackend : KeystoreBackend {
    override fun hasMasterKey(): Boolean {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.containsAlias(KEYSTORE_ALIAS)
        } catch (e: GeneralSecurityException) {
            throw KeystoreKeyLostException("Unable to inspect Android Keystore.", e)
        }
    }

    override fun encrypt(plaintext: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        try {
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw KeystoreKeyLostException("Android Keystore key permanently invalidated.", e)
        } catch (e: UnrecoverableKeyException) {
            throw KeystoreKeyLostException("Android Keystore key unrecoverable.", e)
        } catch (e: GeneralSecurityException) {
            throw KeystoreKeyLostException("Android Keystore encryption unavailable.", e)
        }
        return cipher.iv to cipher.doFinal(plaintext)
    }

    override fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
        return cipher.doFinal(ciphertext)
    }

    override fun deleteMasterKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                keyStore.deleteEntry(KEYSTORE_ALIAS)
            }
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "pulsevault_sqlcipher_kek"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}

/**
 * Generates and stores a cryptographically random 256-bit SQLCipher passphrase wrapped
 * by a non-exportable Android Keystore AES/GCM/NoPadding key.
 *
 * Missing, partial, or corrupted metadata — or an invalidated/missing Keystore key —
 * throws [KeystoreKeyLostException] instead of silently generating a replacement key
 * or deleting/overwriting an existing encrypted SQLCipher database.
 */
class DatabaseKeyManager internal constructor(
    private val metadataStore: KeyMetadataStore,
    private val keystoreBackend: KeystoreBackend,
    private val databaseFileExists: () -> Boolean,
    private val base64Encode: (ByteArray) -> String,
    private val base64Decode: (String) -> ByteArray
) {

    constructor(context: Context) : this(
        metadataStore = SharedPrefsKeyMetadataStore(context.applicationContext),
        keystoreBackend = AndroidKeystoreBackend(),
        databaseFileExists = {
            context.applicationContext.getDatabasePath(PulseVaultDatabase.DB_NAME).exists()
        },
        base64Encode = { bytes -> Base64.encodeToString(bytes, Base64.NO_WRAP) },
        base64Decode = { encoded -> Base64.decode(encoded, Base64.NO_WRAP) }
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
        keystoreBackend.deleteMasterKey()
        metadataStore.clear()
    }

    private fun loadOrGenerateRawKey(): ByteArray {
        val encodedIv = metadataStore.readIv()
        val encodedCiphertext = metadataStore.readCiphertext()
        val hasIv = !encodedIv.isNullOrBlank()
        val hasCiphertext = !encodedCiphertext.isNullOrBlank()

        // Partial metadata (one value present, one missing/blank) is never safe to regenerate over.
        if (hasIv != hasCiphertext) {
            throw KeystoreKeyLostException(
                "Keystore key metadata is incomplete (partial IV/ciphertext)."
            )
        }

        // Both absent: only generate a fresh key when no encrypted database file exists yet.
        if (!hasIv && !hasCiphertext) {
            if (databaseFileExists()) {
                throw KeystoreKeyLostException(
                    "Encrypted database exists but Keystore metadata is missing."
                )
            }
            val randomKey = ByteArray(PASSPHRASE_BYTES)
            SecureRandom().nextBytes(randomKey)
            val (iv, ciphertext) = keystoreBackend.encrypt(randomKey)
            metadataStore.write(
                ivBase64 = base64Encode(iv),
                ciphertextBase64 = base64Encode(ciphertext)
            )
            return randomKey
        }

        // Both present: strictly decode, validate, and decrypt.
        val iv = try {
            base64Decode(encodedIv!!)
        } catch (e: IllegalArgumentException) {
            throw KeystoreKeyLostException("Keystore key metadata is corrupted (invalid IV encoding).", e)
        }
        val ciphertext = try {
            base64Decode(encodedCiphertext!!)
        } catch (e: IllegalArgumentException) {
            throw KeystoreKeyLostException("Keystore key metadata is corrupted (invalid ciphertext encoding).", e)
        }

        if (iv.size != GCM_IV_BYTES || ciphertext.size < PASSPHRASE_BYTES + GCM_TAG_BYTES) {
            throw KeystoreKeyLostException("Keystore key metadata is corrupted (invalid length).")
        }

        if (!keystoreBackend.hasMasterKey()) {
            throw KeystoreKeyLostException(
                "Android Keystore master key is missing for the existing encrypted database."
            )
        }

        val rawKey = try {
            keystoreBackend.decrypt(iv = iv, ciphertext = ciphertext)
        } catch (e: Exception) {
            if (e is GeneralSecurityException ||
                e is IllegalArgumentException ||
                KeystoreExceptionClassifier.isKeyLoss(e)
            ) {
                throw KeystoreKeyLostException("Unable to unwrap local database key.", e)
            }
            throw e
        }

        if (rawKey.size != PASSPHRASE_BYTES) {
            rawKey.fill(0)
            throw KeystoreKeyLostException("Unwrapped database key has unexpected length.")
        }

        return rawKey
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
        internal const val PASSPHRASE_BYTES = 32
        internal const val GCM_IV_BYTES = 12
        internal const val GCM_TAG_BYTES = 16
    }
}
