package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaTreeServerTest {

    private fun server(store: ProgressStore? = null, policy: QueuePolicy = QueuePolicy.Siblings) =
        MediaTreeServer(TestTrees.podcastApp(), store, policy)

    private fun ids(result: ChildrenResult): List<String> = assertIs<ChildrenResult.Found>(result).page.items.map { it.id }

    @Test
    fun rootChildrenFollowTheBrowsersLimit() {
        val server = server()
        assertEquals(listOf("home", "podcasts", "music", "downloads"), ids(server.children("root", 0, 100)))
        assertEquals(listOf("home", "podcasts"), ids(server.children("root", 0, 100, RootHints(childrenLimit = 2))))
    }

    @Test
    fun rootHintsAreReadFromExtras() {
        val hints = RootHints.fromExtras(
            mapOf(AutoExtras.ROOT_CHILDREN_LIMIT to 4, AutoExtras.ROOT_CHILDREN_SUPPORTED_FLAGS to AutoExtras.FLAG_BROWSABLE)::get,
        )
        assertEquals(RootHints(childrenLimit = 4, browsableOnly = true), hints)
        val both = RootHints.fromExtras(mapOf(AutoExtras.ROOT_CHILDREN_SUPPORTED_FLAGS to 3)::get)
        assertEquals(RootHints(), both)
        assertEquals(RootHints.None, RootHints.fromExtras { null })
    }

    @Test
    fun childrenArePaged() {
        val server = server()
        val page = assertIs<ChildrenResult.Found>(server.children("show/harbor", page = 1, pageSize = 2)).page
        assertEquals(listOf("ep-3"), page.items.map { it.id })
        assertEquals(3, page.total)
    }

    @Test
    fun unknownAndPlayableParents() {
        val server = server()
        assertEquals(ChildrenResult.NotFound, server.children("nope", 0, 10))
        assertEquals(ChildrenResult.NotBrowsable, server.children("ep-1", 0, 10))
        assertNull(server.item("nope"))
    }

    @Test
    fun playingAnEpisodeQueuesItsSiblings() {
        val queue = server().playbackQueue(listOf("ep-2"), 0, 0L)
        assertEquals(listOf("ep-1", "ep-2", "ep-3"), queue.items.map { it.id })
        assertEquals(1, queue.startIndex)
        assertEquals(0L, queue.startPositionMs)
    }

    @Test
    fun singlePolicyPlaysOnlyTheItem() {
        val queue = server(policy = QueuePolicy.Single).playbackQueue(listOf("ep-2"))
        assertEquals(listOf("ep-2"), queue.items.map { it.id })
    }

    @Test
    fun playingAnAlbumQueuesItsTracks() {
        val queue = server().playbackQueue(listOf("album/blue"))
        assertEquals(listOf("track/1", "track/2"), queue.items.map { it.id })
        assertEquals(0, queue.startIndex)
    }

    @Test
    fun severalItemsKeepTheirOrderAndStart() {
        val queue = server().playbackQueue(listOf("ep-1", "missing", "album/blue", "ep-3"), startIndex = 3)
        assertEquals(listOf("ep-1", "track/1", "track/2", "ep-3"), queue.items.map { it.id })
        assertEquals(3, queue.startIndex)
    }

    @Test
    fun unknownIdsGiveAnEmptyQueue() {
        assertEquals(PlaybackQueue.Empty, server().playbackQueue(listOf("missing")))
    }

    @Test
    fun resumesWherePlaybackStopped() {
        val store = InMemoryProgressStore(mapOf("ep-2" to PlaybackProgress(12_000, 30_000)))
        val server = server(store)
        assertEquals(12_000L, server.playbackQueue(listOf("home/ep-2")).startPositionMs)
        // An explicit position wins; zero means "from the start" as Media3 sends it for a fresh item.
        assertEquals(5_000L, server.playbackQueue(listOf("ep-2"), startPositionMs = 5_000L).startPositionMs)
        assertEquals(0L, server.playbackQueue(listOf("ep-2"), startPositionMs = 0L).startPositionMs)
    }

    @Test
    fun withoutStoredProgressTheTreesProgressIsUsed() {
        // ep-2 is half played in the tree (30 s long) and nothing is stored.
        assertEquals(15_000L, server(InMemoryProgressStore()).playbackQueue(listOf("ep-2")).startPositionMs)
        assertEquals(0L, server().playbackQueue(listOf("ep-3")).startPositionMs)
    }

    @Test
    fun resumptionQueueUsesTheLastPlayedItem() {
        val store = InMemoryProgressStore()
        val server = server(store)
        assertNull(server.resumptionQueue())
        store["ep-3"] = PlaybackProgress(10_000, 50_000, updatedAtMs = 2)
        store["ep-1"] = PlaybackProgress(5_000, 40_000, updatedAtMs = 1)
        val queue = server.resumptionQueue()!!
        assertEquals("ep-3", queue.items[queue.startIndex].contentKey)
        assertEquals(10_000L, queue.startPositionMs)
    }

    @Test
    fun refreshServesNewProgressAndNamesTheChangedParents() {
        val store = InMemoryProgressStore()
        val server = server(store)
        server.saveProgress("ep-3", PlaybackProgress(25_000, 50_000))
        assertEquals(setOf("home", "show/harbor"), server.refresh())
        assertEquals(0.5, server.item("ep-3")!!.progress)
        assertEquals(0.5, server.item("home/ep-3")!!.progress)
        assertTrue(server.refresh().isEmpty())
        assertNull(server.baseTree.node("ep-3")!!.progress)
    }

    @Test
    fun newContentNamesAddedAndRemovedParents() {
        val server = server()
        val newer = mediaTree {
            tab("home", "Home") { playable("x", "X") }
            tab("radio", "Radio") { playable("r", "R", MediaKind.RadioStation) }
        }
        val changed = server.setBaseTree(newer)
        assertTrue("root" in changed)
        assertTrue("home" in changed)
        assertTrue("radio" in changed)
        assertTrue("show/harbor" in changed)
        assertEquals(listOf("home", "radio"), ids(server.children("root", 0, 10)))
    }

    @Test
    fun searchResultsAreCachedAndPaged() {
        val server = server()
        assertEquals(2, server.search("harbor"))
        assertEquals(listOf("track/2"), server.searchResults("harbor", page = 1, pageSize = 1).items.map { it.id })
        // Without a prior search the query runs on demand.
        assertEquals(listOf("ep-3"), server.searchResults("fog", 0, 10).items.map { it.id })
    }

    @Test
    fun rootExtrasComeFromTheServedTree() {
        assertEquals(true, server().rootExtras()[AutoExtras.SEARCH_SUPPORTED])
        assertEquals("root", server().root().id)
    }
}
