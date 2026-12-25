package io.github.halilozel1903.automedia

import android.net.Uri
import org.robolectric.RuntimeEnvironment
import io.github.halilozel1903.automedia.core.PlaybackProgress
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class SupportTest {

    @Test
    fun artworkUrisRoundTripKeysWithSlashes() {
        val uri = ArtworkProvider.uri("com.example.artwork", "show/harbor hours")
        assertEquals("content", uri.scheme)
        assertEquals("com.example.artwork", uri.authority)
        assertEquals("show/harbor hours", ArtworkProvider.keyOf(uri))
        assertNull(ArtworkProvider.keyOf(Uri.parse("content://com.example.artwork/other/x")))
    }

    @Test
    fun preferencesStoreKeepsEntries() {
        val store = PreferencesProgressStore(RuntimeEnvironment.getApplication(), "test-progress")
        store.clear()
        store["ep-1"] = PlaybackProgress(12_000, 40_000, updatedAtMs = 7)
        assertEquals(PlaybackProgress(12_000, 40_000, 7), store["ep-1"])
        assertEquals(setOf("ep-1"), store.all().keys)
        assertEquals("ep-1", store.lastPlayed())
        store.remove("ep-1")
        assertNull(store["ep-1"])
    }

    @Test
    fun brokenEntriesAreIgnored() {
        assertNull(PreferencesProgressStore.decode("12,x,3"))
        assertNull(PreferencesProgressStore.decode("12,3"))
        assertEquals(PlaybackProgress(1, 2, 3), PreferencesProgressStore.decode("1,2,3"))
    }
}
