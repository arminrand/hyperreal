package com.libre.musica

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/** Ajustes de la app. Cada cambio se guarda solo y la interfaz se actualiza. */
object Prefs {
    private var sp: SharedPreferences? = null

    private val _bgStyle = mutableIntStateOf(0)
    private val _pulse = mutableIntStateOf(70)
    private val _speed = mutableIntStateOf(12)
    private val _blur = mutableIntStateOf(70)
    private val _coverColor = mutableStateOf(true)
    private val _beat = mutableStateOf(true)
    private val _lockPlayer = mutableStateOf(false)
    private val _lockAnim = mutableStateOf(false)
    private val _resume = mutableStateOf(true)
    private val _noisy = mutableStateOf(true)
    private val _skipShort = mutableStateOf(true)

    fun init(context: Context) {
        if (sp != null) return
        val p = context.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        sp = p
        _bgStyle.intValue = p.getInt("bgStyle", 0).coerceIn(0, BG_STYLES.lastIndex)
        _pulse.intValue = p.getInt("pulse", 70)
        _speed.intValue = p.getInt("speed", 12)
        _blur.intValue = p.getInt("blur", 70)
        _coverColor.value = p.getBoolean("coverColor", true)
        _beat.value = p.getBoolean("beat", true)
        _lockPlayer.value = p.getBoolean("lockPlayer", false)
        _lockAnim.value = p.getBoolean("lockAnim", false)
        _resume.value = p.getBoolean("resume", true)
        _noisy.value = p.getBoolean("noisy", true)
        _skipShort.value = p.getBoolean("skipShort", true)
    }

    private fun saveInt(key: String, v: Int) {
        sp?.edit()?.putInt(key, v)?.apply()
    }

    private fun saveBool(key: String, v: Boolean) {
        sp?.edit()?.putBoolean(key, v)?.apply()
    }

    /** 0..9: estilo del fondo animado. */
    var bgStyle: Int
        get() = _bgStyle.intValue
        set(v) { _bgStyle.intValue = v; saveInt("bgStyle", v) }

    /** 0..100: qué tan fuerte late el fondo. */
    var pulse: Int
        get() = _pulse.intValue
        set(v) { _pulse.intValue = v; saveInt("pulse", v) }

    /** 3..30: velocidad del movimiento (12 = normal). */
    var speed: Int
        get() = _speed.intValue
        set(v) { _speed.intValue = v; saveInt("speed", v) }

    /** 20..120: qué tan difuminadas se ven las manchas. */
    var blur: Int
        get() = _blur.intValue
        set(v) { _blur.intValue = v; saveInt("blur", v) }

    var coverColor: Boolean
        get() = _coverColor.value
        set(v) { _coverColor.value = v; saveBool("coverColor", v) }

    var beat: Boolean
        get() = _beat.value
        set(v) { _beat.value = v; saveBool("beat", v) }

    var lockPlayer: Boolean
        get() = _lockPlayer.value
        set(v) { _lockPlayer.value = v; saveBool("lockPlayer", v) }

    var lockAnim: Boolean
        get() = _lockAnim.value
        set(v) { _lockAnim.value = v; saveBool("lockAnim", v) }

    var resume: Boolean
        get() = _resume.value
        set(v) { _resume.value = v; saveBool("resume", v) }

    var noisy: Boolean
        get() = _noisy.value
        set(v) { _noisy.value = v; saveBool("noisy", v) }

    var skipShort: Boolean
        get() = _skipShort.value
        set(v) { _skipShort.value = v; saveBool("skipShort", v) }
}

val BG_STYLES = listOf(
    "Lava", "Respiro", "Onda", "Aurora", "Órbita",
    "Latido", "Remolino", "Burbujas", "Barras", "Destello"
)
