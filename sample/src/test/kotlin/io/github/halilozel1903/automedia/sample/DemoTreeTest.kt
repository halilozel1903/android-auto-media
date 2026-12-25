package io.github.halilozel1903.automedia.sample

import io.github.halilozel1903.automedia.core.CompletionStatus
import io.github.halilozel1903.automedia.core.ContentStyle
import io.github.halilozel1903.automedia.core.MediaTreeServer
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoTreeTest {

    private val tree = DemoTree.build(artUri = { "content://test.artwork/art/$it" }, audioUri = { "content://test.demoaudio/$it.wav" })

    @Test
    fun treeIsValidWithFourTabs() {
        assertEquals(emptyList(), tree.validate())
        assertEquals(listOf("Home", "Podcasts", "Music", "Downloads"), tree.tabs.map { it.title })
    }

    @Test
    fun homeGroupsAreShortcutsToTheirContent() {
        val home = tree.children(DemoTree.HOME)!!
        assertEquals(listOf("Continue listening", "New episodes", "Fresh albums"), home.mapNotNull { it.groupTitle }.distinct())
        val continuing = home.filter { it.groupTitle == "Continue listening" }
        assertEquals(listOf("ep-harbor-2", "ep-engines-1", "ep-kitchen-3"), continuing.map { it.contentKey })
        assertTrue(continuing.all { it.completion == CompletionStatus.PartiallyPlayed && it.progress != null })
    }

    @Test
    fun musicUsesCategoryGridThenGridThenList() {
        assertEquals(ContentStyle.CategoryGrid, tree.node(DemoTree.MUSIC)!!.browsableStyle)
        assertEquals(ContentStyle.Grid, tree.node("genre-lofi")!!.browsableStyle)
        assertEquals(ContentStyle.List, tree.node("album-lateshift")!!.playableStyle)
        assertEquals(2, tree.children("album-lateshift")!!.count { it.isExplicit })
    }

    @Test
    fun longShowIsSplitIntoPages() {
        val pages = tree.children("show-field")!!
        assertEquals(listOf("Episodes 1–10", "Episodes 11–20", "Episodes 21–30"), pages.map { it.title })
    }

    @Test
    fun everyPlayableItemHasAudioOfItsDuration() {
        val playable = tree.flatten().filter { it.isPlayable && !it.isBrowsable }
        assertTrue(playable.isNotEmpty())
        for (node in playable) {
            val seconds = DemoCatalog.clipSeconds.getValue(node.contentKey)
            assertEquals(seconds * 1_000L, node.durationMs, node.id)
            assertEquals("content://test.demoaudio/${node.contentKey}.wav", node.mediaUri)
        }
    }

    @Test
    fun downloadsCarryTheBadge() {
        val downloads = tree.children(DemoTree.DOWNLOADS)!!
        assertTrue(downloads.isNotEmpty())
        assertTrue(downloads.all { it.isDownloaded })
    }

    @Test
    fun searchForNightIsGroupedByTab() {
        val results = tree.search("night")
        assertEquals(listOf("Podcasts", "Music"), results.mapNotNull { it.groupTitle }.distinct())
        assertTrue(results.any { it.id == "show-kitchen" })
        assertTrue(results.any { it.id == "track-lateshift-2" })
    }

    @Test
    fun playingAnEpisodeQueuesTheShowAndResumes() {
        val queue = MediaTreeServer(tree).playbackQueue(listOf("ep-harbor-2"))
        assertEquals(5, queue.items.size)
        assertEquals(1, queue.startIndex)
        assertEquals((0.4 * 38_000).toLong(), queue.startPositionMs)
    }

    @Test
    fun everyArtKeyHasArt() {
        val keys = tree.flatten().mapNotNull { it.artworkUri?.removePrefix("content://test.artwork/art/") }.toSet()
        assertTrue(keys.all { DemoCatalog.artSpec(it) != null }, keys.filter { DemoCatalog.artSpec(it) == null }.toString())
    }
}
