package io.github.halilozel1903.automedia.sample

import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoAudioTest {

    @Test
    fun writesAPcmWavOfTheRightLength() {
        val bytes = DemoAudio.bytes("ep-harbor-1", 3)
        assertEquals(DemoAudio.byteSize(3), bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        val sampleRate = (bytes[24].toInt() and 0xFF) or ((bytes[25].toInt() and 0xFF) shl 8) or ((bytes[26].toInt() and 0xFF) shl 16)
        assertEquals(DemoAudio.SAMPLE_RATE, sampleRate)
    }

    @Test
    fun clipsAreDeterministicAndNotSilent() {
        val first = DemoAudio.bytes("track-bluehour-1", 2)
        assertContentEquals(first, DemoAudio.bytes("track-bluehour-1", 2))
        assertTrue(first.drop(44).any { it.toInt() != 0 })
    }
}
