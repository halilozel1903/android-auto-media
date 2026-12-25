package io.github.halilozel1903.automedia.sample

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves the synthesized demo audio to the player as `content://<applicationId>.demoaudio/<id>.wav`. A clip is
 * generated into the cache on first use. Not exported: only the app's own player reads it.
 */
class DemoAudioProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException("No context")
        val id = uri.lastPathSegment?.removeSuffix(".wav") ?: throw FileNotFoundException("No id in $uri")
        val seconds = DemoCatalog.clipSeconds[id] ?: throw FileNotFoundException("No demo audio for $id")
        val dir = File(context.cacheDir, "demo-audio").apply { mkdirs() }
        val file = File(dir, "$id.wav")
        synchronized(lock) {
            if (!file.isFile || file.length() != DemoAudio.byteSize(seconds).toLong()) {
                val temp = File.createTempFile(id, ".tmp", dir)
                try {
                    temp.outputStream().buffered().use { DemoAudio.write(id, seconds, it) }
                    if (!temp.renameTo(file)) throw FileNotFoundException("Could not store $id")
                } finally {
                    temp.delete()
                }
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = DemoAudio.MIME_TYPE

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private val lock = Any()

        fun uri(context: Context, id: String): Uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT)
            .authority("${context.packageName}.demoaudio")
            .appendPath("$id.wav")
            .build()
    }
}
