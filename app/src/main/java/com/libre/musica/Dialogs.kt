package com.libre.musica

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
private fun NeuDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit = {},
    dismiss: @Composable () -> Unit = {
        TextButton(onClick = onDismiss) { Text("Cerrar", color = Neu.TextDim) }
    },
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neu.Bg,
        titleContentColor = Neu.Text,
        textContentColor = Neu.Text,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = content,
        confirmButton = confirm,
        dismissButton = dismiss
    )
}

@Composable
fun AddToPlaylistDialog(
    songs: List<Song>,
    onDismiss: () -> Unit,
    onNew: () -> Unit,
    onPick: (Playlist) -> Unit
) {
    NeuDialog(
        title = if (songs.size == 1) "Agregar “${songs[0].title}”" else "Agregar ${songsLabel(songs.size)}",
        onDismiss = onDismiss
    ) {
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            item {
                DialogRow(Icons.Filled.Add, "Nueva playlist…", null, onNew)
            }
            items(Store.playlists, key = { it.id }) { p ->
                DialogRow(Icons.Filled.QueueMusic, p.name, songsLabel(p.songIds.size)) { onPick(p) }
            }
        }
    }
}

@Composable
private fun DialogRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, sub: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Neu.Accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text, color = Neu.Text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = Neu.TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        try {
            focus.requestFocus()
        } catch (_: Exception) {
        }
    }
    NeuDialog(
        title = title,
        onDismiss = onDismiss,
        confirm = {
            TextButton(onClick = { if (text.isNotBlank()) onDone(text.trim()) }, enabled = text.isNotBlank()) {
                Text("Guardar", color = Neu.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismiss = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Neu.TextDim) } }
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = { Text("Nombre") },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Neu.Accent,
                unfocusedBorderColor = Neu.TextFaint,
                cursorColor = Neu.Accent
            )
        )
    }
}

@Composable
fun ConfirmDialog(message: String, onDismiss: () -> Unit, onYes: () -> Unit) {
    NeuDialog(
        title = "¿Seguro?",
        onDismiss = onDismiss,
        confirm = { TextButton(onClick = onYes) { Text("Sí", color = Neu.Accent, fontWeight = FontWeight.Bold) } },
        dismiss = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Neu.TextDim) } }
    ) {
        Text(message, color = Neu.Text)
    }
}

@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    val endsAt = SleepTimer.endsAt
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endsAt) {
        while (endsAt != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    NeuDialog(title = "Temporizador para dormir", onDismiss = onDismiss) {
        Column {
            if (endsAt != null) {
                Text(
                    "La música se pausará en ${formatTime(endsAt - now)}",
                    color = Neu.Accent,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
            }
            val options = listOf(5, 10, 15, 30, 45, 60, 90, 120)
            options.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { m ->
                        NeuPill(
                            text = if (m < 60) "$m min" else "${m / 60} h",
                            onClick = { SleepTimer.start(m); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (endsAt != null) {
                NeuPill("Apagar temporizador", onClick = { SleepTimer.cancel(); onDismiss() }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun SpeedDialog(current: Float, onPick: (Float) -> Unit, onDismiss: () -> Unit) {
    NeuDialog(title = "Velocidad", onDismiss = onDismiss) {
        Column {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { v ->
                        NeuPill(
                            text = speedLabel(v),
                            onClick = { onPick(v); onDismiss() },
                            selected = kotlin.math.abs(current - v) < 0.01f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

fun speedLabel(v: Float): String =
    if (v == v.toInt().toFloat()) "${v.toInt()}x" else "${v}x".replace(".0x", "x")
