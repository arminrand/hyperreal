package com.libre.musica

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val tabs = listOf("Canciones", "Álbumes", "Artistas", "Playlists")
private val sortNames = listOf("Título", "Artista", "Álbum", "Recientes", "Duración")

@Composable
fun HomeScreen(
    state: AppState,
    tab: Int,
    onTab: (Int) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    songsListState: LazyListState,
    loading: Boolean,
    granted: Boolean,
    onGrant: () -> Unit,
    onRescan: () -> Unit
) {
    var searching by remember { mutableStateOf(query.isNotEmpty()) }
    var menu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        // Encabezado
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Hyperreal",
                color = Neu.Text,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            NeuCircleButton(Icons.Filled.Search, "Buscar", {
                searching = !searching
                if (!searching) onQuery("")
            }, size = 42.dp, active = searching)
            Spacer(Modifier.width(14.dp))
            Box {
                NeuCircleButton(Icons.Filled.MoreHoriz, "Más", { menu = true }, size = 42.dp)
                DropdownMenu(menu, { menu = false }, containerColor = NeuColors.surfaceContainer) {
                    MenuItem("Abrir archivos de audio", Icons.Filled.FolderOpen) { menu = false; state.openFiles() }
                    MenuItem("Ecualizador", Icons.Filled.Equalizer) { menu = false; state.go(Screen.Equalizer) }
                    MenuItem("Temporizador para dormir", Icons.Filled.Timer) { menu = false; state.openTimer() }
                    MenuItem("Cola de reproducción", Icons.Filled.QueueMusic) { menu = false; state.go(Screen.Queue) }
                    MenuItem("Buscar música nueva", Icons.Filled.Refresh) { menu = false; onRescan() }
                    MenuItem("Ajustes", Icons.Filled.Settings) { menu = false; state.go(Screen.Settings) }
                }
            }
        }

        if (searching) SearchField(query, onQuery)

        if (!granted) {
            Center {
                Text("Necesito permiso para leer tu música", color = Neu.Text)
                Spacer(Modifier.height(16.dp))
                NeuPill("Dar permiso", onGrant)
                Spacer(Modifier.height(12.dp))
                NeuPill("Abrir archivos", state.openFiles, icon = Icons.Filled.FolderOpen)
            }
            return@Column
        }
        if (loading && state.library.songs.isEmpty()) {
            Center { CircularProgressIndicator(color = Neu.Accent) }
            return@Column
        }

        if (query.isNotBlank()) {
            SearchResults(state, query)
            return@Column
        }

        // Pestañas
        LazyRow(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(tabs) { i, name ->
                NeuPill(name, onClick = { onTab(i) }, selected = tab == i)
            }
        }

        when (tab) {
            0 -> SongsTab(state, songsListState)
            1 -> AlbumsTab(state)
            2 -> ArtistsTab(state)
            else -> PlaylistsTab(state)
        }
    }
}

@Composable
private fun Center(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (_: Exception) {
        }
    }
    Row(
        Modifier
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(48.dp)
            .neu(24.dp, 0.dp, pressed = true)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = Neu.TextFaint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Canción, artista o álbum", color = Neu.TextFaint, fontSize = 15.sp)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(color = Neu.Text, fontSize = 15.sp),
                cursorBrush = SolidColor(Neu.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Filled.Close, "Borrar", tint = Neu.TextDim,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable { onQuery("") }
            )
        }
    }
}

@Composable
private fun SearchResults(state: AppState, query: String) {
    val lib = state.library
    val q = query.trim()
    val songs = remember(lib, q) {
        lib.songs.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }
    }
    val albums = remember(lib, q) { lib.albums.filter { it.title.contains(q, true) || it.artist.contains(q, true) }.take(10) }
    val artists = remember(lib, q) { lib.artists.filter { it.name.contains(q, true) }.take(10) }
    val current = state.ui.currentSongId

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 10.dp, bottom = 16.dp)) {
        if (artists.isNotEmpty()) {
            item { SectionTitle("Artistas") }
            items(artists, key = { "ar-" + it.name }) { a -> ArtistRow(state, a) }
        }
        if (albums.isNotEmpty()) {
            item { SectionTitle("Álbumes") }
            items(albums, key = { "al-" + it.id }) { a -> AlbumRow(state, a) }
        }
        item { SectionTitle("Canciones (${songs.size})") }
        if (songs.isEmpty()) {
            item { Text("Sin resultados", color = Neu.TextDim, modifier = Modifier.padding(8.dp)) }
        }
        itemsIndexed(songs, key = { _, s -> "s-" + s.id }) { i, s ->
            SongRow(s, state, s.id == current, onClick = { state.controller?.playSongs(songs, i) })
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = Neu.TextDim,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun SongsTab(state: AppState, listState: LazyListState) {
    val lib = state.library
    val sort = Store.sort
    val songs = remember(lib, sort) {
        when (sort) {
            1 -> lib.songs.sortedWith(compareBy<Song>({ it.artist.lowercase() }, { it.album.lowercase() }, { it.track }))
            2 -> lib.songs.sortedWith(compareBy<Song>({ it.album.lowercase() }, { it.track }))
            3 -> lib.songs.sortedByDescending { it.dateAdded }
            4 -> lib.songs.sortedByDescending { it.duration }
            else -> lib.songs
        }
    }
    val current = state.ui.currentSongId
    var sortMenu by remember { mutableStateOf(false) }

    if (songs.isEmpty()) {
        Center {
            Text(
                "No encontré música en el teléfono.\nPuedes abrir archivos sueltos desde el menú ⋯",
                color = Neu.TextDim,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            NeuPill("Abrir archivos", state.openFiles, icon = Icons.Filled.FolderOpen)
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 10.dp, bottom = 16.dp)
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeuPill("Reproducir", { state.controller?.playSongs(songs, 0, shuffle = false) }, icon = Icons.Filled.PlayArrow)
                Spacer(Modifier.width(12.dp))
                NeuPill("Aleatorio", { state.controller?.playSongs(songs, shuffle = true) }, icon = Icons.Filled.Shuffle)
                Spacer(Modifier.weight(1f))
                Box {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { sortMenu = true }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Sort, null, tint = Neu.TextDim, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(sortNames[sort.coerceIn(0, sortNames.lastIndex)], color = Neu.TextDim, fontSize = 12.sp)
                    }
                    DropdownMenu(sortMenu, { sortMenu = false }, containerColor = NeuColors.surfaceContainer) {
                        sortNames.forEachIndexed { i, n ->
                            DropdownMenuItem(
                                text = { Text(n, color = if (i == sort) Neu.Accent else Neu.Text) },
                                onClick = { sortMenu = false; Store.changeSort(i) }
                            )
                        }
                    }
                }
            }
            Text(
                songsLabel(songs.size),
                color = Neu.TextFaint,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
            )
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(s, state, s.id == current, onClick = { state.controller?.playSongs(songs, i) })
        }
    }
}

@Composable
private fun AlbumsTab(state: AppState) {
    val albums = state.library.albums
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("${albums.size} álbumes", color = Neu.TextFaint, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        }
        items(albums, key = { it.id }) { a ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .neu(22.dp, 8.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { state.go(Screen.AlbumS(a.id)) }
                    .padding(10.dp)
            ) {
                AlbumArt(
                    a.songs.first().uri,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    radius = 16.dp,
                    px = 320
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    a.title,
                    color = Neu.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Text(
                    a.artist,
                    color = Neu.TextDim,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(state: AppState) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        items(state.library.artists, key = { it.name }) { a -> ArtistRow(state, a) }
    }
}

@Composable
private fun ArtistRow(state: AppState, a: Artist) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { state.go(Screen.ArtistS(a.name)) }
            .padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(54.dp)
                .neu(999.dp, 5.dp)
                .padding(5.dp)
        ) {
            AlbumArt(a.songs.first().uri, Modifier.fillMaxSize(), radius = 999.dp, px = 128)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, color = Neu.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${songsLabel(a.songs.size)} · ${a.albumCount} álbum${if (a.albumCount == 1) "" else "es"}",
                color = Neu.TextDim,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun AlbumRow(state: AppState, a: Album) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { state.go(Screen.AlbumS(a.id)) }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(a.songs.first().uri, Modifier.size(50.dp), radius = 12.dp, px = 128)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, color = Neu.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.artist, color = Neu.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaylistsTab(state: AppState) {
    val lib = state.library
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        item {
            Row(Modifier.padding(start = 2.dp, top = 2.dp, bottom = 12.dp)) {
                NeuPill("Nueva playlist", {
                    state.askName("Nueva playlist", "") { name ->
                        Store.createPlaylist(name); state.toast("Playlist “$name” creada")
                    }
                }, icon = Icons.Filled.Add)
            }
        }
        item {
            PlaylistRow(
                name = "Favoritos",
                sub = songsLabel(lib.songsOf(Store.favorites).size),
                icon = Icons.Filled.Favorite,
                onClick = { state.go(Screen.Favorites) }
            )
        }
        items(Store.playlists, key = { it.id }) { p ->
            var menu by remember { mutableStateOf(false) }
            PlaylistRow(
                name = p.name,
                sub = songsLabel(lib.songsOf(p.songIds).size),
                icon = Icons.Filled.QueueMusic,
                onClick = { state.go(Screen.PlaylistS(p.id)) },
                trailing = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opciones", tint = Neu.TextFaint) }
                        DropdownMenu(menu, { menu = false }, containerColor = NeuColors.surfaceContainer) {
                            MenuItem("Reproducir", Icons.Filled.PlayArrow) {
                                menu = false; state.controller?.playSongs(lib.songsOf(p.songIds), 0, shuffle = false)
                            }
                            MenuItem("Aleatorio", Icons.Filled.Shuffle) {
                                menu = false; state.controller?.playSongs(lib.songsOf(p.songIds), shuffle = true)
                            }
                            MenuItem("Renombrar", Icons.Filled.Edit) {
                                menu = false; state.askName("Renombrar playlist", p.name) { Store.rename(p.id, it) }
                            }
                            MenuItem("Eliminar", Icons.Filled.Delete) {
                                menu = false
                                state.confirm("Se eliminará “${p.name}”. Las canciones no se borran del teléfono.") {
                                    Store.deletePlaylist(p.id)
                                }
                            }
                        }
                    }
                }
            )
        }
        if (Store.playlists.isEmpty()) {
            item {
                Text(
                    "Crea una playlist y agrégale canciones con el menú ⋮ de cada canción.",
                    color = Neu.TextDim,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .neu(20.dp, 7.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(46.dp)
                .neu(14.dp, 0.dp, pressed = true),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Neu.Accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Neu.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Neu.TextDim, fontSize = 12.sp)
        }
        trailing()
    }
}
