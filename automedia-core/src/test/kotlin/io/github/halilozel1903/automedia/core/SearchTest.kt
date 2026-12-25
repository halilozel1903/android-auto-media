package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchTest {

    private val tree = TestTrees.podcastApp()

    @Test
    fun findsPlayableItemsByTitleIgnoringCase() {
        assertEquals(listOf("ep-3"), tree.search("FOG").map { it.id })
    }

    @Test
    fun sameContentIsListedOnce() {
        // "Low Tide" is in Home (as home/ep-2) and under its show (ep-2).
        val results = tree.search("low tide")
        assertEquals(1, results.size)
        // The node under the show (whose id is the content id) wins over the shortcut in Home.
        assertEquals("ep-2", results.single().id)
        assertEquals("Podcasts", results.single().groupTitle)
    }

    @Test
    fun resultsAreGroupedByTabInTabOrder() {
        val results = tree.search("harbor")
        assertEquals(listOf("show/harbor", "track/2"), results.map { it.id })
        assertEquals(listOf("Podcasts", "Music"), results.map { it.groupTitle })
    }

    @Test
    fun everyWordMustMatchSomewhere() {
        assertEquals(listOf("track/1"), tree.search("quiet slow").map { it.id })
        assertTrue(tree.search("quiet ferry").isEmpty())
    }

    @Test
    fun matchesArtistsAndAlbumsOfPlayableItems() {
        // The album is playable too, so its artist counts.
        val results = tree.search("quiet coast")
        assertEquals(listOf("album/blue", "track/1", "track/2"), results.map { it.id })
    }

    @Test
    fun accentsAndPunctuationAreIgnored() {
        val tree = mediaTree { tab("a", "A") { playable("cafe", "Café Noir!") } }
        assertEquals(listOf("cafe"), tree.search("cafe noir").map { it.id })
    }

    @Test
    fun titlePrefixRanksFirst() {
        val tree = mediaTree {
            tab("a", "A") {
                playable("1", "Night Ferry Tales")
                playable("2", "Ferry")
                playable("3", "Old ferry songs")
            }
        }
        assertEquals(listOf("2", "1", "3"), tree.search("ferry").map { it.id })
    }

    @Test
    fun blankQueriesAndTabsGiveNothing() {
        assertTrue(tree.search("  ").isEmpty())
        assertTrue(tree.search("podcasts").isEmpty())
    }

    @Test
    fun resultsCarryNoChildren() {
        assertTrue(tree.search("blue hour").all { it.children.isEmpty() })
        assertEquals("album/blue", tree.search("blue hour").first().id)
    }
}
