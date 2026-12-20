package com.libre.musica

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Escucha el audio mientras suena (sin modificarlo) y detecta los golpes de los graves:
 * bombo y bajo. No necesita permisos porque lee el audio dentro del propio reproductor.
 */
@OptIn(UnstableApi::class)
class BeatProcessor : BaseAudioProcessor() {
    private var channels = 2
    private var sampleRate = 44100
    private var lowPass = 0f
    private var alpha = 0.02f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        // Filtro paso bajo a ~150 Hz para quedarnos con bombo y bajo
        val rc = 1f / (2f * Math.PI.toFloat() * 150f)
        val dt = 1f / sampleRate
        alpha = dt / (rc + dt)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        try {
            analyze(inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN))
        } catch (_: Throwable) {
        }
        val out = replaceOutputBuffer(size)
        out.put(inputBuffer)
        out.flip()
    }

    private fun analyze(buf: ByteBuffer) {
        val frameBytes = 2 * channels
        val window = 1024
        var f = lowPass
        while (buf.remaining() >= frameBytes) {
            val frames = minOf(window, buf.remaining() / frameBytes)
            var sum = 0.0
            for (i in 0 until frames) {
                var s = 0
                for (c in 0 until channels) s += buf.short.toInt()
                val x = s.toFloat() / (channels * 32768f)
                f += alpha * (x - f)
                sum += (f * f).toDouble()
            }
            BeatBus.push(sqrt(sum / frames).toFloat(), frames * 1_000_000_000L / sampleRate)
        }
        lowPass = f
    }

    override fun onFlush() {
        lowPass = 0f
    }

    override fun onReset() {
        lowPass = 0f
    }
}

/** Comunica los golpes detectados con la interfaz. */
object BeatBus {
    /** Retraso aproximado entre que se analiza el audio y que se oye. */
    private const val LATENCY_NS = 180_000_000L
    private const val MIN_GAP_NS = 260_000_000L

    private val beats = LongArray(8)
    private var next = 0
    private var average = 0f
    private var peak = 0.02f
    private var audioClock = 0L
    private var lastBeatAudio = -MIN_GAP_NS

    @Volatile
    var level = 0f
        private set

    fun push(rms: Float, durationNs: Long) {
        audioClock += durationNs
        average = average * 0.94f + rms * 0.06f
        peak = max(rms, peak * 0.9985f).coerceAtLeast(0.004f)
        level = (rms / peak).coerceIn(0f, 1f)
        val strong = rms > average * 1.35f && rms > peak * 0.3f
        if (strong && audioClock - lastBeatAudio > MIN_GAP_NS) {
            lastBeatAudio = audioClock
            synchronized(beats) {
                beats[next] = System.nanoTime() + LATENCY_NS
                next = (next + 1) % beats.size
            }
        }
    }

    /** Segundos desde cada golpe reciente que ya debería haberse oído (0 = ahora). */
    fun recentAges(now: Long, maxAgeSec: Float = 1.6f): FloatArray {
        val out = ArrayList<Float>(8)
        synchronized(beats) {
            for (t in beats) {
                if (t == 0L) continue
                val age = (now - t) / 1e9f
                if (age >= 0f && age <= maxAgeSec) out += age
            }
        }
        return out.toFloatArray()
    }
}
