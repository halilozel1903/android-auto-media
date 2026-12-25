package io.github.halilozel1903.automedia.sample

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads artwork the way Android Auto does: through the `content://` uri the service put in the media item, served by
 * [ArtProvider].
 */
object Artwork {
    private val cache = LruCache<String, ImageBitmap>(96)

    fun cached(uri: String?): ImageBitmap? = uri?.let { cache.get(it) }

    /** The image at [uri], or `null` when it can't be read. */
    suspend fun load(context: Context, uri: String): ImageBitmap? {
        cache.get(uri)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            }.getOrNull()
        }?.also { cache.put(uri, it) }
    }

    /** Loads every uri; `false` when one of them could not be read. */
    suspend fun preload(context: Context, uris: Collection<String>): Boolean = uris.map { load(context, it) != null }.all { it }
}
