package com.libre.musica

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private val CardBg = Color.White.copy(alpha = 0.06f)
private val CardLine = Color.White.copy(alpha = 0.08f)
private val Sub = Color.White.copy(alpha = 0.5f)
private val Lavender = Color(0xFF8E63F5)

private fun canDrawOverlays(context: Context): Boolean =
    Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(context)

@Suppress("DEPRECATION")
@Composable
fun SettingsScreen(state: AppState, colors: Pair<Color, Color>) {
    val context = LocalContext.current
    var overlayOk by remember { mutableStateOf(canDrawOverlays(context)) }
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) overlayOk = canDrawOverlays(context)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    fun askOverlay() {
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + context.packageName)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                state.toast("Actívalo en Ajustes del teléfono › Apps › Hyperreal")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = state.back) {
                Icon(Icons.Filled.ChevronLeft, "Volver", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Text("Ajustes", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }

        // Fondo animado
        Section("Fondo animado") {
            GlassCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    BG_STYLES.chunked(5).forEachIndexed { row, names ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            names.forEachIndexed { col, name ->
                                val i = row * 5 + col
                                val selected = Prefs.bgStyle == i
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClickLabel = name) { Prefs.bgStyle = i },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    BackdropPreview(
                                        i, colors.first, colors.second,
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.75f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                if (selected) 2.dp else 1.dp,
                                                if (selected) Color.White else Color.White.copy(alpha = 0.12f),
                                                RoundedCornerShape(10.dp)
                                            )
                                    )
                                    Text(
                                        name,
                                        color = if (selected) Color.White else Sub,
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(top = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    SliderRow("Intensidad del pulso", "${Prefs.pulse}%", Prefs.pulse.toFloat(), 0f..100f) { Prefs.pulse = it.toInt() }
                    SliderRow(
                        "Velocidad del movimiento",
                        when {
                            Prefs.speed <= 7 -> "Lenta"
                            Prefs.speed <= 18 -> "Normal"
                            else -> "Rápida"
                        },
                        Prefs.speed.toFloat(), 3f..30f
                    ) { Prefs.speed = it.toInt() }
                    SliderRow("Desenfoque", "${Prefs.blur} px", Prefs.blur.toFloat(), 20f..120f) { Prefs.blur = it.toInt() }
                }
            }
            GlassCard {
                ToggleRow("Color desde la portada", "Si lo apagas, usa un color fijo", Prefs.coverColor) { Prefs.coverColor = it }
                Line()
                ToggleRow("Latir con la música", "Sigue los graves de cada canción", Prefs.beat) { Prefs.beat = it }
            }
        }

        Section("Pantalla de bloqueo") {
            GlassCard {
                ToggleRow(
                    "Reproductor al bloquear",
                    if (Prefs.lockPlayer && !overlayOk) "Falta el permiso: toca aquí para darlo"
                    else "Necesita “Mostrar sobre otras apps”",
                    Prefs.lockPlayer
                ) {
                    Prefs.lockPlayer = it
                    if (it && !overlayOk) askOverlay()
                }
                Line()
                ToggleRow("Fondo animado al bloquear", "Apagado gasta menos batería", Prefs.lockAnim) { Prefs.lockAnim = it }
            }
        }

        Section("Reproducción") {
            GlassCard {
                LinkRow("Ecualizador", if (AudioFx.enabled) "Activado" else "Apagado") { state.go(Screen.Equalizer) }
                Line()
                LinkRow("Temporizador para dormir", if (SleepTimer.endsAt != null) "Activo" else "Apagado") { state.openTimer() }
                Line()
                LinkRow("Velocidad", speedLabel(state.ui.speed)) { state.openSpeed() }
                Line()
                ToggleRow("Continuar donde me quedé", null, Prefs.resume) { Prefs.resume = it }
                Line()
                ToggleRow("Pausar al quitar audífonos", null, Prefs.noisy) {
                    Prefs.noisy = it
                    PlayerHub.player?.setHandleAudioBecomingNoisy(it)
                }
            }
        }

        Section("Biblioteca") {
            GlassCard {
                ToggleRow("Ignorar audios cortos", "Notas de voz y audios de menos de 45 s", Prefs.skipShort) {
                    Prefs.skipShort = it
                    state.rescan()
                }
                Line()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { state.rescan(); state.toast("Buscando música…") }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Buscar música nueva", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.Refresh, null, tint = Sub)
                }
            }
        }

        Text(
            "Hyperreal 2.0 · Sin anuncios, sin rastreo",
            color = Color.White.copy(alpha = 0.4f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title.uppercase(),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        content()
    }
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBg)
            .border(1.dp, CardLine, RoundedCornerShape(20.dp)),
        content = content
    )
}

@Composable
private fun Line() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(CardLine)
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = Sub, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Lavender,
                checkedBorderColor = Lavender,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun LinkRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = Sub, fontSize = 13.sp)
        Icon(Icons.Filled.ChevronRight, null, tint = Color.White.copy(alpha = 0.45f))
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: String,
    current: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(value, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
        }
        Slider(
            value = current,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFFB9A3FF),
                inactiveTrackColor = Color.White.copy(alpha = 0.18f)
            )
        )
    }
}

