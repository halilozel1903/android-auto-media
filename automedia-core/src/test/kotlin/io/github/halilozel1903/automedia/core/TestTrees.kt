package io.github.halilozel1903.automedia.core

/** A small podcast and music tree shared by the tests. */
internal object TestTrees {

    fun art(key: String) = "content://test.art/$key"

    fun podcastApp(): MediaTree = mediaTree {
        style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
        tab("home", "Home") {
            group("Continue listening") {
                playable("home/ep-2", "Low Tide", MediaKind.PodcastEpisode) {
                    contentId = "ep-2"
                    progress(0.5)
                }
            }
            group("New episodes") {
                playable("home/ep-3", "Fog Signals", MediaKind.PodcastEpisode) { contentId = "ep-3" }
            }
        }
        tab("podcasts", "Podcasts") {
            browsable("show/harbor", "Harbor Hours", MediaKind.Podcast) {
                artworkUri = art("show/harbor")
                style(playable = ContentStyle.List)
                playable("ep-1", "The Night Ferry", MediaKind.PodcastEpisode) {
                    durationMs = 40_000
                    mediaUri = "content://test.audio/ep-1"
                    played()
                }
                playable("ep-2", "Low Tide", MediaKind.PodcastEpisode) {
                    durationMs = 30_000
                    mediaUri = "content://test.audio/ep-2"
                    progress(0.5)
                }
                playable("ep-3", "Fog Signals", MediaKind.PodcastEpisode) {
                    durationMs = 50_000
                    mediaUri = "content://test.audio/ep-3"
                    notPlayed()
                }
            }
        }
        tab("music", "Music") {
            style(browsable = ContentStyle.CategoryGrid)
            browsable("genre/jazz", "Jazz", MediaKind.Genre) {
                browsable("album/blue", "Blue Hour", MediaKind.Album) {
                    playable = true
                    artist = "The Quiet Coast"
                    playable("track/1", "Slow Lights") { artist = "The Quiet Coast"; albumTitle = "Blue Hour" }
                    playable("track/2", "Harbor Night") { artist = "The Quiet Coast"; albumTitle = "Blue Hour"; explicit = true }
                }
            }
        }
        tab("downloads", "Downloads") {
            playable("dl/ep-1", "The Night Ferry", MediaKind.PodcastEpisode) {
                contentId = "ep-1"
                downloaded = true
            }
        }
    }
}
