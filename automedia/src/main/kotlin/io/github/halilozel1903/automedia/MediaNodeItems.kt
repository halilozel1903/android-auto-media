package io.github.halilozel1903.automedia

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaLibraryService.LibraryParams
import io.github.halilozel1903.automedia.core.AutoExtras
import io.github.halilozel1903.automedia.core.MediaKind
import io.github.halilozel1903.automedia.core.MediaNode
import io.github.halilozel1903.automedia.core.RootHints

/**
 * Turns [MediaNode]s into Media3 [MediaItem]s with the extras Android Auto reads: content style hints, group titles,
 * completion status and progress, and the explicit and downloaded badges.
 */
public object MediaNodeItems {

    /**
     * [node] as a [MediaItem].
     *
     * @param artworkUri maps the node's artwork string to a [Uri]; parses it by default.
     * @param withPlayback adds the node's media uri and MIME type, for the player. Browse results are sent without
     * them.
     */
    public fun toMediaItem(
        node: MediaNode,
        artworkUri: (String) -> Uri? = { Uri.parse(it) },
        withPlayback: Boolean = false,
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(node.title)
            .setDisplayTitle(node.title)
            .setSubtitle(node.subtitle)
            .setDescription(node.description)
            .setArtist(node.artist)
            .setAlbumTitle(node.albumTitle)
            .setArtworkUri(node.artworkUri?.let(artworkUri))
            .setIsBrowsable(node.isBrowsable)
            .setIsPlayable(node.isPlayable)
            .setMediaType(mediaType(node.kind))
            .setDurationMs(node.durationMs)
            .setExtras(bundleOf(AutoExtras.of(node)))
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(node.id)
            .setMediaMetadata(metadata)
        if (withPlayback && node.mediaUri != null) {
            builder.setUri(node.mediaUri).setMimeType(node.mimeType)
        }
        return builder.build()
    }

    /** A [Bundle] with [extras]: `String`, `Int`, `Long`, `Double`, `Float` and `Boolean` values; others are skipped. */
    public fun bundleOf(extras: Map<String, Any>): Bundle = Bundle().apply {
        for ((key, value) in extras) {
            when (value) {
                is String -> putString(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Double -> putDouble(key, value)
                is Float -> putFloat(key, value)
                is Boolean -> putBoolean(key, value)
            }
        }
    }

    /** The library root's [LibraryParams]: search support and the tree's default content styles. */
    public fun rootParams(extras: Map<String, Any>): LibraryParams =
        LibraryParams.Builder().setExtras(bundleOf(extras)).build()

    /** The root hints a browser sent with its [params] (Android Auto sends the tab limit). */
    public fun rootHints(params: LibraryParams?): RootHints {
        val extras = params?.extras ?: return RootHints.None
        return RootHints.fromExtras { key -> if (extras.containsKey(key)) extras.getInt(key) else null }
    }

    /** The Media3 media type of [kind]. */
    public fun mediaType(kind: MediaKind): Int = when (kind) {
        MediaKind.Folder -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
        MediaKind.Music -> MediaMetadata.MEDIA_TYPE_MUSIC
        MediaKind.Album -> MediaMetadata.MEDIA_TYPE_ALBUM
        MediaKind.Artist -> MediaMetadata.MEDIA_TYPE_ARTIST
        MediaKind.Playlist -> MediaMetadata.MEDIA_TYPE_PLAYLIST
        MediaKind.Genre -> MediaMetadata.MEDIA_TYPE_GENRE
        MediaKind.Podcast -> MediaMetadata.MEDIA_TYPE_PODCAST
        MediaKind.PodcastEpisode -> MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
        MediaKind.AudioBook -> MediaMetadata.MEDIA_TYPE_AUDIO_BOOK
        MediaKind.AudioBookChapter -> MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER
        MediaKind.RadioStation -> MediaMetadata.MEDIA_TYPE_RADIO_STATION
    }
}

/** This node as a Media3 [MediaItem]; see [MediaNodeItems.toMediaItem]. */
public fun MediaNode.toMediaItem(
    artworkUri: (String) -> Uri? = { Uri.parse(it) },
    withPlayback: Boolean = false,
): MediaItem = MediaNodeItems.toMediaItem(this, artworkUri, withPlayback)
