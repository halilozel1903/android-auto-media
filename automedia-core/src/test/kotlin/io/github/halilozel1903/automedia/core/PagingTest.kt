package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PagingTest {

    private val items = (1..23).toList()

    @Test
    fun slicesPages() {
        val first = MediaPaging.slice(items, page = 0, pageSize = 10)
        assertEquals((1..10).toList(), first.items)
        assertEquals(3, first.pageCount)
        assertTrue(first.hasMore)
        val last = MediaPaging.slice(items, page = 2, pageSize = 10)
        assertEquals(listOf(21, 22, 23), last.items)
        assertFalse(last.hasMore)
        assertEquals(23, last.total)
    }

    @Test
    fun pagePastTheEndIsEmpty() {
        val page = MediaPaging.slice(items, page = 7, pageSize = 10)
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
    }

    @Test
    fun oddRequestsAreClamped() {
        assertEquals(listOf(1), MediaPaging.slice(items, page = -3, pageSize = 0).items)
        val everything = MediaPaging.slice(items, page = 0, pageSize = Int.MAX_VALUE)
        assertEquals(items, everything.items)
        assertEquals(MediaPaging.MAX_PAGE_SIZE, everything.pageSize)
        // A huge page index does not overflow.
        assertTrue(MediaPaging.slice(items, page = Int.MAX_VALUE, pageSize = 400).items.isEmpty())
    }

    @Test
    fun pageCountAndPageOf() {
        assertEquals(1, MediaPaging.pageCount(0, 10))
        assertEquals(1, MediaPaging.pageCount(10, 10))
        assertEquals(2, MediaPaging.pageCount(11, 10))
        assertEquals(0, MediaPaging.pageOf(9, 10))
        assertEquals(1, MediaPaging.pageOf(10, 10))
        assertFailsWith<IllegalArgumentException> { MediaPaging.pageCount(5, 0) }
        assertFailsWith<IllegalArgumentException> { MediaPaging.pageOf(-1, 10) }
    }

    @Test
    fun chunkIntoFoldersKeepsShortFoldersAsTheyAre() {
        val folder = MediaNode("f", "F", isBrowsable = true, children = listOf(MediaNode("a", "A", isPlayable = true)))
        assertSame(folder, MediaPaging.chunkIntoFolders(folder, 5))
    }

    @Test
    fun chunkIntoFoldersNamesAndStylesThePages() {
        val children = (1..7).map { MediaNode("e$it", "Episode $it", isPlayable = true, groupTitle = "Old") }
        val folder = MediaNode(
            "show",
            "Show",
            isBrowsable = true,
            artworkUri = "content://art/show",
            playableStyle = ContentStyle.List,
            children = children,
        )
        val chunked = MediaPaging.chunkIntoFolders(folder, 3)
        assertEquals(listOf("1–3", "4–6", "7–7"), chunked.children.map { it.title })
        assertEquals(ContentStyle.List, chunked.browsableStyle)
        val page = chunked.children.first()
        assertTrue(page.isBrowsable)
        assertEquals("Show", page.subtitle)
        assertEquals("content://art/show", page.artworkUri)
        assertEquals(ContentStyle.List, page.playableStyle)
        assertTrue(page.children.all { it.groupTitle == null })
        assertEquals(7, chunked.children.sumOf { it.children.size })
    }
}
