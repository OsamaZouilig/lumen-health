package com.pulsevault.app.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException

class KeystoreExceptionClassifierTest {

    @Test
    fun classifiesDirectKeyLossExceptions() {
        assertTrue(KeystoreExceptionClassifier.isKeyLoss(KeystoreKeyLostException("lost")))
        assertTrue(KeystoreExceptionClassifier.isKeyLoss(UnrecoverableKeyException("gone")))
        assertTrue(KeystoreExceptionClassifier.isKeyLoss(AEADBadTagException("bad tag")))
    }

    @Test
    fun classifiesNestedCauseKeyLossExceptions() {
        val nested = RuntimeException("wrapper", IllegalStateException("mid", UnrecoverableKeyException("root")))
        assertTrue(KeystoreExceptionClassifier.isKeyLoss(nested))
    }

    @Test
    fun returnsFalseForUnrelatedExceptions() {
        assertFalse(KeystoreExceptionClassifier.isKeyLoss(IllegalArgumentException("bad arg")))
        assertFalse(KeystoreExceptionClassifier.isKeyLoss(NullPointerException("null")))
    }
}
