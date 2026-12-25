package io.github.halilozel1903.automedia.sample

import io.github.halilozel1903.automedia.MediaTreeLibraryService
import io.github.halilozel1903.automedia.core.MediaTree

/**
 * The media service Android Auto connects to, and the phone screen too ([LibraryClient]). Everything else comes from
 * [MediaTreeLibraryService]: browsing, search, queues, ExoPlayer and progress tracking.
 */
class PlaybackService : MediaTreeLibraryService() {
    override fun createTree(): MediaTree = DemoTree.build(
        artUri = { key -> ArtProvider.uri(this, key) },
        audioUri = { id -> DemoAudioProvider.uri(this, id).toString() },
    )
}
