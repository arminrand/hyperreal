package com.libre.musica

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

private val Dim = Color.White.copy(alpha = 0.55f)

/** Pantalla "Reproduciendo": portada en punta, nombre a la izquierda, rueda oscura. */
@Composable
fun NowPlayingScreen(state: AppState) {
    val ui = state.ui
    val c = state.controller
    val item = ui.current
    val song = ui.currentSongId?.let { state.library.byId[it] }
    var menu by remember { mutableStateOf(false) }

    if (item == null) {
        MissingScreen(state, "No hay nada sonando"); return
    }
    val title = ui.meta.titleText().ifBlank { song?.title ?: "" }
    val artist = ui.meta.artistText().ifBlank { song?.artist ?: "" }
    val fav = Store.isFavorite(song?.id)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val coverSize: Dp = minOf(maxWidth * 0.72f, maxHeight * 0.36f)
        val wheelSize: Dp = minOf(maxWidth * 0.62f, maxHeight * 0.29f)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.35f))

            // Portada con esquinas en punta
            Box(
                Modifier
                    .size(coverSize)
                    .shadow(28.dp, RectangleShape, ambientColor = Color.Black, spotColor = Color.Black)
            ) {
                AlbumArt(item.songUri(), Modifier.fillMaxSize(), radius = 0.dp, px = 720)
            }

            Spacer(Modifier.height(24.dp))

            // Nombre
            Column(Modifier.fillMaxWidth()) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    artist,
                    color = Dim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable(enabled = song != null) { song?.let { state.go(Screen.ArtistS(it.artist)) } }
                )
            }

            Spacer(Modifier.height(16.dp))
            ThinSeekBar(ui.position, ui.duration, onSeek = { c?.seekTo(it); ui.position = it })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(ui.position), color = Dim, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (ui.queue.isNotEmpty()) {
                    Text("${ui.index + 1} de ${ui.queue.size}", color = Dim, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(formatTime(ui.duration), color = Dim, fontSize = 12.sp)
            }

            // Repetir / Aleatorio
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { c?.cycleRepeat() }) {
                    Icon(
                        if (ui.repeat == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = "Repetir",
                        tint = if (ui.repeat != Player.REPEAT_MODE_OFF) Color.White else Dim
                    )
                }
                IconButton(onClick = { c?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }) {
                    Icon(Icons.Filled.Shuffle, "Aleatorio", tint = if (ui.shuffle) Color.White else Dim)
                }
            }

            DarkWheel(
                size = wheelSize,
                isPlaying = ui.isPlaying,
                onMenu = state.back,
                onPrev = { c?.seekToPrevious() },
                onNext = { c?.seekToNext() },
                onPlayPause = { c?.togglePlay() }
            )

            Spacer(Modifier.weight(0.4f))

            // Abajo: volver y menú
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = state.back) {
                    Icon(Icons.Filled.Undo, "Volver", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.QueueMusic, "Más opciones", tint = Color.White)
                    }
                    DropdownMenu(menu, { menu = false }, containerColor = NeuColors.surfaceContainer) {
                        MenuItem("Cola de reproducción", Icons.Filled.QueueMusic) { menu = false; state.go(Screen.Queue) }
                        if (song != null) {
                            MenuItem(if (fav) "Quitar de favoritos" else "Agregar a favoritos", if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder) {
                                menu = false; Store.toggleFavorite(song.id)
                            }
                            MenuItem("Agregar a playlist", Icons.Filled.PlaylistAdd) { menu = false; state.addToPlaylist(listOf(song)) }
                            MenuItem("Ir al álbum", Icons.Filled.Album) { menu = false; state.go(Screen.AlbumS(song.albumId)) }
                            MenuItem("Ir al artista", Icons.Filled.Person) { menu = false; state.go(Screen.ArtistS(song.artist)) }
                        }
                        MenuItem("Ecualizador", Icons.Filled.Equalizer) { menu = false; state.go(Screen.Equalizer) }
                        MenuItem("Temporizador para dormir", Icons.Filled.Timer) { menu = false; state.openTimer() }
                        MenuItem("Velocidad (${speedLabel(ui.speed)})", Icons.Filled.Speed) { menu = false; state.openSpeed() }
                        MenuItem("Ajustes", Icons.Filled.Settings) { menu = false; state.go(Screen.Settings) }
                    }
                }
            }
        }
    }
}

/** Barra de progreso delgada con punto blanco. Se puede tocar o arrastrar. */
@Composable
fun ThinSeekBar(position: Long, duration: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val frac = dragFrac ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val dur by rememberUpdatedState(duration)
    val seek by rememberUpdatedState(onSeek)
    Box(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                val r = 6.dp.toPx()
                detectTapGestures { o ->
                    seek((((o.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f) * dur).toLong())
                }
            }
            .pointerInput(Unit) {
                val r = 6.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFrac = ((o.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f) },
                    onDragEnd = {
                        dragFrac?.let { seek((it * dur).toLong()) }
                        dragFrac = null
                    },
                    onDragCancel = { dragFrac = null }
                ) { change, _ ->
                    change.consume()
                    dragFrac = ((change.position.x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)
                }
            }
            .drawWithCache {
                val r = 6.dp.toPx()
                val th = 3.dp.toPx()
                onDrawBehind {
                    val cy = size.height / 2
                    val left = r
                    val right = size.width - r
                    val x = left + (right - left) * frac
                    drawRoundRect(
                        Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(left, cy - th / 2),
                        size = Size(right - left, th),
                        cornerRadius = CornerRadius(th / 2)
                    )
                    drawRoundRect(
                        Color.White,
                        topLeft = Offset(left, cy - th / 2),
                        size = Size((x - left).coerceAtLeast(0f), th),
                        cornerRadius = CornerRadius(th / 2)
                    )
                    drawCircle(Color.White, radius = if (dragFrac != null) r * 1.3f else r, center = Offset(x, cy))
                }
            }
    )
}

/** Rueda oscura: biblioteca arriba, anterior/siguiente a los lados, play/pausa abajo. */
@Composable
fun DarkWheel(
    size: Dp,
    isPlaying: Boolean,
    onMenu: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPlayPause: () -> Unit
) {
    val btn = size * 0.24f
    val icon = size * 0.1f
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xC7141416))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)), CircleShape)
    ) {
        WheelSpot(Alignment.TopCenter, btn, onMenu, "Biblioteca") {
            Icon(Icons.Filled.GridView, null, tint = Color.White, modifier = Modifier.size(icon))
        }
        WheelSpot(Alignment.CenterStart, btn, onPrev, "Anterior") {
            Icon(Icons.Filled.FastRewind, null, tint = Color.White, modifier = Modifier.size(icon * 1.3f))
        }
        WheelSpot(Alignment.CenterEnd, btn, onNext, "Siguiente") {
            Icon(Icons.Filled.FastForward, null, tint = Color.White, modifier = Modifier.size(icon * 1.3f))
        }
        WheelSpot(Alignment.BottomCenter, btn, onPlayPause, if (isPlaying) "Pausa" else "Reproducir") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.PlayArrow, null, tint = Color.White,
                    modifier = Modifier.size(icon * 1.15f).alpha(if (isPlaying) 0.45f else 1f)
                )
                Icon(
                    Icons.Filled.Pause, null, tint = Color.White,
                    modifier = Modifier.size(icon * 1.15f).alpha(if (isPlaying) 1f else 0.45f)
                )
            }
        }
        // Centro hundido: también es play/pausa
        Box(
            Modifier
                .align(Alignment.Center)
                .size(size * 0.36f)
                .clip(CircleShape)
                .background(Color(0xFF070708))
                .clickable(onClick = onPlayPause)
        )
    }
}

@Composable
private fun BoxScope.WheelSpot(
    alignment: Alignment,
    size: Dp,
    onClick: () -> Unit,
    label: String,
    content: @Composable () -> Unit
) {
    Box(
        Modifier
            .align(alignment)
            .padding(size * 0.15f)
            .size(size)
            .clip(CircleShape)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Mini reproductor de abajo, como en el diseño. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(state: AppState, modifier: Modifier = Modifier) {
    val ui = state.ui
    val item = ui.current ?: return
    val songId = ui.currentSongId
    val fav = Store.isFavorite(songId)
    val progress = if (ui.duration > 0) (ui.position.toFloat() / ui.duration).coerceIn(0f, 1f) else 0f
    Column(
        modifier
            .fillMaxWidth()
            .neu(22.dp, 9.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { state.go(Screen.NowPlaying) }
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArt(item.songUri(), Modifier.size(44.dp), radius = 12.dp, px = 128)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ui.meta.titleText(),
                    color = Neu.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    ui.meta.artistText(),
                    color = Neu.TextDim,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { songId?.let { Store.toggleFavorite(it) } }, enabled = songId != null) {
                Icon(
                    if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    "Favorito",
                    tint = if (fav) Neu.Accent else Neu.TextDim
                )
            }
            IconButton(onClick = { state.controller?.togglePlay() }) {
                Icon(
                    if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (ui.isPlaying) "Pausa" else "Reproducir",
                    tint = Neu.Text,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = { state.controller?.seekToNext() }) {
                Icon(Icons.Filled.SkipNext, "Siguiente", tint = Neu.TextDim)
            }
        }
        // Línea de progreso
        Box(
            Modifier
                .padding(horizontal = 18.dp)
                .padding(bottom = 8.dp)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .drawWithCache {
                    onDrawBehind {
                        drawRect(Neu.Groove)
                        drawRect(Neu.Accent.copy(alpha = 0.7f), size = Size(size.width * progress, size.height))
                    }
                }
        )
    }
}

