package com.libre.musica

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.exoplayer.ExoPlayer

/** Referencia al reproductor del servicio (todo corre en el mismo proceso). */
object PlayerHub {
    var player: ExoPlayer? = null
}

/** Temporizador para dormir: pausa la música cuando se cumple el tiempo. */
object SleepTimer {
    var endsAt by mutableStateOf<Long?>(null)
        private set
    private val handler = Handler(Looper.getMainLooper())
    private val fire = Runnable {
        PlayerHub.player?.pause()
        endsAt = null
    }

    fun start(minutes: Int) {
        cancel()
        val ms = minutes * 60_000L
        endsAt = System.currentTimeMillis() + ms
        handler.postDelayed(fire, ms)
    }

    fun cancel() {
        handler.removeCallbacks(fire)
        endsAt = null
    }
}

/** Ecualizador y refuerzo de graves del sistema, conectados a la sesión de audio. */
object AudioFx {
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var prefs: SharedPreferences? = null

    var available by mutableStateOf(false)
        private set
    var enabled by mutableStateOf(false)
        private set
    var bandLevels by mutableStateOf<List<Int>>(emptyList())
        private set
    var bassStrength by mutableIntStateOf(0)
        private set
    var bassAvailable by mutableStateOf(false)
        private set
    var preset by mutableIntStateOf(-1)
        private set

    fun attach(context: Context, sessionId: Int) {
        val p = context.getSharedPreferences("efectos", Context.MODE_PRIVATE)
        prefs = p
        release()
        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val n = eq.numberOfBands.toInt()
            val saved = p.getString("bands", null)?.split(",")?.mapNotNull { it.toIntOrNull() }
            if (saved != null && saved.size == n) {
                saved.forEachIndexed { i, v -> eq.setBandLevel(i.toShort(), v.toShort()) }
            }
            bandLevels = (0 until n).map { eq.getBandLevel(it.toShort()).toInt() }
            preset = p.getInt("preset", -1)
            available = true
        } catch (_: Throwable) {
            equalizer = null
            available = false
        }
        try {
            val b = BassBoost(0, sessionId)
            bass = b
            bassAvailable = b.strengthSupported
            bassStrength = p.getInt("bass", 0)
            if (bassAvailable) b.setStrength(bassStrength.toShort())
        } catch (_: Throwable) {
            bass = null
            bassAvailable = false
        }
        turnOn(p.getBoolean("enabled", false))
    }

    fun turnOn(on: Boolean) {
        enabled = on
        try {
            equalizer?.setEnabled(on)
            bass?.setEnabled(on)
        } catch (_: Throwable) {
        }
        prefs?.edit()?.putBoolean("enabled", on)?.apply()
    }

    val levelRange: IntRange
        get() {
            val r = try {
                equalizer?.bandLevelRange
            } catch (_: Throwable) {
                null
            }
            return if (r != null && r.size >= 2) r[0].toInt()..r[1].toInt() else -1500..1500
        }

    fun bandLabel(band: Int): String {
        val hz = try {
            (equalizer?.getCenterFreq(band.toShort()) ?: 0) / 1000
        } catch (_: Throwable) {
            0
        }
        return if (hz >= 1000) {
            val k = hz / 1000.0
            if (k == Math.floor(k)) "${k.toInt()} kHz" else "%.1f kHz".format(k)
        } else "$hz Hz"
    }

    fun setBand(band: Int, level: Int) {
        try {
            equalizer?.setBandLevel(band.toShort(), level.toShort())
        } catch (_: Throwable) {
        }
        bandLevels = bandLevels.toMutableList().also { if (band in it.indices) it[band] = level }
        preset = -1
        saveBands()
    }

    fun presets(): List<String> {
        val eq = equalizer ?: return emptyList()
        return try {
            (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun usePreset(index: Int) {
        val eq = equalizer ?: return
        try {
            eq.usePreset(index.toShort())
            bandLevels = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
            preset = index
            saveBands()
        } catch (_: Throwable) {
        }
    }

    fun reset() {
        bandLevels.indices.forEach { setBand(it, 0) }
        setBass(0)
    }

    fun setBass(value: Int) {
        bassStrength = value
        try {
            bass?.setStrength(value.toShort())
        } catch (_: Throwable) {
        }
        prefs?.edit()?.putInt("bass", value)?.apply()
    }

    private fun saveBands() {
        prefs?.edit()
            ?.putString("bands", bandLevels.joinToString(","))
            ?.putInt("preset", preset)
            ?.apply()
    }

    fun release() {
        try {
            equalizer?.release()
            bass?.release()
        } catch (_: Throwable) {
        }
        equalizer = null
        bass = null
    }
}
