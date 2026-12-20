package com.libre.musica

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections

/** Carga y guarda en memoria las portadas (las incrustadas en el archivo o las del sistema). */
object ArtCache {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val missing: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val permits = Semaphore(3)

    private fun key(uri: Uri, px: Int) = "$px|$uri"

    fun peek(uri: Uri, px: Int): Bitmap? = cache.get(key(uri, px))

    suspend fun load(context: Context, uri: Uri, px: Int): Bitmap? {
        val k = key(uri, px)
        cache.get(k)?.let { return it }
        if (missing.contains(k)) return null
        return permits.withPermit {
            withContext(Dispatchers.IO) {
                cache.get(k) ?: run {
                    val bmp = try {
                        decode(context, uri, px)
                    } catch (_: Throwable) {
                        null
                    }
                    if (bmp != null) cache.put(k, bmp) else missing.add(k)
                    bmp
                }
            }
        }
    }

    private fun decode(context: Context, uri: Uri, px: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return context.contentResolver.loadThumbnail(uri, Size(px, px), null)
            } catch (_: Exception) {
            }
        }
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val data = mmr.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        } finally {
            try {
                mmr.release()
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
fun AlbumArt(
    uri: Uri?,
    modifier: Modifier = Modifier,
    radius: Dp = 12.dp,
    px: Int = 160
) {
    val context = LocalContext.current
    var bmp by remember(uri, px) { mutableStateOf(uri?.let { ArtCache.peek(it, px) }) }
    LaunchedEffect(uri, px) {
        if (uri != null && bmp == null) bmp = ArtCache.load(context, uri, px)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF3A3835), Color(0xFF1E1D1C)))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            val img = remember(b) { b.asImageBitmap() }
            Image(
                img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = Neu.TextFaint,
                modifier = Modifier.fillMaxSize(0.4f)
            )
        }
    }
}
