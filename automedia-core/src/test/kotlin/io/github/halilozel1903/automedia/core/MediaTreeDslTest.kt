package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaTreeDslTest {

    private val tree = TestTrees.podcastApp()

    @Test
    fun rootChildrenAreTheTabsInOrder() {
        assertEquals(listOf("home", "podcasts", "music", "downloads"), tree.tabs.map { it.id })
        assertTrue(tree.tabs.all { it.isBrowsable && !it.isPlayable })
        assertEquals(ContentStyle.Grid, tree.root.browsableStyle)
        assertEquals(ContentStyle.List, tree.root.playableStyle)
    }

    @Test
    fun playableNodesCarryTheirPlaybackFields() {
        val episode = tree.node("ep-1")!!
        assertTrue(episode.isPlayable)
        assertFalse(episode.isBrowsable)
        assertEquals(MediaKind.PodcastEpisode, episode.kind)
        assertEquals(40_000L, episode.durationMs)
        assertEquals("content://test.audio/ep-1", episode.mediaUri)
        assertEquals(CompletionStatus.FullyPlayed, episode.completion)
        assertNull(episode.progress)
    }

    @Test
    fun progressMarksThePartiallyPlayedStatus() {
        val episode = tree.node("ep-2")!!
        assertEquals(CompletionStatus.PartiallyPlayed, episode.completion)
        assertEquals(0.5, episode.progress)
        assertEquals(CompletionStatus.NotPlayed, tree.node("ep-3")!!.completion)
    }

    @Test
    fun groupsSetTheGroupTitleOfTheirChildrenOnly() {
        val home = tree.children("home")!!
        assertEquals(listOf("Continue listening", "New episodes"), home.map { it.groupTitle })
        assertNull(tree.node("show/harbor")!!.groupTitle)
    }

    @Test
    fun foldersCanBePlayableToo() {
        val album = tree.node("album/blue")!!
        assertTrue(album.isBrowsable)
        assertTrue(album.isPlayable)
        assertEquals(MediaKind.Album, album.kind)
        assertEquals(ContentStyle.CategoryGrid, tree.node("music")!!.browsableStyle)
    }

    @Test
    fun badgesAndContentIds() {
        assertTrue(tree.node("track/2")!!.isExplicit)
        val download = tree.node("dl/ep-1")!!
        assertTrue(download.isDownloaded)
        assertEquals("ep-1", download.contentKey)
        assertEquals("ep-1", tree.node("ep-1")!!.contentKey)
    }

    @Test
    fun lookupsByIdParentAndPath() {
        assertEquals("show/harbor", tree.parentOf("ep-2")!!.id)
        assertEquals(listOf("root", "podcasts", "show/harbor", "ep-2"), tree.path("ep-2").map { it.id })
        assertEquals("podcasts", tree.tabOf("ep-2")!!.id)
        assertNull(tree.parentOf("root"))
        assertNull(tree.children("ep-1"))
        assertNull(tree.node("missing"))
        assertTrue("track/1" in tree)
    }

    @Test
    fun moreThanFourTabsThrows() {
        val error = assertFailsWith<MediaTreeException> {
            mediaTree {
                (1..5).forEach { index -> tab("tab-$index", "Tab $index") { playable("item-$index", "Item $index") } }
            }
        }
        assertEquals(listOf(TreeIssue.TooManyTabs(5, 4)), error.issues)
    }

    @Test
    fun duplicateIdsThrow() {
        val error = assertFailsWith<MediaTreeException> {
            mediaTree {
                tab("a", "A") { playable("same", "One") }
                tab("b", "B") { playable("same", "Two") }
            }
        }
        assertTrue(error.issues.single() is TreeIssue.DuplicateIds)
        assertTrue("same" in error.message!!)
    }

    @Test
    fun progressOutsideZeroToOneIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            mediaTree { tab("a", "A") { playable("x", "X") { progress(1.5) } } }
        }
    }

    @Test
    fun extrasOnlyAcceptBundleTypes() {
        assertFailsWith<IllegalArgumentException> {
            mediaTree { tab("a", "A") { playable("x", "X") { extra("list", listOf(1)) } } }
        }
        val tree = mediaTree { tab("a", "A") { playable("x", "X") { extra("rating", 4.5) } } }
        assertEquals(mapOf<String, Any>("rating" to 4.5), tree.node("x")!!.extras)
    }

    @Test
    fun shortcutSharesTheContentKeyOfItsTarget() {
        val episode = MediaNode("ep-9", "Echoes", isPlayable = true, kind = MediaKind.PodcastEpisode)
        val tree = mediaTree {
            tab("home", "Home") { group("Up next") { shortcut("home/ep-9", episode) } }
            tab("all", "All") { add(episode) }
        }
        val shortcut = tree.node("home/ep-9")!!
        assertEquals("ep-9", shortcut.contentKey)
        assertEquals("Up next", shortcut.groupTitle)
        assertEquals(listOf("home/ep-9", "ep-9"), tree.nodesWithContent("ep-9").map { it.id })
    }

    @Test
    fun paginateSplitsLongFoldersIntoSubFolders() {
        val tree = mediaTree {
            tab("shows", "Shows") {
                browsable("show/long", "Long Show", MediaKind.Podcast) {
                    paginate(10) { first, last -> "Episodes $first–$last" }
                    (1..25).forEach { playable("long-$it", "Episode $it", MediaKind.PodcastEpisode) }
                }
            }
        }
        val pages = tree.children("show/long")!!
        assertEquals(listOf("Episodes 1–10", "Episodes 11–20", "Episodes 21–25"), pages.map { it.title })
        assertEquals(listOf("show/long/page-1", "show/long/page-2", "show/long/page-3"), pages.map { it.id })
        assertEquals(5, tree.children("show/long/page-3")!!.size)
        assertEquals("show/long/page-2", tree.parentOf("long-11")!!.id)
    }

    @Test
    fun searchCanBeReplacedOrTurnedOff() {
        val custom = mediaTree {
            tab("a", "A") { playable("x", "X") }
            search { _, tree -> listOfNotNull(tree.node("x")) }
        }
        assertEquals(listOf("x"), custom.search("anything").map { it.id })
        assertTrue(custom.isSearchable)

        val off = mediaTree {
            searchable = false
            tab("a", "A") { playable("x", "X") }
        }
        assertFalse(off.isSearchable)
    }
}
