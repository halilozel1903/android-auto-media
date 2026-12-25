package io.github.halilozel1903.automedia.sample

import android.content.Context
import android.graphics.Bitmap
import io.github.halilozel1903.automedia.ArtworkProvider

/**
 * The sample's artwork: [DemoArt] draws a cover or category icon for each art key, and [ArtworkProvider] serves it
 * as a `content://` uri, which is what Android Auto loads. The phone screen loads the same uris.
 */
class ArtProvider : ArtworkProvider() {

    override fun render(key: String, sizePx: Int): Bitmap? = DemoCatalog.artSpec(key)?.let { DemoArt.draw(it, sizePx) }

    companion object {
        fun authority(context: Context): String = "${context.packageName}.artwork"

        fun uri(context: Context, key: String): String = ArtworkProvider.uri(authority(context), key).toString()
    }
}
