package com.libre.musica

import androidx.compose.runtime.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.delay

/** Estado del reproductor que observa la interfaz. */
class PlayerUi {
    var isPlaying by mutableStateOf(false)
    var current by mutableStateOf<MediaItem?>(null)
    var meta by mutableStateOf(MediaMetadata.EMPTY)
    var index by mutableIntStateOf(0)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var shuffle by mutableStateOf(false)
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var speed by mutableFloatStateOf(1f)
    var queue by mutableStateOf<List<MediaItem>>(emptyList())

    val currentSongId: Long? get() = current?.songId()
}

@Composable
fun rememberPlayerUi(controller: MediaController?): PlayerUi {
    val ui = remember { PlayerUi() }

    DisposableEffect(controller) {
        val c = controller
        if (c == null) {
            onDispose { }
        } else {
            fun readQueue() {
                ui.queue = (0 until c.mediaItemCount).map { c.getMediaItemAt(it) }
            }

            fun sync() {
                ui.isPlaying = c.isPlaying
                ui.current = c.currentMediaItem
                ui.meta = c.mediaMetadata
                ui.index = c.currentMediaItemIndex
                ui.duration = c.duration.coerceAtLeast(0L)
                ui.position = c.currentPosition
                ui.shuffle = c.shuffleModeEnabled
                ui.repeat = c.repeatMode
                ui.speed = c.playbackParameters.speed
            }

            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (events.contains(Player.EVENT_TIMELINE_CHANGED)) readQueue()
                    sync()
                }
            }
            readQueue()
            sync()
            c.addListener(listener)
            onDispose { c.removeListener(listener) }
        }
    }

    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            ui.position = c.currentPosition
            ui.duration = c.duration.coerceAtLeast(0L)
            delay(250)
        }
    }
    return ui
}

// ---------- Acciones sobre la cola ----------

fun MediaController.playSongs(songs: List<Song>, start: Int = 0, shuffle: Boolean? = null) {
    if (songs.isEmpty()) return
    if (shuffle != null) shuffleModeEnabled = shuffle
    val startIndex = if (shuffle == true) songs.indices.random() else start.coerceIn(0, songs.lastIndex)
    setMediaItems(songs.map { it.toMediaItem() }, startIndex, 0L)
    prepare()
    play()
}

fun MediaController.playItems(items: List<MediaItem>) {
    if (items.isEmpty()) return
    setMediaItems(items, 0, 0L)
    prepare()
    play()
}

fun MediaController.playNext(songs: List<Song>) {
    if (songs.isEmpty()) return
    if (mediaItemCount == 0) playSongs(songs)
    else addMediaItems(currentMediaItemIndex + 1, songs.map { it.toMediaItem() })
}

fun MediaController.enqueue(songs: List<Song>) {
    if (songs.isEmpty()) return
    if (mediaItemCount == 0) playSongs(songs)
    else addMediaItems(songs.map { it.toMediaItem() })
}

fun MediaController.togglePlay() {
    if (isPlaying) pause() else {
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }
}

fun MediaController.cycleRepeat() {
    repeatMode = when (repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    }
}
