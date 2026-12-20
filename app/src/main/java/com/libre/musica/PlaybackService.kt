package com.libre.musica

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executors

/**
 * Reproduce en segundo plano con controles en la notificación, pantalla de bloqueo
 * y audífonos Bluetooth. También analiza los graves para que el fondo lata.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val io = Executors.newSingleThreadExecutor()
    private var errorsInRow = 0

    /** Al apagar la pantalla con música sonando, muestra nuestro reproductor de bloqueo. */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val p = PlayerHub.player ?: return
            if (!Prefs.lockPlayer || !p.isPlaying) return
            if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(context)) return
            try {
                startActivity(
                    Intent(context, LockActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)

        // Salida de audio con nuestro detector de ritmo en medio (no cambia el sonido)
        val sink = DefaultAudioSink.Builder(this)
            .setAudioProcessors(arrayOf<AudioProcessor>(BeatProcessor()))
            .build()
        val renderers = RenderersFactory { handler, _, audioListener, _, _ ->
            arrayOf<Renderer>(
                MediaCodecAudioRenderer(this, MediaCodecSelector.DEFAULT, handler, audioListener, sink)
            )
        }

        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(Prefs.noisy)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        PlayerHub.player = player
        AudioFx.attach(this, player.audioSessionId)

        if (Prefs.resume) {
            QueueStore.restore(this)?.let { saved ->
                player.setMediaItems(saved.items, saved.index, saved.position)
                player.prepare()
            }
        }

        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_IS_PLAYING_CHANGED
                    )
                ) saveQueue()
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && p.isPlaying) errorsInRow = 0
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioFx.attach(this@PlaybackService, audioSessionId)
            }

            // Si un archivo no se puede leer, pasa al siguiente
            override fun onPlayerError(error: PlaybackException) {
                errorsInRow++
                if (errorsInRow < 5 && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })

        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.map { item ->
                        if (item.localConfiguration != null) item
                        else item.buildUpon().setUri(item.requestMetadata.mediaUri).build()
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()

        try {
            ContextCompat.registerReceiver(
                this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
        }
    }

    private fun saveQueue() {
        val p = PlayerHub.player ?: return
        val items = (0 until p.mediaItemCount).map { p.getMediaItemAt(it) }
        val index = p.currentMediaItemIndex
        val pos = p.currentPosition
        val ctx = applicationContext
        io.execute { QueueStore.save(ctx, items, index, pos) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOff)
        } catch (_: Exception) {
        }
        saveQueue()
        SleepTimer.cancel()
        AudioFx.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        PlayerHub.player = null
        io.shutdown()
        super.onDestroy()
    }
}
