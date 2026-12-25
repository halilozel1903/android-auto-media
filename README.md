<p align="center">
  <img src="docs/banner.svg" alt="android-auto-media: Media3 browse trees for Android Auto, built with a type-safe Kotlin DSL" width="100%">
</p>

<p align="center">
  <a href="https://github.com/halilozel1903/android-auto-media/actions/workflows/ci.yml"><img src="https://github.com/halilozel1903/android-auto-media/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://jitpack.io/#halilozel1903/android-auto-media"><img src="https://jitpack.io/v/halilozel1903/android-auto-media.svg" alt="JitPack"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Media3-1.11-3DDC84?logo=android&logoColor=white" alt="Media3 1.11">
  <img src="https://img.shields.io/badge/minSdk-24-3DDC84?logo=android&logoColor=white" alt="minSdk 24">
  <img src="https://img.shields.io/badge/platform-Android%20Auto-3DDC84?logo=androidauto&logoColor=white" alt="Android Auto">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT License"></a>
</p>

**android-auto-media** builds the browse tree of an Android Auto **media app** (music, podcasts, audiobooks, radio) and serves it from a Media3 `MediaLibraryService`. Describe the tree with a type-safe Kotlin DSL: root tabs, browsable and playable nodes, artwork, content style hints (lists, grids, category grids), group titles, completion status and progress, explicit and downloaded badges, search and paging. A ready `MediaLibrarySession.Callback` serves it page by page, answers search, turns "play this episode" into a queue of the whole show, resumes where the listener stopped and keeps the car's progress bars up to date.

```kotlin
class PlaybackService : MediaTreeLibraryService() {
    override fun createTree() = mediaTree {
        style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
        tab("podcasts", "Podcasts") {
            browsable("show-harbor", "Harbor Hours", MediaKind.Podcast) {
                artworkUri = ArtProvider.uri(this@PlaybackService, "show-harbor")
                playable("ep-harbor-2", "Low Tide Market", MediaKind.PodcastEpisode) {
                    mediaUri = "https://example.com/harbor/2.mp3"
                    durationMs = 38_000
                    progress(0.4)
                }
            }
        }
    }
}
```

> **Media apps, not templates.** This library is for apps that Android Auto draws itself from a media browse tree (`MediaLibraryService`, category `media`). For navigation, point of interest, parking, charging or IoT apps built from Car App Library templates (`ListTemplate`, `GridTemplate`, `PaneTemplate`, `NavigationTemplate`), see [android-auto-kit](https://github.com/halilozel1903/android-auto-kit). The two don't overlap: android-auto-kit has no browse tree, and this library has no templates.

## Screenshots

These are captured by CI on an Android emulator (Pixel 7, API 35) and committed by the workflow. They show the sample's **phone screen**, which connects to the sample's `MediaLibraryService` with a Media3 `MediaBrowser`, the same kind of client Android Auto is, and draws the tree it gets back: the tabs, the content style hints, group titles, completion status, badges and search results all come from the service's `MediaItem`s and extras. The content is bundled **demo content**: invented shows, albums and tracks, artwork the app draws itself and audio it synthesizes (see [Sample app](#sample-app)).

| What | Captured in CI? |
| --- | --- |
| The phone screen browsing the `MediaLibraryService` | Yes, below |
| Android Auto / the Desktop Head Unit | **No.** The DHU needs the Android Auto app on the device with its head unit server running; CI emulator images don't have Android Auto. Try the sample on the [Desktop Head Unit](#testing-with-the-desktop-head-unit) yourself. There is no picture of a car screen here, real or imitated. |

| Home: groups, progress, grid tiles | Podcasts: a grid of shows | A show: completion status |
| :---: | :---: | :---: |
| <img src="docs/screenshots/phone-home.png" alt="Home tab with a Continue listening group of three partially played episodes with progress bars and time left, a New episodes group with new dots, and a Fresh albums group of grid tiles" width="240"> | <img src="docs/screenshots/phone-podcasts.png" alt="Podcasts tab showing four shows as grid tiles with generated cover art: Harbor Hours, Small Engines, Night Kitchen and Field Notes" width="240"> | <img src="docs/screenshots/phone-show.png" alt="Harbor Hours episodes as a list: The Night Ferry played with a check mark, Low Tide Market partially played with a progress bar, and three new episodes; two are marked downloaded" width="240"> |
| **Paging: 30 episodes in pages of 10** | **Music: category grid** | **An album: explicit badges** |
| <img src="docs/screenshots/phone-paging.png" alt="Field Notes split into three folders: Episodes 1–10, Episodes 11–20 and Episodes 21–30" width="240"> | <img src="docs/screenshots/phone-music.png" alt="Music tab with Ambient, Jazz, Lo-fi and Synthwave as category tiles with tinted icons" width="240"> | <img src="docs/screenshots/phone-album.png" alt="Late Shift album tracks as a list, two of them with the explicit E badge" width="240"> |
| **Search, grouped by tab** | **Now playing** | **Dark theme** |
| <img src="docs/screenshots/phone-search.png" alt="Search results for night, grouped under Podcasts and Music headers" width="240"> | <img src="docs/screenshots/phone-nowplaying.png" alt="Now playing screen for Low Tide Market, paused where the listener stopped, with large artwork, position and duration, previous, play and next buttons" width="240"> | <img src="docs/screenshots/phone-home-dark.png" alt="The Home tab in the dark theme" width="240"> |

## Why

Android Auto draws media apps itself, from whatever your `MediaLibraryService` returns, so all the "UI" is in the browse tree and its extras: a root whose children become tabs (at most four, all browsable), content style hints that pick lists or grids per folder, group titles that must stay together, completion status and a completion percentage for podcasts, explicit and download badges, and a root extra that turns search on. Getting any of it wrong fails silently in the car. Then there is the session work: `onGetChildren` with paging and the browser's root hints, `onSearch` and `onGetSearchResult`, resolving media ids to playable items in `onAddMediaItems` and `onSetMediaItems` (controllers never send uris), voice requests that arrive as a search query, playback resumption, and telling browsers when progress changed.

android-auto-media puts the tree in a small Kotlin model with a DSL that checks those rules, and gives you a callback that does the session work.

## Features

- **Type-safe DSL**: `mediaTree { tab { browsable { playable { } } } }` with `@DslMarker` scopes, `MediaKind` (folder, music, album, artist, playlist, genre, podcast, episode, audiobook, chapter, radio station) mapped to Media3 media types.
- **Root tabs**: at most four, all browsable; checked when the tree is built. Browser root hints (`KEY_ROOT_CHILDREN_LIMIT`, browsable only) are honored.
- **Content style hints**: `style(browsable = ContentStyle.Grid, playable = ContentStyle.List)` per folder, tree-wide defaults on the root, `singleItemStyle` per node; list, grid, category list and category grid.
- **Group titles**: `group("Continue listening") { ... }` sets the group title hint on every child added in the block; split groups are reported.
- **Completion status and progress**: `notPlayed()`, `progress(0.4)`, `played()`; with a progress store the served tree follows real playback (fully played from 95 %).
- **Badges**: `explicit = true` and `downloaded = true` become `IS_EXPLICIT` and `DOWNLOAD_STATUS` extras.
- **Shortcuts**: `shortcut("home-ep-2", node)` lists a node in a second place; both share a content key, so progress, search and dedup treat them as one.
- **Search**: the default `TextSearch` matches every word against titles, subtitles, artists and albums (ignoring case and accents), ranks title matches first and groups results under their tab's title; or pass `search { query, tree -> ... }`.
- **Paging**: `MediaPaging.slice` answers `page`/`pageSize` requests; `paginate(10) { first, last -> "Episodes $first–$last" }` splits long folders into sub-folders.
- **Session callback**: `MediaTreeCallback` serves root, children, items, search and search results; resolves media ids (and voice queries) into queues: an episode queues its show from that episode, an album its tracks; resumes partially played items; implements playback resumption; `refresh(session)` and `setTree(session, tree)` notify only the folders that changed.
- **Service base class**: `MediaTreeLibraryService` with ExoPlayer, audio focus, a `SharedPreferences` progress store and a `ProgressTracker`, or wire the callback into your own service.
- **Artwork**: `ArtworkProvider`, a read-only `ContentProvider` base that renders or loads artwork by key and serves it as `content://`, the only artwork Android Auto loads.
- **Validation**: `tree.validate()` returns typed `TreeIssue`s (`TooManyTabs`, `TabNotBrowsable`, `DuplicateIds`, `BlankTitle`, `NotActionable`, `ChildrenOfPlayable`, `InvalidProgress`, `CompletionOnFolder`, `SplitGroup`, `UnsupportedArtwork`, `EmptyFolder`).
- **Pure Kotlin core** (`android-auto-media-core`): the model, DSL, extras, paging, search, validation, progress and the server logic behind the callback, with 72 unit tests that run on any JVM.

## Installation

Add JitPack to `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Then the dependency:

```kotlin
dependencies {
    implementation("com.github.halilozel1903.android-auto-media:android-auto-media:1.0.0")
    // Only the pure Kotlin tree, DSL, extras, paging, search and server logic (for JVM modules and tests):
    // implementation("com.github.halilozel1903.android-auto-media:android-auto-media-core:1.0.0")
}
```

The library brings `androidx.media3:media3-session` and `media3-common` 1.8.0 as `api` dependencies (ExoPlayer is used by `MediaTreeLibraryService`) and needs `minSdk` 24.

Declare the service, the media app descriptor (the library ships `@xml/automedia_automotive_app_desc`) and, for artwork, your provider:

```xml
<application ...>
    <meta-data
        android:name="com.google.android.gms.car.application"
        android:resource="@xml/automedia_automotive_app_desc" />

    <service
        android:name=".PlaybackService"
        android:exported="true"
        android:foregroundServiceType="mediaPlayback">
        <intent-filter>
            <action android:name="androidx.media3.session.MediaLibraryService" />
            <action android:name="android.media.browse.MediaBrowserService" />
        </intent-filter>
    </service>

    <provider
        android:name=".ArtProvider"
        android:authorities="${applicationId}.artwork"
        android:exported="true" />
</application>
```

The library's manifest adds `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK`.

> The build is also set up for Maven Central (`io.github.halilozel1903:android-auto-media`) via the vanniktech publish plugin.

## Usage

**The tree**

```kotlin
val tree = mediaTree {
    // Tree-wide defaults, sent with the library root.
    style(browsable = ContentStyle.Grid, playable = ContentStyle.List)

    tab("home", "Home") {
        group("Continue listening") {
            shortcut("home-ep-harbor-2", lowTide)          // the same episode, listed twice
        }
        group("Fresh albums") {
            shortcut("home-album-tidepools", tidepools)
        }
    }
    tab("podcasts", "Podcasts") {
        browsable("show-field", "Field Notes", MediaKind.Podcast) {
            artworkUri = art("show-field")
            paginate(10) { first, last -> "Episodes $first–$last" }
            (1..30).forEach { n ->
                playable("ep-field-$n", "Walk $n", MediaKind.PodcastEpisode) {
                    mediaUri = audio("ep-field-$n")
                    durationMs = 24_000
                    notPlayed()
                }
            }
        }
    }
    tab("music", "Music") {
        style(browsable = ContentStyle.CategoryGrid)
        browsable("genre-lofi", "Lo-fi", MediaKind.Genre) {
            artworkUri = art("genre-lofi")                   // a white icon; the car tints category items
            browsable("album-lateshift", "Late Shift", MediaKind.Album) {
                playable = true                              // play the whole album from its row
                playable("track-lateshift-2", "Up All Night") {
                    explicit = true
                    downloaded = true
                    mediaUri = audio("track-lateshift-2")
                }
            }
        }
    }
    search { query, tree -> mySearch(query, tree) }          // optional; TextSearch by default
}
```

`mediaTree` throws a `MediaTreeException` listing every error; `tree.validate()` also returns the warnings.

**The service**

```kotlin
class PlaybackService : MediaTreeLibraryService() {
    override fun createTree(): MediaTree = buildTree()

    // Optional overrides:
    override val queuePolicy = QueuePolicy.Siblings                    // play one episode, queue the rest of the show
    override fun createProgressStore(): ProgressStore? = PreferencesProgressStore(this)
    override fun createPlayer(): Player = ExoPlayer.Builder(this).build()
}

// New content (a sync finished): only the folders that changed are re-fetched by the car.
service.updateTree(newTree)
```

**Your own service**

```kotlin
val server = MediaTreeServer(tree, progressStore = PreferencesProgressStore(context))
val callback = MediaTreeCallback(server, artworkUri = { Uri.parse(it) })
val session = MediaLibrarySession.Builder(this, player, callback).build()
ProgressTracker(player, server) { callback.refresh(session) }.start()
```

**Artwork**

```kotlin
class ArtProvider : ArtworkProvider() {
    override fun render(key: String, sizePx: Int): Bitmap? = covers.draw(key, sizePx)   // or decode a file
}

val uri = ArtworkProvider.uri("${context.packageName}.artwork", "show-harbor")   // content://…/art/show-harbor
```

**Extras without Android**

```kotlin
AutoExtras.of(node)        // {CONTENT_STYLE_GROUP_TITLE_HINT=Continue listening, PLAYBACK_STATUS=1, COMPLETION_PERCENTAGE=0.4}
AutoExtras.root(tree)      // {SEARCH_SUPPORTED=true, CONTENT_STYLE_BROWSABLE_HINT=2, CONTENT_STYLE_PLAYABLE_HINT=1}
node.toMediaItem()         // the Media3 MediaItem with a Bundle of the same extras
```

**Tests on the JVM**

```kotlin
val server = MediaTreeServer(tree, InMemoryProgressStore())
val tabs = (server.children("root", page = 0, pageSize = 50, RootHints(childrenLimit = 4)) as ChildrenResult.Found).page.items
val queue = server.playbackQueue(listOf("ep-harbor-2"))   // the show's five episodes, starting at the second
server.saveProgress("ep-harbor-2", PlaybackProgress(30_000, 38_000))
server.refresh()                                          // ["home", "show-harbor"]: the folders to notify
```

## Testing with the Desktop Head Unit

CI can't run Android Auto, so the car side is tested by hand with the Desktop Head Unit (DHU):

1. Install the DHU: Android Studio > SDK Manager > SDK Tools > **Android Auto Desktop Head Unit Emulator**.
2. On a phone (or an emulator with Google Play) install Android Auto, open its settings, tap the version number ten times to enable developer mode, then choose **Start head unit server** from the overflow menu. Enable **Unknown sources** in the developer settings so a debug build shows up.
3. Install the sample: `./gradlew :sample:installDebug`.
4. Forward the port and start the DHU:

   ```bash
   adb forward tcp:5277 tcp:5277
   $ANDROID_SDK_ROOT/extras/google/auto/desktop-head-unit
   ```

5. Open the media launcher on the DHU and pick **Tidewave**: Home, Podcasts, Music and Downloads appear as tabs.

See the official guides, [Build media apps for cars](https://developer.android.com/training/cars/media) and [Test Android apps for cars](https://developer.android.com/training/cars/testing/dhu).

## API

| Core (`automedia-core`) | What it does |
| --- | --- |
| `mediaTree { }`, `MediaTreeBuilder`, `FolderBuilder`, `ItemBuilder` | The DSL: `tab`, `browsable`, `playable`, `style`, `group`, `shortcut`, `paginate`, `search`, `notPlayed`, `progress`, `played`, `extra` |
| `MediaTree` | `tabs`, `node`, `parentOf`, `children`, `path`, `tabOf`, `flatten`, `playableSiblings`, `playableDescendants`, `search`, `validate`, `map`, `withProgress`, `changedParents` |
| `MediaNode`, `MediaKind`, `ContentStyle`, `CompletionStatus` | The model |
| `AutoExtras` | Extras keys and values (`CONTENT_STYLE_*`, `SEARCH_SUPPORTED`, `COMPLETION_*`, `IS_EXPLICIT`, `DOWNLOAD_STATUS`, root hints), `of(node)`, `root(tree)` |
| `MediaPaging`, `MediaPage` | `slice`, `pageCount`, `pageOf`, `chunkIntoFolders` |
| `MediaSearch`, `TextSearch` | Search |
| `MediaTreeServer`, `RootHints`, `ChildrenResult`, `PlaybackQueue`, `QueuePolicy` | The logic behind the callback: root, children, search cache, playback queues, resumption, refresh |
| `PlaybackProgress`, `ProgressStore`, `InMemoryProgressStore` | Progress and completion |
| `TreeIssue`, `MediaTreeLimits`, `MediaTreeException` | Validation |

| Android (`automedia`) | What it does |
| --- | --- |
| `MediaTreeCallback(server, artworkUri)` | `MediaLibrarySession.Callback`: root, children, item, search, add/set media items, playback resumption; `refresh`, `setTree`, `notifyChanged` |
| `MediaTreeLibraryService` | `MediaLibraryService` base: `createTree`, `createPlayer`, `createProgressStore`, `createCallback`, `queuePolicy`, `artworkUri`, `updateTree` |
| `MediaNodeItems`, `MediaNode.toMediaItem()` | Nodes to Media3 `MediaItem`s, `bundleOf`, `rootParams`, `rootHints`, `mediaType` |
| `ProgressTracker` | Saves playback progress while playing, on pause, on skip and at the end |
| `PreferencesProgressStore` | `ProgressStore` on `SharedPreferences` |
| `ArtworkProvider` | `content://` artwork from a `render(key, sizePx)` function, cached as PNG |

## Sample app

The `sample` module is **Tidewave**, a podcast and music app on **demo content**. Everything in it is made up for the sample and labelled as such in the app: the shows (Harbor Hours, Small Engines, Night Kitchen, Field Notes), the artists and albums, the artwork (drawn on a `Canvas` with a "DEMO" tag) and the audio (a short tone sequence synthesized per item, as long as the duration the tree reports). The explicit and downloaded flags are demo flags that show the badges. Nothing is loaded from the network.

- `PlaybackService`: a `MediaTreeLibraryService` serving `DemoTree` to Android Auto.
- `ArtProvider`: an `ArtworkProvider` for the generated covers and category icons.
- The phone screen: `LibraryClient` connects to `PlaybackService` with a `MediaBrowser` and the Compose UI lays out what comes back by the content style hints (grids, lists, category tiles, group headers), shows completion and badges, searches through the service and controls the same player Android Auto does.

Taps can't be timed reliably through adb, so the app opens a fixed place in the tree from an intent extra (used by `scripts/screenshots.sh`):

```bash
./gradlew :sample:installDebug
adb shell am start -n io.github.halilozel1903.automedia.sample/.MainActivity --es scene album
```

`scene` is one of `home`, `podcasts`, `show`, `paging`, `music`, `album`, `search` or `nowplaying`. A scene logs `SCENE_READY` once its children and their artwork have loaded through the service, or `SCENE_FAILED`; the script fails on either a failure or a timeout.

## Project structure

| Module | What it is |
| --- | --- |
| `automedia-core` | Pure Kotlin: tree model, DSL, extras, paging, search, validation, progress, `MediaTreeServer`. Published as `android-auto-media-core` |
| `automedia` | Media3: `MediaTreeCallback`, `MediaTreeLibraryService`, `MediaNodeItems`, `ProgressTracker`, `PreferencesProgressStore`, `ArtworkProvider`. Robolectric tests. Published as `android-auto-media` |
| `sample` | Tidewave: the media service, generated art and audio, and the phone browse screen with screenshot scenes |

## Tech stack

Kotlin 2.5 · AGP 9.5 with built-in Kotlin · Gradle 9.9 · Media3 1.11 (session, ExoPlayer) · Jetpack Compose (BOM 2026.12, Material 3) for the sample · kotlinx.coroutines · JUnit and Robolectric · GitHub Actions with an Android emulator

## License

MIT. See [LICENSE](LICENSE).
