package com.pulsevault.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.UnrecoverableKeyException
import java.util.Base64
import javax.crypto.AEADBadTagException

class DatabaseKeyManagerTest {

    private class FakeMetadataStore(
        var iv: String? = null,
        var ciphertext: String? = null
    ) : KeyMetadataStore {
        var writeCount = 0
        var clearCount = 0

        override fun readIv(): String? = iv
        override fun readCiphertext(): String? = ciphertext
        override fun write(ivBase64: String, ciphertextBase64: String) {
            writeCount++
            iv = ivBase64
            ciphertext = ciphertextBase64
        }
        override fun clear() {
            clearCount++
            iv = null
            ciphertext = null
        }
    }

    private class FakeKeystoreBackend(
        var masterKeyPresent: Boolean = true,
        var decryptError: Throwable? = null
    ) : KeystoreBackend {
        var deleteCount = 0
        var encryptCount = 0
        var lastEncryptedPlaintext: ByteArray? = null

        override fun hasMasterKey(): Boolean = masterKeyPresent

        override fun encrypt(plaintext: ByteArray): Pair<ByteArray, ByteArray> {
            encryptCount++
            lastEncryptedPlaintext = plaintext.copyOf()
            val iv = ByteArray(DatabaseKeyManager.GCM_IV_BYTES) { (it + 1).toByte() }
            val ct = ByteArray(plaintext.size + DatabaseKeyManager.GCM_TAG_BYTES) { idx ->
                if (idx < plaintext.size) (plaintext[idx].toInt() xor 0x5A).toByte() else 0x7F
            }
            return iv to ct
        }

        override fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
            decryptError?.let { throw it }
            return ByteArray(DatabaseKeyManager.PASSPHRASE_BYTES) { idx ->
                (ciphertext[idx].toInt() xor 0x5A).toByte()
            }
        }

        override fun deleteMasterKey() {
            deleteCount++
            masterKeyPresent = false
        }
    }

    private fun buildManager(
        metadata: FakeMetadataStore,
        keystore: FakeKeystoreBackend,
        dbExists: Boolean
    ): DatabaseKeyManager = DatabaseKeyManager(
        metadataStore = metadata,
        keystoreBackend = keystore,
        databaseFileExists = { dbExists },
        base64Encode = { Base64.getEncoder().encodeToString(it) },
        base64Decode = { Base64.getDecoder().decode(it) }
    )

    private fun validIvB64(): String =
        Base64.getEncoder().encodeToString(ByteArray(DatabaseKeyManager.GCM_IV_BYTES) { 1 })

    private fun validCtB64(): String =
        Base64.getEncoder().encodeToString(
            ByteArray(DatabaseKeyManager.PASSPHRASE_BYTES + DatabaseKeyManager.GCM_TAG_BYTES) { 2 }
        )

    @Test
    fun freshInstall_noDbAndNoMetadata_generatesAndPersistsPassphrase() {
        val meta = FakeMetadataStore()
        val keystore = FakeKeystoreBackend()
        val manager = buildManager(meta, keystore, dbExists = false)

        val passphrase = manager.getOrCreatePassphrase()

        assertEquals(64, passphrase.size)
        assertEquals(1, keystore.encryptCount)
        assertEquals(1, meta.writeCount)
        assertTrue(meta.iv != null && meta.ciphertext != null)
    }

    @Test
    fun missingMetadataWithExistingDb_throwsWithoutGeneratingNewKeyOrDeletingDb() {
        val meta = FakeMetadataStore(iv = null, ciphertext = null)
        val keystore = FakeKeystoreBackend()
        val manager = buildManager(meta, keystore, dbExists = true)

        assertThrowsKeyLost { manager.getOrCreatePassphrase() }
        assertEquals(0, keystore.encryptCount)
        assertEquals(0, meta.writeCount)
        assertEquals(0, keystore.deleteCount)
    }

    @Test
    fun partialMetadata_ivOnly_throwsWithoutGeneratingNewKey() {
        for (dbExists in listOf(false, true)) {
            val meta = FakeMetadataStore(iv = validIvB64(), ciphertext = null)
            val keystore = FakeKeystoreBackend()
            val manager = buildManager(meta, keystore, dbExists = dbExists)

            assertThrowsKeyLost { manager.getOrCreatePassphrase() }
            assertEquals(0, keystore.encryptCount)
            assertEquals(0, meta.writeCount)
            assertEquals(0, keystore.deleteCount)
        }
    }

    @Test
    fun partialMetadata_ciphertextOnly_throwsWithoutGeneratingNewKey() {
        for (dbExists in listOf(false, true)) {
            val meta = FakeMetadataStore(iv = null, ciphertext = validCtB64())
            val keystore = FakeKeystoreBackend()
            val manager = buildManager(meta, keystore, dbExists = dbExists)

            assertThrowsKeyLost { manager.getOrCreatePassphrase() }
            assertEquals(0, keystore.encryptCount)
            assertEquals(0, meta.writeCount)
            assertEquals(0, keystore.deleteCount)
        }
    }

    @Test
    fun corruptedMetadata_invalidBase64_throwsKeyLost() {
        val meta = FakeMetadataStore(iv = "!!!not-base64!!!", ciphertext = validCtB64())
        val keystore = FakeKeystoreBackend()
        val manager = buildManager(meta, keystore, dbExists = true)

        assertThrowsKeyLost { manager.getOrCreatePassphrase() }
        assertEquals(0, keystore.encryptCount)
        assertEquals(0, meta.writeCount)
    }

    @Test
    fun corruptedMetadata_wrongIvLengthOrTruncatedCiphertext_throwsKeyLost() {
        val shortIv = Base64.getEncoder().encodeToString(ByteArray(4) { 1 })
        val metaBadIv = FakeMetadataStore(iv = shortIv, ciphertext = validCtB64())
        assertThrowsKeyLost { buildManager(metaBadIv, FakeKeystoreBackend(), dbExists = true).getOrCreatePassphrase() }

        val shortCt = Base64.getEncoder().encodeToString(ByteArray(16) { 2 })
        val metaBadCt = FakeMetadataStore(iv = validIvB64(), ciphertext = shortCt)
        assertThrowsKeyLost { buildManager(metaBadCt, FakeKeystoreBackend(), dbExists = true).getOrCreatePassphrase() }
    }

    @Test
    fun corruptedMetadata_aeadBadTagOnDecrypt_throwsKeyLostWithoutDeletingKey() {
        val meta = FakeMetadataStore(iv = validIvB64(), ciphertext = validCtB64())
        val keystore = FakeKeystoreBackend(decryptError = AEADBadTagException("bad tag"))
        val manager = buildManager(meta, keystore, dbExists = true)

        assertThrowsKeyLost { manager.getOrCreatePassphrase() }
        assertEquals(0, keystore.encryptCount)
        assertEquals(0, keystore.deleteCount)
    }

    @Test
    fun missingOrUnrecoverableMasterKey_throwsKeyLostWithoutResetting() {
        val meta = FakeMetadataStore(iv = validIvB64(), ciphertext = validCtB64())
        val missingKeystore = FakeKeystoreBackend(masterKeyPresent = false)
        assertThrowsKeyLost { buildManager(meta, missingKeystore, dbExists = true).getOrCreatePassphrase() }
        assertEquals(0, missingKeystore.deleteCount)

        val unrecoverableKeystore = FakeKeystoreBackend(
            masterKeyPresent = true,
            decryptError = UnrecoverableKeyException("lost")
        )
        assertThrowsKeyLost { buildManager(meta, unrecoverableKeystore, dbExists = true).getOrCreatePassphrase() }
        assertEquals(0, unrecoverableKeystore.deleteCount)
    }

    @Test
    fun resetKeyAndMetadata_deletesMasterKeyAndClearsMetadata() {
        val meta = FakeMetadataStore(iv = validIvB64(), ciphertext = validCtB64())
        val keystore = FakeKeystoreBackend(masterKeyPresent = true)
        val manager = buildManager(meta, keystore, dbExists = true)

        manager.resetKeyAndMetadata()

        assertEquals(1, keystore.deleteCount)
        assertFalse(keystore.masterKeyPresent)
        assertEquals(1, meta.clearCount)
        assertNull(meta.iv)
        assertNull(meta.ciphertext)
    }

    private fun assertThrowsKeyLost(block: () -> Unit) {
        try {
            block()
            fail("Expected KeystoreKeyLostException")
        } catch (_: KeystoreKeyLostException) {
            // Expected
        }
    }
}
