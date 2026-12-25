package io.github.halilozel1903.automedia

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

/**
 * Serves artwork to Android Auto, which only loads images from `content://` (and `android.resource://`) uris.
 *
 * Subclass it, draw or load the image for a key in [render], and declare it exported in the manifest:
 *
 * ```xml
 * <provider
 *     android:name=".ArtProvider"
 *     android:authorities="${applicationId}.artwork"
 *     android:exported="true" />
 * ```
 *
 * Give nodes `ArtworkProvider.uri(authority, key).toString()` as artwork. The first request for a key renders it
 * into `cacheDir/automedia-artwork` as a PNG; later requests read the file. The provider is read-only and only
 * serves what [render] returns for a key, so exporting it exposes nothing else.
 */
public abstract class ArtworkProvider : ContentProvider() {

    /** The edge length, in pixels, images are rendered at. */
    protected open val sizePx: Int = 512

    /** The image for [key], or `null` when there is none. Called on a binder thread. */
    protected abstract fun render(key: String, sizePx: Int): Bitmap?

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Artwork is read-only")
        val context = context ?: throw FileNotFoundException("No context")
        val key = keyOf(uri) ?: throw FileNotFoundException("No artwork key in $uri")
        val dir = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
        val file = File(dir, "${sha256("$key@$sizePx")}.png")
        if (!file.isFile || file.length() == 0L) {
            val bitmap = render(key, sizePx) ?: throw FileNotFoundException("No artwork for $key")
            val temp = File.createTempFile("art", ".tmp", dir)
            try {
                temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!temp.renameTo(file) && !file.isFile) throw FileNotFoundException("Could not store artwork for $key")
            } finally {
                temp.delete()
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "image/png"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    public companion object {
        private const val PATH = "art"
        private const val CACHE_DIR = "automedia-artwork"

        /** The uri of the artwork for [key] served by the provider with [authority]. */
        public fun uri(authority: String, key: String): Uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT)
            .authority(authority)
            .appendPath(PATH)
            .appendPath(key)
            .build()

        /** The key of an artwork [uri] made by [uri], or `null`. */
        public fun keyOf(uri: Uri): String? {
            val segments = uri.pathSegments
            return if (segments.size == 2 && segments[0] == PATH && segments[1].isNotEmpty()) segments[1] else null
        }

        private fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
