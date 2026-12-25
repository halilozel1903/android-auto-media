package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AutoExtrasTest {

    private val tree = TestTrees.podcastApp()

    @Test
    fun rootSendsSearchSupportAndTheDefaultStyles() {
        val root = AutoExtras.root(tree)
        assertEquals(true, root[AutoExtras.SEARCH_SUPPORTED])
        assertEquals(2, root[AutoExtras.CONTENT_STYLE_BROWSABLE])
        assertEquals(1, root[AutoExtras.CONTENT_STYLE_PLAYABLE])
    }

    @Test
    fun rootWithoutSearchSaysSo() {
        val tree = mediaTree {
            searchable = false
            tab("a", "A") { playable("x", "X") }
        }
        assertEquals(false, AutoExtras.root(tree)[AutoExtras.SEARCH_SUPPORTED])
    }

    @Test
    fun folderStylesUseTheHintValues() {
        val music = AutoExtras.of(tree.node("music")!!)
        assertEquals(mapOf<String, Any>(AutoExtras.CONTENT_STYLE_BROWSABLE to 4), music)
        val show = AutoExtras.of(tree.node("show/harbor")!!)
        assertEquals(1, show[AutoExtras.CONTENT_STYLE_PLAYABLE])
        assertFalse(AutoExtras.CONTENT_STYLE_BROWSABLE in show)
    }

    @Test
    fun partiallyPlayedItemsSendStatusAndPercentage() {
        val extras = AutoExtras.of(tree.node("ep-2")!!)
        assertEquals(1, extras[AutoExtras.COMPLETION_STATUS])
        assertEquals(0.5, extras[AutoExtras.COMPLETION_PERCENTAGE])
    }

    @Test
    fun fullyPlayedAndNewItemsSendNoPercentage() {
        val played = AutoExtras.of(tree.node("ep-1")!!)
        assertEquals(2, played[AutoExtras.COMPLETION_STATUS])
        assertFalse(AutoExtras.COMPLETION_PERCENTAGE in played)
        assertEquals(0, AutoExtras.of(tree.node("ep-3")!!)[AutoExtras.COMPLETION_STATUS])
    }

    @Test
    fun groupTitleAndBadges() {
        assertEquals("Continue listening", AutoExtras.of(tree.node("home/ep-2")!!)[AutoExtras.CONTENT_STYLE_GROUP_TITLE])
        assertEquals(1L, AutoExtras.of(tree.node("track/2")!!)[AutoExtras.IS_EXPLICIT])
        assertFalse(AutoExtras.IS_EXPLICIT in AutoExtras.of(tree.node("track/1")!!))
        assertEquals(2L, AutoExtras.of(tree.node("dl/ep-1")!!)[AutoExtras.DOWNLOAD_STATUS])
    }

    @Test
    fun singleItemStyleAndCustomExtras() {
        val node = MediaNode(
            id = "x",
            title = "X",
            isPlayable = true,
            singleItemStyle = ContentStyle.Grid,
            extras = mapOf<String, Any>("app.rating" to 5, AutoExtras.IS_EXPLICIT to 0L),
            isExplicit = true,
        )
        val extras = AutoExtras.of(node)
        assertEquals(2, extras[AutoExtras.CONTENT_STYLE_SINGLE_ITEM])
        assertEquals(5, extras["app.rating"])
        // The node's own extras win.
        assertEquals(0L, extras[AutoExtras.IS_EXPLICIT])
    }

    @Test
    fun plainItemsHaveNoExtras() {
        assertTrue(AutoExtras.of(MediaNode("x", "X", isPlayable = true)).isEmpty())
    }

    @Test
    fun styleAndStatusRoundTrip() {
        ContentStyle.entries.forEach { assertEquals(it, ContentStyle.fromValue(it.value)) }
        CompletionStatus.entries.forEach { assertEquals(it, CompletionStatus.fromValue(it.value)) }
        assertEquals(null, ContentStyle.fromValue(9))
    }
}
