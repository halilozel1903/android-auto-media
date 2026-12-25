package io.github.halilozel1903.automedia

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import io.github.halilozel1903.automedia.core.AutoExtras
import io.github.halilozel1903.automedia.core.ContentStyle
import io.github.halilozel1903.automedia.core.MediaKind
import io.github.halilozel1903.automedia.core.MediaTreeServer
import io.github.halilozel1903.automedia.core.RootHints
import io.github.halilozel1903.automedia.core.mediaTree
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class MediaNodeItemsTest {

    private val tree = mediaTree {
        style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
        tab("podcasts", "Podcasts") {
            browsable("show/harbor", "Harbor Hours", MediaKind.Podcast) {
                artworkUri = "content://test.art/art/show"
                style(playable = ContentStyle.List)
                group("Latest") {
                    playable("ep-1", "The Night Ferry", MediaKind.PodcastEpisode) {
                        subtitle = "Episode 1"
                        durationMs = 40_000
                        mediaUri = "content://test.audio/ep-1.wav"
                        mimeType = "audio/wav"
                        explicit = true
                        downloaded = true
                        progress(0.25)
                    }
                }
            }
        }
    }

    @Test
    fun theExtrasKeysAreMedia3s() {
        assertEquals(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, AutoExtras.CONTENT_STYLE_BROWSABLE)
        assertEquals(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, AutoExtras.CONTENT_STYLE_PLAYABLE)
        assertEquals(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, AutoExtras.CONTENT_STYLE_SINGLE_ITEM)
        assertEquals(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, AutoExtras.CONTENT_STYLE_GROUP_TITLE)
        assertEquals(MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM, ContentStyle.List.value)
        assertEquals(MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM, ContentStyle.Grid.value)
        assertEquals(MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM, ContentStyle.CategoryList.value)
        assertEquals(MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM, ContentStyle.CategoryGrid.value)
        assertEquals(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS, AutoExtras.COMPLETION_STATUS)
        assertEquals(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, AutoExtras.COMPLETION_PERCENTAGE)
        assertEquals(MediaConstants.EXTRAS_KEY_IS_EXPLICIT, AutoExtras.IS_EXPLICIT)
        assertEquals(MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT, AutoExtras.ATTRIBUTE_PRESENT)
        assertEquals(MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS, AutoExtras.DOWNLOAD_STATUS)
        assertEquals(MediaConstants.EXTRAS_VALUE_STATUS_DOWNLOADED, AutoExtras.DOWNLOAD_STATUS_DOWNLOADED)
        assertEquals(MediaConstants.EXTRAS_KEY_ROOT_CHILDREN_LIMIT, AutoExtras.ROOT_CHILDREN_LIMIT)
    }

    @Test
    fun playableItemCarriesMetadataAndExtras() {
        val item = tree.node("ep-1")!!.toMediaItem()
        assertEquals("ep-1", item.mediaId)
        val metadata = item.mediaMetadata
        assertEquals("The Night Ferry", metadata.title.toString())
        assertEquals("Episode 1", metadata.subtitle.toString())
        assertEquals(true, metadata.isPlayable)
        assertEquals(false, metadata.isBrowsable)
        assertEquals(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE, metadata.mediaType)
        assertEquals(40_000L, metadata.durationMs)
        val extras = metadata.extras!!
        assertEquals("Latest", extras.getString(AutoExtras.CONTENT_STYLE_GROUP_TITLE))
        assertEquals(1, extras.getInt(AutoExtras.COMPLETION_STATUS))
        assertEquals(0.25, extras.getDouble(AutoExtras.COMPLETION_PERCENTAGE))
        assertEquals(1L, extras.getLong(AutoExtras.IS_EXPLICIT))
        assertEquals(2L, extras.getLong(AutoExtras.DOWNLOAD_STATUS))
    }

    @Test
    fun browseItemsHaveNoUriButPlaybackItemsDo() {
        assertNull(tree.node("ep-1")!!.toMediaItem().localConfiguration)
        val playback = tree.node("ep-1")!!.toMediaItem(withPlayback = true)
        assertEquals(Uri.parse("content://test.audio/ep-1.wav"), playback.localConfiguration!!.uri)
        assertEquals("audio/wav", playback.localConfiguration!!.mimeType)
    }

    @Test
    fun foldersCarryStylesAndArtwork() {
        val item = tree.node("show/harbor")!!.toMediaItem()
        assertEquals(true, item.mediaMetadata.isBrowsable)
        assertEquals(MediaMetadata.MEDIA_TYPE_PODCAST, item.mediaMetadata.mediaType)
        assertEquals(Uri.parse("content://test.art/art/show"), item.mediaMetadata.artworkUri)
        assertEquals(ContentStyle.List.value, item.mediaMetadata.extras!!.getInt(AutoExtras.CONTENT_STYLE_PLAYABLE))
        assertFalse(item.mediaMetadata.extras!!.containsKey(AutoExtras.CONTENT_STYLE_BROWSABLE))
    }

    @Test
    fun artworkCanBeMapped() {
        val item = tree.node("show/harbor")!!.toMediaItem(artworkUri = { null })
        assertNull(item.mediaMetadata.artworkUri)
    }

    @Test
    fun rootParamsSaySearchIsSupported() {
        val params = MediaNodeItems.rootParams(MediaTreeServer(tree).rootExtras())
        assertTrue(params.extras.getBoolean(AutoExtras.SEARCH_SUPPORTED))
        assertEquals(ContentStyle.Grid.value, params.extras.getInt(AutoExtras.CONTENT_STYLE_BROWSABLE))
    }

    @Test
    fun rootHintsAreReadFromLibraryParams() {
        val extras = Bundle().apply {
            putInt(AutoExtras.ROOT_CHILDREN_LIMIT, 4)
            putInt(AutoExtras.ROOT_CHILDREN_SUPPORTED_FLAGS, AutoExtras.FLAG_BROWSABLE)
        }
        val hints = MediaNodeItems.rootHints(LibraryParams.Builder().setExtras(extras).build())
        assertEquals(RootHints(childrenLimit = 4, browsableOnly = true), hints)
        assertEquals(RootHints.None, MediaNodeItems.rootHints(null))
    }

    @Test
    fun bundleOfSkipsUnsupportedValues() {
        val bundle = MediaNodeItems.bundleOf(mapOf("a" to 1, "b" to 2L, "c" to 1.5, "d" to true, "e" to "x", "f" to 2.5f, "g" to listOf(1)))
        assertEquals(1, bundle.getInt("a"))
        assertEquals(2L, bundle.getLong("b"))
        assertEquals(1.5, bundle.getDouble("c"))
        assertTrue(bundle.getBoolean("d"))
        assertEquals("x", bundle.getString("e"))
        assertEquals(2.5f, bundle.getFloat("f"))
        assertFalse(bundle.containsKey("g"))
    }

    @Test
    fun mediaTypesForEveryKind() {
        assertEquals(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, MediaNodeItems.mediaType(MediaKind.Folder))
        assertEquals(MediaMetadata.MEDIA_TYPE_MUSIC, MediaNodeItems.mediaType(MediaKind.Music))
        assertEquals(MediaMetadata.MEDIA_TYPE_ALBUM, MediaNodeItems.mediaType(MediaKind.Album))
        assertEquals(MediaMetadata.MEDIA_TYPE_GENRE, MediaNodeItems.mediaType(MediaKind.Genre))
        assertEquals(MediaMetadata.MEDIA_TYPE_RADIO_STATION, MediaNodeItems.mediaType(MediaKind.RadioStation))
    }
}
