package io.github.halilozel1903.automedia.sample

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes the demo audio: for every playable id a short, quiet sequence of tones (a pentatonic melody picked from
 * the id, with soft attack and decay), as 16 bit mono PCM WAV. The clips are as long as [DemoCatalog] says, so the
 * durations in the browse tree are true. No audio files ship with the app.
 */
object DemoAudio {

    const val MIME_TYPE = "audio/wav"
    const val SAMPLE_RATE = 16_000

    private const val NOTE_SECONDS = 0.5
    private val scale = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25, 587.33, 659.25)

    /** The size of a clip of [seconds] in bytes, header included. */
    fun byteSize(seconds: Int): Int = HEADER_SIZE + seconds * SAMPLE_RATE * 2

    /** Writes the clip for [id], [seconds] long, to [out]. */
    fun write(id: String, seconds: Int, out: OutputStream) {
        require(seconds > 0) { "seconds must be positive, was $seconds" }
        val samples = seconds * SAMPLE_RATE
        out.write(header(samples))
        var seed = id.hashCode().toLong() and 0xFFFFFFFFL
        val noteSamples = (NOTE_SECONDS * SAMPLE_RATE).toInt()
        val buffer = ByteArray(noteSamples * 2)
        var written = 0
        while (written < samples) {
            seed = (seed * 1_103_515_245L + 12_345L) and 0x7FFFFFFFL
            val frequency = scale[(seed % scale.size).toInt()]
            val count = minOf(noteSamples, samples - written)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val envelope = (1 - exp(-t * 40)) * exp(-t * 3.2)
                val value = 0.18 * envelope * (sin(2 * PI * frequency * t) + 0.3 * sin(4 * PI * frequency * t))
                val sample = (value * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[i * 2] = (sample and 0xFF).toByte()
                buffer[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
            }
            out.write(buffer, 0, count * 2)
            written += count
        }
    }

    /** The clip for [id] in memory; for tests. */
    fun bytes(id: String, seconds: Int): ByteArray = ByteArrayOutputStream(byteSize(seconds)).also { write(id, seconds, it) }.toByteArray()

    private const val HEADER_SIZE = 44

    private fun header(samples: Int): ByteArray {
        val dataSize = samples * 2
        val header = ByteArray(HEADER_SIZE)
        fun text(offset: Int, value: String) = value.forEachIndexed { i, c -> header[offset + i] = c.code.toByte() }
        fun int(offset: Int, value: Int) = repeat(4) { header[offset + it] = ((value shr (8 * it)) and 0xFF).toByte() }
        fun short(offset: Int, value: Int) = repeat(2) { header[offset + it] = ((value shr (8 * it)) and 0xFF).toByte() }
        text(0, "RIFF")
        int(4, 36 + dataSize)
        text(8, "WAVE")
        text(12, "fmt ")
        int(16, 16)
        short(20, 1) // PCM
        short(22, 1) // mono
        int(24, SAMPLE_RATE)
        int(28, SAMPLE_RATE * 2)
        short(32, 2)
        short(34, 16)
        text(36, "data")
        int(40, dataSize)
        return header
    }
}
