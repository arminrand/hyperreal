package com.libre.musica

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)
    private val pendingUris = mutableStateListOf<Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Prefs.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            MaterialTheme(colorScheme = NeuColors) {
                App(controller, pendingUris)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) intent.data?.let { pendingUris.add(it) }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            controller = try {
                future.get()
            } catch (_: Exception) {
                null
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }
}

sealed interface Screen {
    data object Home : Screen
    data class AlbumS(val id: Long) : Screen
    data class ArtistS(val name: String) : Screen
    data class PlaylistS(val id: Long) : Screen
    data object Favorites : Screen
    data object NowPlaying : Screen
    data object Queue : Screen
    data object Equalizer : Screen
    data object Settings : Screen
}

/** Todo lo que las pantallas necesitan para navegar y controlar la música. */
class AppState(
    val controller: MediaController?,
    val library: Library,
    val ui: PlayerUi,
    val go: (Screen) -> Unit,
    val back: () -> Unit,
    val addToPlaylist: (List<Song>) -> Unit,
    val askName: (title: String, initial: String, onDone: (String) -> Unit) -> Unit,
    val confirm: (message: String, onYes: () -> Unit) -> Unit,
    val openTimer: () -> Unit,
    val openSpeed: () -> Unit,
    val openFiles: () -> Unit,
    val toast: (String) -> Unit,
    val rescan: () -> Unit
)

@Composable
fun App(controller: MediaController?, pending: SnapshotStateList<Uri>) {
    val context = LocalContext.current

    // Permiso para leer la música
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permLauncher.launch(permission) }

    // Biblioteca
    var library by remember { mutableStateOf(Library.Empty) }
    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(granted, reloadKey) {
        if (granted) {
            loading = true
            library = withContext(Dispatchers.IO) { Library(MediaScanner.load(context)) }
        }
        loading = false
    }

    val ui = rememberPlayerUi(controller)

    // Archivos abiertos desde otras apps o desde el selector
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) pending.addAll(uris)
    }
    LaunchedEffect(controller, pending.size) {
        val c = controller ?: return@LaunchedEffect
        if (pending.isEmpty()) return@LaunchedEffect
        val uris = pending.toList()
        pending.clear()
        val items = withContext(Dispatchers.IO) { uris.map { externalMediaItem(context, it) } }
        c.playItems(items)
    }

    // Navegación
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val go: (Screen) -> Unit = { s -> if (stack.lastOrNull() != s) stack.add(s) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = stack.size > 1) { back() }

    // Diálogos
    var addSongs by remember { mutableStateOf<List<Song>?>(null) }
    var nameRequest by remember { mutableStateOf<NameRequest?>(null) }
    var confirmRequest by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var showTimer by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }

    val state = AppState(
        controller = controller,
        library = library,
        ui = ui,
        go = go,
        back = back,
        addToPlaylist = { addSongs = it },
        askName = { title, initial, done -> nameRequest = NameRequest(title, initial, done) },
        confirm = { msg, yes -> confirmRequest = msg to yes },
        openTimer = { showTimer = true },
        openSpeed = { showSpeed = true },
        openFiles = { fileLauncher.launch(arrayOf("audio/*", "application/ogg")) },
        toast = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
        rescan = { reloadKey++ }
    )

    // Estado de la pantalla principal que se conserva al navegar
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val songsListState = rememberLazyListState()

    val screen = stack.last()
    val coverColors = rememberCoverColors(ui.current?.songUri(), ui.current?.mediaId)
    val withBackdrop = screen == Screen.NowPlaying || screen == Screen.Settings
    Box(
        Modifier
            .fillMaxSize()
            .background(Neu.Bg)
    ) {
        if (withBackdrop) {
            Backdrop(
                coverColors.first,
                coverColors.second,
                dim = if (screen == Screen.Settings) 0.3f else 0f
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                modifier = Modifier.weight(1f),
                label = "pantallas"
            ) { s ->
                when (s) {
                    Screen.Home -> HomeScreen(
                        state = state,
                        tab = tab,
                        onTab = { tab = it },
                        query = query,
                        onQuery = { query = it },
                        songsListState = songsListState,
                        loading = loading,
                        granted = granted,
                        onGrant = { permLauncher.launch(permission) },
                        onRescan = { reloadKey++ }
                    )
                    is Screen.AlbumS -> AlbumScreen(state, s.id)
                    is Screen.ArtistS -> ArtistScreen(state, s.name)
                    is Screen.PlaylistS -> PlaylistScreen(state, s.id)
                    Screen.Favorites -> FavoritesScreen(state)
                    Screen.NowPlaying -> NowPlayingScreen(state)
                    Screen.Queue -> QueueScreen(state)
                    Screen.Equalizer -> EqualizerScreen(state)
                    Screen.Settings -> SettingsScreen(state, coverColors)
                }
            }
            if (ui.current != null && screen != Screen.NowPlaying) {
                MiniPlayer(state, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
            }
        }
    }

    addSongs?.let { songs ->
        AddToPlaylistDialog(
            songs = songs,
            onDismiss = { addSongs = null },
            onNew = {
                addSongs = null
                state.askName("Nueva playlist", "") { name ->
                    Store.createPlaylist(name, songs.map { it.id })
                    state.toast("Playlist “$name” creada")
                }
            },
            onPick = { p ->
                addSongs = null
                val n = Store.addToPlaylist(p.id, songs.map { it.id })
                state.toast(if (n == 0) "Ya estaba en “${p.name}”" else "Agregado a “${p.name}”")
            }
        )
    }
    nameRequest?.let { r ->
        NameDialog(r.title, r.initial, onDismiss = { nameRequest = null }) {
            nameRequest = null
            r.onDone(it)
        }
    }
    confirmRequest?.let { (msg, yes) ->
        ConfirmDialog(msg, onDismiss = { confirmRequest = null }) {
            confirmRequest = null
            yes()
        }
    }
    if (showTimer) SleepTimerDialog { showTimer = false }
    if (showSpeed) SpeedDialog(ui.speed, onPick = { controller?.setPlaybackSpeed(it) }) { showSpeed = false }
}

class NameRequest(val title: String, val initial: String, val onDone: (String) -> Unit)
