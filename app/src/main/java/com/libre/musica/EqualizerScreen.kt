package com.libre.musica

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EqualizerScreen(state: AppState) {
    val sliderColors = SliderDefaults.colors(
        thumbColor = Neu.Accent,
        activeTrackColor = Neu.Accent,
        inactiveTrackColor = Neu.Groove,
        activeTickColor = Neu.Accent,
        inactiveTickColor = Neu.Groove
    )
    Column(Modifier.fillMaxSize()) {
        NeuTopBar("Ecualizador", onBack = state.back)
        if (!AudioFx.available) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Tu teléfono no permite usar el ecualizador del sistema, o la música aún no ha empezado. Reproduce algo y vuelve a abrir esta pantalla.",
                    color = Neu.TextDim,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Encendido
            Row(
                Modifier
                    .fillMaxWidth()
                    .neu(20.dp, 7.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Activar ecualizador", color = Neu.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Switch(
                    checked = AudioFx.enabled,
                    onCheckedChange = { AudioFx.turnOn(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Neu.Bg,
                        checkedTrackColor = Neu.Accent,
                        uncheckedThumbColor = Neu.TextDim,
                        uncheckedTrackColor = Neu.Groove,
                        uncheckedBorderColor = Neu.TextFaint
                    )
                )
            }

            Spacer(Modifier.height(22.dp))
            Text("PREAJUSTES", color = Neu.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
            ) {
                itemsIndexed(AudioFx.presets()) { i, name ->
                    NeuPill(name, onClick = { AudioFx.usePreset(i) }, selected = AudioFx.preset == i)
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("BANDAS", color = Neu.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            val range = AudioFx.levelRange
            Column(
                Modifier
                    .fillMaxWidth()
                    .neu(24.dp, 0.dp, pressed = true)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                AudioFx.bandLevels.forEachIndexed { band, level ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(AudioFx.bandLabel(band), color = Neu.TextDim, fontSize = 12.sp, modifier = Modifier.width(62.dp))
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { AudioFx.setBand(band, it.toInt()) },
                            valueRange = range.first.toFloat()..range.last.toFloat(),
                            colors = sliderColors,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "%+.0f dB".format(level / 100f),
                            color = Neu.Text,
                            fontSize = 12.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(52.dp)
                        )
                    }
                }
            }

            if (AudioFx.bassAvailable) {
                Spacer(Modifier.height(22.dp))
                Text("REFUERZO DE GRAVES", color = Neu.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .neu(24.dp, 0.dp, pressed = true)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Slider(
                        value = AudioFx.bassStrength.toFloat(),
                        onValueChange = { AudioFx.setBass(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = sliderColors,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${AudioFx.bassStrength / 10}%",
                        color = Neu.Text,
                        fontSize = 12.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(52.dp)
                    )
                }
            }

            Spacer(Modifier.height(26.dp))
            NeuPill("Restablecer", onClick = { AudioFx.reset() }, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(24.dp))
        }
    }
}
