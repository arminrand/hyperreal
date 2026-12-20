package com.libre.musica

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val mime: String,
    val uri: Uri
)

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>
)

data class Artist(val name: String, val songs: List<Song>) {
    val albumCount: Int get() = songs.map { it.albumId }.distinct().size
}

class Library(val songs: List<Song>) {
    val byId: Map<Long, Song> = songs.associateBy { it.id }

    val albums: List<Album> = songs.groupBy { it.albumId }.map { (id, list) ->
        val sorted = list.sortedWith(compareBy<Song>({ it.track }, { it.title.lowercase() }))
        val artist = list.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: ""
        Album(
            id = id,
            title = list.first().album.ifBlank { "Álbum desconocido" },
            artist = artist,
            year = list.maxOf { it.year },
            songs = sorted
        )
    }.sortedBy { it.title.lowercase() }

    val artists: List<Artist> = songs.groupBy { it.artist }.map { (name, list) ->
        Artist(name, list.sortedWith(compareBy<Song>({ it.album.lowercase() }, { it.track })))
    }.sortedBy { it.name.lowercase() }

    fun album(id: Long): Album? = albums.firstOrNull { it.id == id }
    fun artist(name: String): Artist? = artists.firstOrNull { it.name == name }
    fun songsOf(ids: List<Long>): List<Song> = ids.mapNotNull { byId[it] }

    companion object {
        val Empty = Library(emptyList())
    }
}

object MediaScanner {
    /**
     * Lee el audio del teléfono: MP3, WAV, FLAC, OGG, OPUS, M4A/AAC, AMR y lo que el
     * sistema reconozca. Ignora tonos, alarmas y notificaciones.
     */
    fun load(context: Context): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE
        )
        val minDuration = if (Prefs.skipShort) 45000 else 0
        val selection = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR (" +
            "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.DURATION} >= $minDuration))"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val out = mutableListOf<Song>()
        try {
            context.contentResolver.query(collection, projection, selection, null, sort)?.use { c ->
                val idC = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val addedC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                while (c.moveToNext()) {
                    val id = c.getLong(idC)
                    val artist = c.getString(artistC)
                    out += Song(
                        id = id,
                        title = c.getString(titleC)?.takeIf { it.isNotBlank() } ?: "Sin título",
                        artist = if (artist.isNullOrBlank() || artist == "<unknown>") "Artista desconocido" else artist,
                        album = c.getString(albumC) ?: "",
                        albumId = c.getLong(albumIdC),
                        duration = c.getLong(durC),
                        track = c.getInt(trackC) % 1000,
                        year = c.getInt(yearC),
                        dateAdded = c.getLong(addedC),
                        mime = c.getString(mimeC) ?: "",
                        uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }
}

fun mediaItemOf(
    mediaId: String,
    uri: Uri,
    title: String?,
    artist: String?,
    album: String?,
    displayTitle: String? = null
): MediaItem =
    MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setDisplayTitle(displayTitle ?: title)
                .build()
        )
        .build()

fun Song.toMediaItem(): MediaItem = mediaItemOf(id.toString(), uri, title, artist, album)

/** Archivo abierto desde otra app o desde el selector de archivos. */
fun externalMediaItem(context: Context, uri: Uri): MediaItem {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.let { n -> name = n }
        }
    } catch (_: Exception) {
    }
    // Sin título fijo: así el reproductor usa las etiquetas del archivo si las tiene
    return mediaItemOf(uri.toString(), uri, null, null, null, displayTitle = name.substringBeforeLast('.'))
}

fun MediaItem.songUri(): Uri? = localConfiguration?.uri ?: requestMetadata.mediaUri
fun MediaItem.songId(): Long? = mediaId.toLongOrNull()
fun MediaMetadata.titleText(): String = (title ?: displayTitle)?.toString() ?: ""
fun MediaMetadata.artistText(): String = artist?.toString() ?: ""

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun songsLabel(n: Int) = if (n == 1) "1 canción" else "$n canciones"
