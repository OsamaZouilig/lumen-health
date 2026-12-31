package com.pulsevault.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalJsonCodecTest {

    @Test
    fun longAndIntLists_roundTripCleanly() {
        val steps = listOf(0L, 120L, 450L, 1058L)
        val encodedSteps = LocalJsonCodec.encodeLongList(steps)
        assertEquals(steps, LocalJsonCodec.decodeLongList(encodedSteps))

        val hr = listOf(62, 68, 75, 112, 84)
        val encodedHr = LocalJsonCodec.encodeIntList(hr)
        assertEquals(hr, LocalJsonCodec.decodeIntList(encodedHr))

        assertNull(LocalJsonCodec.encodeLongList(emptyList()))
        assertNull(LocalJsonCodec.encodeIntList(emptyList()))
        assertTrue(LocalJsonCodec.decodeLongList(null).isEmpty())
        assertTrue(LocalJsonCodec.decodeIntList("[]").isEmpty())
    }
}
