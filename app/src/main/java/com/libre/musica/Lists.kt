package com.libre.musica

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

typealias MenuExtra = @Composable ColumnScope.(close: () -> Unit) -> Unit

@Composable
fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = Neu.Text) },
        onClick = onClick,
        leadingIcon = { Icon(icon, null, tint = Neu.TextDim) }
    )
}

/** Menú de opciones de una canción. */
@Composable
fun SongMenu(
    song: Song,
    state: AppState,
    expanded: Boolean,
    onDismiss: () -> Unit,
    showAlbum: Boolean = true,
    showArtist: Boolean = true,
    extra: MenuExtra? = null
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = NeuColors.surfaceContainer) {
        MenuItem("Reproducir siguiente", Icons.Filled.SkipNext) {
            onDismiss(); state.controller?.playNext(listOf(song)); state.toast("Sonará después")
        }
        MenuItem("Agregar a la cola", Icons.Filled.QueueMusic) {
            onDismiss(); state.controller?.enqueue(listOf(song)); state.toast("Agregada a la cola")
        }
        MenuItem("Agregar a playlist", Icons.Filled.PlaylistAdd) {
            onDismiss(); state.addToPlaylist(listOf(song))
        }
        val fav = Store.isFavorite(song.id)
        MenuItem(if (fav) "Quitar de favoritos" else "Agregar a favoritos", if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder) {
            onDismiss(); Store.toggleFavorite(song.id)
        }
        if (showAlbum) MenuItem("Ir al álbum", Icons.Filled.Album) {
            onDismiss(); state.go(Screen.AlbumS(song.albumId))
        }
        if (showArtist) MenuItem("Ir al artista", Icons.Filled.Person) {
            onDismiss(); state.go(Screen.ArtistS(song.artist))
        }
        extra?.invoke(this, onDismiss)
    }
}

/** Fila de canción. La que suena se ve como tarjeta en relieve, igual que en el diseño. */
@Composable
fun SongRow(
    song: Song,
    state: AppState,
    isCurrent: Boolean,
    onClick: () -> Unit,
    number: Int? = null,
    showAlbum: Boolean = true,
    showArtist: Boolean = true,
    extra: MenuExtra? = null
) {
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(if (isCurrent) Modifier.neu(18.dp, 7.dp) else Modifier)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (number != null) {
            Text(
                "$number",
                modifier = Modifier.width(30.dp),
                color = if (isCurrent) Neu.Accent else Neu.TextFaint,
                fontSize = 17.sp,
                textAlign = TextAlign.Center
            )
        } else {
            AlbumArt(song.uri, Modifier.size(46.dp), radius = 12.dp, px = 128)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isCurrent) Neu.Accent else Neu.Text,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist,
                color = Neu.TextDim,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Opciones", tint = Neu.TextFaint)
            }
            SongMenu(song, state, menu, { menu = false }, showAlbum, showArtist, extra)
        }
    }
}

/** Pantalla de lista como la de la derecha del diseño. */
@Composable
fun TrackListScreen(
    state: AppState,
    title: String,
    subtitle: String,
    songs: List<Song>,
    cover: Uri?,
    coverIcon: ImageVector? = null,
    showAlbum: Boolean = true,
    showArtist: Boolean = true,
    emptyText: String = "No hay canciones",
    topMenu: MenuExtra? = null,
    rowExtra: ((index: Int) -> MenuExtra)? = null
) {
    val current = state.ui.currentSongId
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        NeuTopBar(title, onBack = state.back) {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, "Más", tint = Neu.TextDim)
                }
                DropdownMenu(menu, { menu = false }, containerColor = NeuColors.surfaceContainer) {
                    MenuItem("Reproducir todo", Icons.Filled.PlayArrow) {
                        menu = false; state.controller?.playSongs(songs, 0, shuffle = false)
                    }
                    MenuItem("Reproducir siguiente", Icons.Filled.SkipNext) {
                        menu = false; state.controller?.playNext(songs); state.toast("Sonarán después")
                    }
                    MenuItem("Agregar a la cola", Icons.Filled.QueueMusic) {
                        menu = false; state.controller?.enqueue(songs); state.toast("Agregadas a la cola")
                    }
                    MenuItem("Agregar a playlist", Icons.Filled.PlaylistAdd) {
                        menu = false; state.addToPlaylist(songs)
                    }
                    topMenu?.invoke(this) { menu = false }
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 12.dp, bottom = 16.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeuCircleButton(Icons.Filled.Shuffle, "Aleatorio", {
                            state.controller?.playSongs(songs, shuffle = true)
                        }, size = 50.dp)
                        Spacer(Modifier.width(26.dp))
                        Box(
                            Modifier
                                .size(150.dp)
                                .neu(30.dp, 10.dp)
                                .padding(12.dp)
                        ) {
                            if (cover == null && coverIcon != null) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .neu(22.dp, 0.dp, pressed = true),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(coverIcon, null, tint = Neu.Accent, modifier = Modifier.size(52.dp))
                                }
                            } else {
                                AlbumArt(cover, Modifier.fillMaxSize(), radius = 22.dp, px = 400)
                            }
                        }
                        Spacer(Modifier.width(26.dp))
                        NeuCircleButton(Icons.Filled.PlayArrow, "Reproducir", {
                            state.controller?.playSongs(songs, 0, shuffle = false)
                        }, size = 50.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(subtitle, color = Neu.TextDim, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                }
            }
            if (songs.isEmpty()) {
                item {
                    Text(
                        emptyText,
                        color = Neu.TextDim,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            itemsIndexed(songs, key = { i, s -> "$i-${s.id}" }) { i, song ->
                SongRow(
                    song = song,
                    state = state,
                    isCurrent = song.id == current,
                    onClick = { state.controller?.playSongs(songs, i) },
                    number = i + 1,
                    showAlbum = showAlbum,
                    showArtist = showArtist,
                    extra = rowExtra?.invoke(i)
                )
            }
        }
    }
}

@Composable
fun AlbumScreen(state: AppState, id: Long) {
    val album = state.library.album(id)
    if (album == null) {
        MissingScreen(state, "Álbum no encontrado"); return
    }
    val total = album.songs.sumOf { it.duration }
    TrackListScreen(
        state = state,
        title = "${album.artist} • ${album.title}",
        subtitle = listOfNotNull(
            album.year.takeIf { it > 0 }?.toString(),
            songsLabel(album.songs.size),
            formatTime(total)
        ).joinToString("  ·  "),
        songs = album.songs,
        cover = album.songs.first().uri,
        showAlbum = false,
        topMenu = { close ->
            MenuItem("Ir al artista", Icons.Filled.Person) { close(); state.go(Screen.ArtistS(album.artist)) }
        }
    )
}

@Composable
fun ArtistScreen(state: AppState, name: String) {
    val artist = state.library.artist(name)
    if (artist == null) {
        MissingScreen(state, "Artista no encontrado"); return
    }
    TrackListScreen(
        state = state,
        title = artist.name,
        subtitle = "${songsLabel(artist.songs.size)}  ·  ${artist.albumCount} álbum${if (artist.albumCount == 1) "" else "es"}",
        songs = artist.songs,
        cover = artist.songs.first().uri,
        showArtist = false
    )
}

@Composable
fun PlaylistScreen(state: AppState, id: Long) {
    val playlist = Store.playlist(id)
    if (playlist == null) {
        MissingScreen(state, "Playlist no encontrada"); return
    }
    val songs = state.library.songsOf(playlist.songIds)
    // Índices reales dentro de la playlist (por si alguna canción ya no existe)
    val realIndex = playlist.songIds.mapIndexedNotNull { i, sid -> if (state.library.byId.containsKey(sid)) i else null }
    TrackListScreen(
        state = state,
        title = playlist.name,
        subtitle = "${songsLabel(songs.size)}  ·  ${formatTime(songs.sumOf { it.duration })}",
        songs = songs,
        cover = songs.firstOrNull()?.uri,
        coverIcon = Icons.Filled.QueueMusic,
        emptyText = "Playlist vacía. Agrega canciones desde el menú ⋮ de cualquier canción.",
        topMenu = { close ->
            MenuItem("Renombrar", Icons.Filled.Edit) {
                close(); state.askName("Renombrar playlist", playlist.name) { Store.rename(id, it) }
            }
            MenuItem("Eliminar playlist", Icons.Filled.Delete) {
                close()
                state.confirm("Se eliminará “${playlist.name}”. Las canciones no se borran del teléfono.") {
                    Store.deletePlaylist(id); state.back()
                }
            }
        },
        rowExtra = { i ->
            menu@{ close ->
                val real = realIndex.getOrNull(i) ?: return@menu
                if (i > 0) MenuItem("Subir", Icons.Filled.KeyboardArrowUp) {
                    close(); Store.moveInPlaylist(id, real, realIndex[i - 1])
                }
                if (i < realIndex.lastIndex) MenuItem("Bajar", Icons.Filled.KeyboardArrowDown) {
                    close(); Store.moveInPlaylist(id, real, realIndex[i + 1])
                }
                MenuItem("Quitar de la playlist", Icons.Filled.RemoveCircleOutline) {
                    close(); Store.removeFromPlaylist(id, real)
                }
            }
        }
    )
}

@Composable
fun FavoritesScreen(state: AppState) {
    val songs = state.library.songsOf(Store.favorites.reversed())
    TrackListScreen(
        state = state,
        title = "Favoritos",
        subtitle = songsLabel(songs.size),
        songs = songs,
        cover = null,
        coverIcon = Icons.Filled.Favorite,
        emptyText = "Toca el ♥ en cualquier canción para guardarla aquí."
    )
}

@Composable
fun MissingScreen(state: AppState, text: String) {
    Column(Modifier.fillMaxSize()) {
        NeuTopBar("", onBack = state.back)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text, color = Neu.TextDim)
        }
    }
}

/** Cola de reproducción: saltar, reordenar, quitar y guardar como playlist. */
@Composable
fun QueueScreen(state: AppState) {
    val ui = state.ui
    val c = state.controller
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (ui.queue.isNotEmpty()) listState.scrollToItem((ui.index - 2).coerceAtLeast(0))
    }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        NeuTopBar("Cola de reproducción", onBack = state.back) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Más", tint = Neu.TextDim) }
                DropdownMenu(menu, { menu = false }, containerColor = NeuColors.surfaceContainer) {
                    MenuItem("Guardar como playlist", Icons.Filled.PlaylistAdd) {
                        menu = false
                        val ids = ui.queue.mapNotNull { it.songId() }
                        state.askName("Guardar cola como playlist", "") { name ->
                            Store.createPlaylist(name, ids); state.toast("Playlist “$name” creada")
                        }
                    }
                    MenuItem("Vaciar cola", Icons.Filled.ClearAll) {
                        menu = false
                        state.confirm("Se detendrá la música y se vaciará la cola.") { c?.clearMediaItems(); state.back() }
                    }
                }
            }
        }
        Text(
            "${songsLabel(ui.queue.size)}${if (ui.shuffle) "  ·  orden aleatorio activado" else ""}",
            color = Neu.TextDim,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            textAlign = TextAlign.Center
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 12.dp, bottom = 16.dp)
        ) {
            itemsIndexed(ui.queue, key = { i, item -> "$i-${item.mediaId}" }) { i, item ->
                val isCurrent = i == ui.index
                var rowMenu by remember { mutableStateOf(false) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .then(if (isCurrent) Modifier.neu(18.dp, 7.dp) else Modifier)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { c?.seekTo(i, 0L); c?.play() }
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCurrent) {
                        Icon(Icons.Filled.GraphicEq, null, tint = Neu.Accent, modifier = Modifier.width(30.dp))
                    } else {
                        Text("${i + 1}", Modifier.width(30.dp), color = Neu.TextFaint, fontSize = 15.sp, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.mediaMetadata.titleText(),
                            color = if (isCurrent) Neu.Accent else Neu.Text,
                            fontSize = 15.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            item.mediaMetadata.artistText(),
                            color = Neu.TextDim,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(onClick = { rowMenu = true }) {
                            Icon(Icons.Filled.MoreVert, "Opciones", tint = Neu.TextFaint)
                        }
                        DropdownMenu(rowMenu, { rowMenu = false }, containerColor = NeuColors.surfaceContainer) {
                            if (i > 0) MenuItem("Subir", Icons.Filled.KeyboardArrowUp) {
                                rowMenu = false; c?.moveMediaItem(i, i - 1)
                            }
                            if (i < ui.queue.lastIndex) MenuItem("Bajar", Icons.Filled.KeyboardArrowDown) {
                                rowMenu = false; c?.moveMediaItem(i, i + 1)
                            }
                            MenuItem("Quitar de la cola", Icons.Filled.RemoveCircleOutline) {
                                rowMenu = false; c?.removeMediaItem(i)
                            }
                        }
                    }
                }
            }
        }
    }
}
