package com.pulsevault.app.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.pulsevault.app.domain.ai.AiBackendMode
import com.pulsevault.app.domain.ai.AiConfig
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores AI backend configuration with API key, base URL, and model name encrypted via
 * a non-exportable Android Keystore AES/GCM/NoPadding key.
 */
class EncryptedAiConfigStore(context: Context) : AiConfigStore {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    override fun load(): AiConfig {
        val modeName = prefs.getString(KEY_BACKEND_MODE, AiBackendMode.OFFLINE_RULE_BASED.name)
        val backendMode = AiBackendMode.entries.firstOrNull { it.name == modeName }
            ?: AiBackendMode.OFFLINE_RULE_BASED
        val optIn = prefs.getBoolean(KEY_OPT_IN, false)
        return AiConfig(
            backendMode = backendMode,
            byokOptInEnabled = optIn,
            baseUrl = decryptField(KEY_BASE_URL).orEmpty(),
            modelName = decryptField(KEY_MODEL_NAME).orEmpty(),
            apiKey = decryptField(KEY_API_KEY).orEmpty()
        )
    }

    @Synchronized
    override fun save(config: AiConfig) {
        val editor = prefs.edit()
            .putString(KEY_BACKEND_MODE, config.backendMode.name)
            .putBoolean(KEY_OPT_IN, config.byokOptInEnabled)
        putEncryptedField(editor, KEY_BASE_URL, config.baseUrl)
        putEncryptedField(editor, KEY_MODEL_NAME, config.modelName)
        putEncryptedField(editor, KEY_API_KEY, config.apiKey)
        editor.apply()
    }

    @Synchronized
    override fun clear() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                keyStore.deleteEntry(KEYSTORE_ALIAS)
            }
        }
        prefs.edit().clear().commit()
        runCatching { appContext.deleteSharedPreferences(PREFS_NAME) }
    }

    private fun putEncryptedField(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        value: String
    ) {
        if (value.isEmpty()) {
            editor.remove("${key}_iv").remove("${key}_ct")
            return
        }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val ct = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        editor
            .putString("${key}_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("${key}_ct", Base64.encodeToString(ct, Base64.NO_WRAP))
    }

    private fun decryptField(key: String): String? {
        val ivB64 = prefs.getString("${key}_iv", null) ?: return null
        val ctB64 = prefs.getString("${key}_ct", null) ?: return null
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
            String(cipher.doFinal(Base64.decode(ctB64, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "pulsevault_ai_config_kek"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREFS_NAME = "pulsevault_ai_config_prefs"
        private const val KEY_BACKEND_MODE = "backend_mode"
        private const val KEY_OPT_IN = "byok_opt_in"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL_NAME = "model_name"
        private const val KEY_API_KEY = "api_key"
    }
}
