package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class ProgressTest {

    @Test
    fun statusFromPosition() {
        assertEquals(CompletionStatus.NotPlayed, PlaybackProgress(500, 60_000).status)
        assertEquals(CompletionStatus.PartiallyPlayed, PlaybackProgress(30_000, 60_000).status)
        assertEquals(CompletionStatus.FullyPlayed, PlaybackProgress(57_000, 60_000).status)
        assertEquals(CompletionStatus.FullyPlayed, PlaybackProgress(18_000, 20_000).status)
        assertEquals(CompletionStatus.PartiallyPlayed, PlaybackProgress(5_000, 0).status)
    }

    @Test
    fun fractionAndResumePosition() {
        assertEquals(0.25, PlaybackProgress(15_000, 60_000).fraction)
        assertEquals(0.0, PlaybackProgress(15_000, 0).fraction)
        assertEquals(15_000L, PlaybackProgress(15_000, 60_000).resumePositionMs)
        assertEquals(0L, PlaybackProgress(59_000, 60_000).resumePositionMs)
        assertEquals(CompletionStatus.FullyPlayed, PlaybackProgress.finished(42_000).status)
    }

    @Test
    fun treeTakesProgressByContentKey() {
        val tree = TestTrees.podcastApp().withProgress(mapOf("ep-3" to PlaybackProgress(20_000, 50_000)))
        val episode = tree.node("ep-3")!!
        assertEquals(CompletionStatus.PartiallyPlayed, episode.completion)
        assertEquals(0.4, episode.progress)
        // The shortcut in Home shares the content key.
        assertEquals(0.4, tree.node("home/ep-3")!!.progress)
    }

    @Test
    fun finishedItemsLoseTheirProgress() {
        val tree = TestTrees.podcastApp().withProgress(mapOf("ep-2" to PlaybackProgress.finished(30_000)))
        assertEquals(CompletionStatus.FullyPlayed, tree.node("ep-2")!!.completion)
        assertNull(tree.node("ep-2")!!.progress)
    }

    @Test
    fun noProgressKeepsTheTree() {
        val tree = TestTrees.podcastApp()
        assertSame(tree, tree.withProgress(emptyMap()))
    }

    @Test
    fun inMemoryStoreFindsTheLastPlayedItem() {
        val store = InMemoryProgressStore(mapOf("a" to PlaybackProgress(1_000, 10_000, updatedAtMs = 5)))
        store["b"] = PlaybackProgress(2_000, 10_000, updatedAtMs = 9)
        assertEquals("b", store.lastPlayed())
        store.remove("b")
        assertEquals("a", store.lastPlayed())
        assertEquals(setOf("a"), store.all().keys)
        assertNull(InMemoryProgressStore().lastPlayed())
    }
}
