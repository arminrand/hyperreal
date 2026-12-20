package com.libre.musica

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(val id: Long, val name: String, val songIds: List<Long>)

/** Playlists, favoritos y preferencias. Se guardan en un archivo dentro de la app. */
object Store {
    private var file: File? = null

    var playlists by mutableStateOf<List<Playlist>>(emptyList())
        private set
    var favorites by mutableStateOf<List<Long>>(emptyList())
        private set
    var sort by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "biblioteca.json")
        file = f
        try {
            if (f.exists()) {
                val o = JSONObject(f.readText())
                val pls = o.optJSONArray("playlists") ?: JSONArray()
                playlists = (0 until pls.length()).map { i ->
                    val p = pls.getJSONObject(i)
                    val ids = p.getJSONArray("songs")
                    Playlist(
                        p.getLong("id"),
                        p.getString("name"),
                        (0 until ids.length()).map { ids.getLong(it) }
                    )
                }
                val fav = o.optJSONArray("favorites") ?: JSONArray()
                favorites = (0 until fav.length()).map { fav.getLong(it) }
                sort = o.optInt("sort", 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val f = file ?: return
        val o = JSONObject()
        o.put("playlists", JSONArray().apply {
            playlists.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("songs", JSONArray().apply { p.songIds.forEach { put(it) } })
                })
            }
        })
        o.put("favorites", JSONArray().apply { favorites.forEach { put(it) } })
        o.put("sort", sort)
        try {
            f.writeText(o.toString())
        } catch (_: Exception) {
        }
    }

    fun playlist(id: Long): Playlist? = playlists.firstOrNull { it.id == id }

    fun createPlaylist(name: String, songIds: List<Long> = emptyList()): Playlist {
        val p = Playlist(System.currentTimeMillis(), name.trim().ifBlank { "Mi playlist" }, songIds.distinct())
        playlists = playlists + p
        save()
        return p
    }

    fun rename(id: Long, name: String) {
        playlists = playlists.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it }
        save()
    }

    fun deletePlaylist(id: Long) {
        playlists = playlists.filterNot { it.id == id }
        save()
    }

    /** Agrega canciones sin repetir. Regresa cuántas eran nuevas. */
    fun addToPlaylist(id: Long, songIds: List<Long>): Int {
        var added = 0
        playlists = playlists.map { p ->
            if (p.id != id) p else {
                val fresh = songIds.distinct().filter { it !in p.songIds }
                added = fresh.size
                p.copy(songIds = p.songIds + fresh)
            }
        }
        save()
        return added
    }

    fun removeFromPlaylist(id: Long, index: Int) {
        playlists = playlists.map { p ->
            if (p.id != id || index !in p.songIds.indices) p
            else p.copy(songIds = p.songIds.toMutableList().also { it.removeAt(index) })
        }
        save()
    }

    fun moveInPlaylist(id: Long, from: Int, to: Int) {
        playlists = playlists.map { p ->
            if (p.id != id || from !in p.songIds.indices || to !in p.songIds.indices) p
            else p.copy(songIds = p.songIds.toMutableList().also { it.add(to, it.removeAt(from)) })
        }
        save()
    }

    fun isFavorite(songId: Long?) = songId != null && songId in favorites

    fun toggleFavorite(songId: Long) {
        favorites = if (songId in favorites) favorites - songId else favorites + songId
        save()
    }

    fun changeSort(value: Int) {
        sort = value
        save()
    }
}

/** Guarda la cola para continuar donde te quedaste al abrir la app otra vez. */
object QueueStore {
    class Saved(val items: List<MediaItem>, val index: Int, val position: Long)

    private fun file(context: Context) = File(context.filesDir, "cola.json")

    fun save(context: Context, items: List<MediaItem>, index: Int, position: Long) {
        // Solo canciones de la biblioteca; los archivos sueltos pierden el permiso al reiniciar
        var newIndex = 0
        val arr = JSONArray()
        items.forEachIndexed { i, item ->
            if (item.songId() != null) {
                if (i == index) newIndex = arr.length()
                val m = item.mediaMetadata
                arr.put(JSONObject().apply {
                    put("id", item.mediaId)
                    put("uri", item.songUri()?.toString() ?: "")
                    put("t", m.title?.toString() ?: "")
                    put("a", m.artist?.toString() ?: "")
                    put("al", m.albumTitle?.toString() ?: "")
                })
            }
        }
        val o = JSONObject().apply {
            put("items", arr)
            put("index", newIndex)
            put("pos", position)
        }
        try {
            file(context).writeText(o.toString())
        } catch (_: Exception) {
        }
    }

    fun restore(context: Context): Saved? = try {
        val f = file(context)
        if (!f.exists()) null else {
            val o = JSONObject(f.readText())
            val arr = o.getJSONArray("items")
            val items = (0 until arr.length()).mapNotNull { i ->
                val j = arr.getJSONObject(i)
                val uri = j.optString("uri")
                if (uri.isBlank()) null
                else mediaItemOf(j.getString("id"), Uri.parse(uri), j.optString("t"), j.optString("a"), j.optString("al"))
            }
            if (items.isEmpty()) null
            else Saved(items, o.optInt("index", 0).coerceIn(0, items.lastIndex), o.optLong("pos", 0L))
        }
    } catch (_: Exception) {
        null
    }
}
