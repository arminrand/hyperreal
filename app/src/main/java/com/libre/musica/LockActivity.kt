package com.libre.musica

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reproductor que aparece encima de la pantalla de bloqueo. Se quita deslizando hacia arriba. */
class LockActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)

    // Si desbloqueas con huella o PIN, esta pantalla se cierra sola
    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        Store.init(this)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        try {
            ContextCompat.registerReceiver(
                this, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
        }
        setContent {
            MaterialTheme(colorScheme = NeuColors) {
                LockScreen(controller, onDismiss = { finish() })
            }
        }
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

    override fun onDestroy() {
        try {
            unregisterReceiver(unlocked)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}

@Composable
fun LockScreen(controller: MediaController?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ui = rememberPlayerUi(controller)
    val item = ui.current
    val song = ui.currentSongId
    val fav = Store.isFavorite(song)
    val (c1, c2) = rememberCoverColors(item?.songUri(), item?.mediaId)

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val timeText = remember(now / 60000) {
        android.text.format.DateFormat.getTimeFormat(context).format(Date(now))
    }
    val dateText = remember(now / 60000) {
        SimpleDateFormat("EEE d MMM", Locale("es")).format(Date(now))
            .replace(".", "")
            .replaceFirstChar { it.uppercase() }
    }

    var drag by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxSize()
            .background(DeepBg)
            .pointerInput(Unit) {
                val limit = 140.dp.toPx()
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (drag < -limit) onDismiss()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f }
                ) { change, dy ->
                    change.consume()
                    drag = (drag + dy).coerceAtMost(0f)
                }
            }
            .graphicsLayer {
                translationY = drag * 0.6f
                alpha = (1f + drag / 900f).coerceIn(0.3f, 1f)
            }
    ) {
        Backdrop(c1, c2, dim = 0.25f, animate = Prefs.lockAnim)

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 34.dp)
                .padding(top = 28.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(timeText, color = Color.White.copy(alpha = 0.85f), fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(12.dp))
                Text(dateText, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.weight(0.5f))

            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(30.dp, RectangleShape, ambientColor = Color.Black, spotColor = Color.Black)
            ) {
                AlbumArt(item?.songUri(), Modifier.fillMaxSize(), radius = 0.dp, px = 720)
            }

            Spacer(Modifier.height(40.dp))

            // Tarjeta de controles
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xB026262A), RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    ui.meta.titleText(),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    ui.meta.artistText(),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(ui.position), color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                    ThinSeekBar(
                        ui.position,
                        ui.duration,
                        onSeek = { controller?.seekTo(it); ui.position = it },
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    Text(
                        "-" + formatTime((ui.duration - ui.position).coerceAtLeast(0)),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.sp
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(40.dp))
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { controller?.seekToPrevious() }) {
                            Icon(Icons.Filled.FastRewind, "Anterior", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        IconButton(onClick = { controller?.togglePlay() }, modifier = Modifier.size(56.dp)) {
                            Icon(
                                if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (ui.isPlaying) "Pausa" else "Reproducir",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        IconButton(onClick = { controller?.seekToNext() }) {
                            Icon(Icons.Filled.FastForward, "Siguiente", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(30.dp))
                        }
                    }
                    IconButton(onClick = { song?.let { Store.toggleFavorite(it) } }, enabled = song != null, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "Favorito",
                            tint = Color.White.copy(alpha = if (fav) 1f else 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Text("Desliza hacia arriba para desbloquear", color = Color.White.copy(alpha = 0.4f), fontSize = 12.sp)
        }
    }
}
