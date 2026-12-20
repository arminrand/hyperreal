package com.libre.musica

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

val DeepBg = Color(0xFF09090B)
val DefaultC1 = Color(0xFF7B3FF2)
val DefaultC2 = Color(0xFF39D5C9)

// ---------- Movimiento y pulso ----------

class Motion {
    var time by mutableFloatStateOf(3f)
    var pulse by mutableFloatStateOf(0f)
    var rings by mutableStateOf(FloatArray(0))
}

fun animationsEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
} catch (_: Exception) {
    true
}

@Composable
fun rememberMotion(animate: Boolean, followBeat: Boolean): Motion {
    val m = remember { Motion() }
    LaunchedEffect(animate, followBeat) {
        if (!animate) {
            m.pulse = 0f
            m.rings = FloatArray(0)
            return@LaunchedEffect
        }
        val start = System.nanoTime() - (m.time * 1e9f).toLong()
        while (true) {
            withFrameNanos { }
            val now = System.nanoTime()
            m.time = (now - start) / 1e9f
            if (followBeat) {
                val ages = BeatBus.recentAges(now)
                var p = 0f
                for (a in ages) p = max(p, exp(-a / 0.2f))
                m.pulse = p
                m.rings = ages
            } else {
                m.pulse = 0f
                m.rings = FloatArray(0)
            }
        }
    }
    return m
}

// ---------- Color desde la portada ----------

@Composable
fun rememberCoverColors(uri: Uri?, key: String?): Pair<Color, Color> {
    val context = LocalContext.current
    var colors by remember { mutableStateOf(DefaultC1 to DefaultC2) }
    val fromCover = Prefs.coverColor
    LaunchedEffect(uri, key, fromCover) {
        if (!fromCover || (uri == null && key == null)) {
            colors = DefaultC1 to DefaultC2
            return@LaunchedEffect
        }
        val bmp = uri?.let { ArtCache.load(context, it, 160) }
        colors = if (bmp != null) {
            withContext(Dispatchers.Default) {
                try {
                    paletteColors(bmp)
                } catch (_: Throwable) {
                    hashColors(key)
                }
            }
        } else hashColors(key)
    }
    return colors
}

private fun hsv(h: Float, s: Float, v: Float): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s, v)))

private fun vivid(argb: Int): FloatArray {
    val out = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, out)
    if (out[1] > 0.08f) out[1] = out[1].coerceIn(0.4f, 1f) // portadas en blanco y negro se quedan grises
    out[2] = out[2].coerceIn(0.55f, 0.95f)
    return out
}

fun paletteColors(source: Bitmap): Pair<Color, Color> {
    val bmp = if (Build.VERSION.SDK_INT >= 26 && source.config == Bitmap.Config.HARDWARE) {
        source.copy(Bitmap.Config.ARGB_8888, false)
    } else source
    val p = Palette.from(bmp).maximumColorCount(16).generate()
    val main = p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch
    val second = p.darkVibrantSwatch ?: p.lightVibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch
    val a = vivid(main?.rgb ?: android.graphics.Color.rgb(123, 63, 242))
    var b = vivid(second?.rgb ?: main?.rgb ?: android.graphics.Color.rgb(57, 213, 201))
    val hueDiff = kotlin.math.abs(a[0] - b[0]).let { min(it, 360f - it) }
    if (a[1] > 0.08f && hueDiff < 22f) b = floatArrayOf(a[0] + 38f, a[1] * 0.85f, (a[2] * 0.85f).coerceAtLeast(0.5f))
    return hsv(a[0], a[1], a[2]) to hsv(b[0], b[1], b[2])
}

fun hashColors(key: String?): Pair<Color, Color> {
    val h = ((key?.hashCode() ?: 0) and 0xffff) % 360
    return hsv(h.toFloat(), 0.7f, 0.85f) to hsv(h + 42f, 0.6f, 0.75f)
}

// ---------- El fondo ----------

/**
 * Fondo animado: manchas difuminadas del color de la portada que se mueven
 * según el estilo elegido y laten con los graves de la canción.
 */
@Composable
fun Backdrop(
    c1: Color,
    c2: Color,
    modifier: Modifier = Modifier,
    dim: Float = 0f,
    animate: Boolean = true
) {
    val context = LocalContext.current
    val motionOk = remember { animationsEnabled(context) }
    val motion = rememberMotion(animate && motionOk, Prefs.beat)
    val a1 by animateColorAsState(c1, tween(900), label = "color1")
    val a2 by animateColorAsState(c2, tween(900), label = "color2")
    val style = Prefs.bgStyle
    val speedK = Prefs.speed / 12f
    val pulseK = Prefs.pulse / 100f
    val soft = Prefs.blur / 70f
    Canvas(modifier.fillMaxSize()) {
        drawRect(DeepBg)
        drawBackdrop(style, a1, a2, motion.time * speedK, motion.pulse * pulseK, motion.rings, soft)
        drawRect(
            Brush.verticalGradient(
                0f to DeepBg.copy(alpha = 0.10f + dim),
                0.5f to DeepBg.copy(alpha = 0.45f + dim * 0.6f),
                1f to DeepBg.copy(alpha = (0.82f + dim * 0.3f).coerceAtMost(0.95f))
            )
        )
    }
}

/** Miniatura fija de un estilo, para la pantalla de ajustes. */
@Composable
fun BackdropPreview(style: Int, c1: Color, c2: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(DeepBg)
        drawBackdrop(style, c1, c2, 3.2f, 0.35f, floatArrayOf(0.25f, 0.8f), 1f)
    }
}

private fun DrawScope.glow(color: Color, cx: Float, cy: Float, r: Float, a: Float) {
    if (r <= 1f || a <= 0.001f) return
    val aa = a.coerceIn(0f, 1f)
    val c = Offset(cx, cy)
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = aa),
            0.45f to color.copy(alpha = aa * 0.55f),
            1f to Color.Transparent,
            center = c,
            radius = r
        ),
        radius = r,
        center = c
    )
}

fun DrawScope.drawBackdrop(
    style: Int,
    c1: Color,
    c2: Color,
    t: Float,
    p: Float,
    rings: FloatArray,
    soft: Float
) {
    val w = size.width
    val h = size.height
    val m = min(w, h)
    val k = soft.coerceIn(0.3f, 1.8f)
    val coverX = w * 0.5f
    val coverY = h * 0.23f
    when (style) {
        // 1 Lámpara de lava
        0 -> {
            val b = 1f + 0.14f * p
            val al = 0.78f + 0.3f * p
            glow(c1, w * (0.45f + 0.18f * sin(t * 0.31f)), h * (0.2f + 0.12f * sin(t * 0.23f + 1f)), m * 0.8f * k * b, 0.85f * al)
            glow(c2, w * (0.15f + 0.25f * sin(t * 0.27f + 2f)), h * (0.62f + 0.12f * cos(t * 0.19f)), m * 0.7f * k * b, 0.6f * al)
            glow(c1, w * (0.85f + 0.15f * cos(t * 0.35f + 3f)), h * (0.45f + 0.15f * sin(t * 0.29f + 4f)), m * 0.6f * k * b, 0.55f * al)
            glow(c2, w * (0.5f + 0.3f * sin(t * 0.21f + 5f)), h * (0.88f + 0.08f * cos(t * 0.33f)), m * 0.55f * k * b, 0.5f * al)
        }
        // 2 Respiración
        1 -> {
            val breath = 0.5f + 0.5f * sin(t * 0.6f)
            glow(c1, w * 0.5f, h * 0.25f, m * (0.65f + 0.35f * breath) * k, 0.6f + 0.4f * p)
            glow(c2, w * 0.5f, h * 0.82f, m * (0.6f + 0.3f * (1f - breath)) * k, 0.45f + 0.4f * p)
        }
        // 3 Onda expansiva
        2 -> {
            glow(c1, w * 0.5f, h * 0.12f, m * 0.8f * k, 0.6f)
            glow(c2, w * 0.5f, h * 0.85f, m * 0.75f * k, 0.5f)
            val sw = m * 0.06f
            for (a in rings) {
                val r = m * 0.3f + a * m * 0.85f
                val al = (1f - a / 1.6f).coerceIn(0f, 1f) * 0.8f
                drawCircle(c1.copy(alpha = al * 0.15f), r, Offset(coverX, coverY), style = Stroke(sw * 3.5f))
                drawCircle(c1.copy(alpha = al * 0.35f), r, Offset(coverX, coverY), style = Stroke(sw * 2f))
                drawCircle(c1.copy(alpha = al), r, Offset(coverX, coverY), style = Stroke(sw * 0.8f))
            }
        }
        // 4 Aurora
        3 -> {
            for (i in 0..2) {
                val baseY = h * (0.12f + 0.3f * i)
                val shift = sin(t * 0.25f + i * 2f) * w * 0.3f
                val col = if (i == 1) c2 else c1
                for (j in 0..6) {
                    val x = -w * 0.2f + j * w * 0.23f + shift
                    val y = baseY + sin(j * 0.9f + t * 0.5f + i) * h * 0.05f - (j - 3) * h * 0.025f
                    glow(col, x, y, m * 0.34f * k, (0.5f + 0.45f * p) * (1f - 0.15f * i))
                }
            }
        }
        // 5 Órbita
        4 -> {
            glow(c2, w * 0.5f, h * 0.85f, m * 0.65f * k, 0.45f)
            val r = m * 0.42f
            for (i in 0..2) {
                val ang = t * 0.35f + i * 2.094f
                glow(
                    if (i == 1) c2 else c1,
                    coverX + cos(ang) * r,
                    coverY + sin(ang) * r * 0.9f,
                    m * 0.45f * k * (1f + 0.14f * p),
                    0.75f + 0.25f * p
                )
            }
        }
        // 6 Latido doble
        5 -> {
            glow(c2, w * (0.2f + 0.2f * sin(t * 0.2f)), h * (0.75f + 0.08f * cos(t * 0.25f)), m * 0.65f * k, 0.5f)
            glow(c1, coverX, coverY, m * 0.68f * k * (1f + 0.28f * p), 0.8f + 0.2f * p)
        }
        // 7 Remolino
        6 -> {
            val center = Offset(w * 0.5f, h * 0.3f)
            scale(1f + 0.08f * p, pivot = center) {
                rotate(t * 25f, pivot = center) {
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(c1, c2, DeepBg, c1, DeepBg, c2, c1),
                            center = center
                        ),
                        radius = max(w, h) * 0.95f,
                        center = center,
                        alpha = 0.55f + 0.3f * p
                    )
                }
            }
            glow(DeepBg, center.x, center.y, m * 0.35f, 0.6f)
        }
        // 8 Burbujas
        7 -> {
            glow(c1, w * 0.5f, h * 0.1f, m * 0.65f * k, 0.45f + 0.3f * p)
            for (i in 0..6) {
                val sp = 0.05f + 0.02f * (i % 3)
                val prog = ((t * sp + i * 0.17f) % 1f + 1f) % 1f
                val y = h * 1.15f - prog * h * 1.4f
                val x = w * (0.12f + 0.13f * i) + sin(t * 0.8f + i) * w * 0.05f
                val r = m * (0.17f + 0.04f * (i % 3)) * k * (0.8f + 0.4f * prog)
                glow(if (i % 2 == 0) c1 else c2, x, y, r, 0.7f * (1f + 0.4f * p))
            }
        }
        // 9 Barras
        8 -> {
            glow(c1, w * 0.5f, h * 0.12f, m * 0.7f * k, 0.7f)
            val bw = w / 7f * 0.8f
            for (i in 0..6) {
                val lv = (0.35f + 0.65f * (0.5f + 0.5f * sin(t * (1.3f + i * 0.37f) + i))) * (0.55f + 0.45f * p)
                val bh = h * 0.5f * lv
                val x = w * (i + 0.5f) / 7f
                val col = if (i % 2 == 0) c2 else c1
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, col.copy(alpha = 0.85f)),
                        startY = h - bh,
                        endY = h
                    ),
                    topLeft = Offset(x - bw / 2f, h - bh),
                    size = Size(bw, bh + bw),
                    cornerRadius = CornerRadius(bw / 2f)
                )
                glow(col, x, h - bh * 0.6f, bw * 1.3f * k, 0.35f)
            }
        }
        // 10 Destello
        else -> {
            glow(c1, w * (0.5f + 0.1f * sin(t * 0.2f)), h * 0.15f, m * 0.75f * k, 0.7f)
            glow(c1, w * 0.5f, h * 0.85f, m * 0.65f * k, 0.4f)
            glow(c2, w * 0.5f, h * 0.2f, m * 1.05f, 0.9f * p)
        }
    }
}
