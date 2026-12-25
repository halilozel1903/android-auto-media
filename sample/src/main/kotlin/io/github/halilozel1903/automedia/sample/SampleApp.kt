package io.github.halilozel1903.automedia.sample

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.halilozel1903.automedia.core.ContentStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** A folder the user opened below a tab. */
private data class Opened(val id: String, val title: String)

/**
 * The phone screen: the root tabs, folders laid out from their content style hints (lists, grids, category grids,
 * group headers), badges and completion state, search, and the player. Everything comes from [PlaybackService]
 * through [LibraryClient].
 */
@Composable
fun SampleApp(scene: Scene?) {
    val context = LocalContext.current.applicationContext
    val client = remember { LibraryClient(context) }
    val scope = rememberCoroutineScope()
    DisposableEffect(client) { onDispose { client.release() } }

    var tabs by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var rootHints by remember { mutableStateOf(StyleHints()) }
    var error by remember { mutableStateOf<String?>(null) }
    var started by remember { mutableStateOf(false) }
    var tabId by remember { mutableStateOf(scene?.tab) }
    val opened = remember { mutableStateListOf<Opened>() }
    var searchQuery by remember { mutableStateOf(scene?.searchQuery) }
    var playerOpen by remember { mutableStateOf(scene?.nowPlaying != null) }
    // Screens that finished loading their content and artwork.
    val readyKeys = remember { mutableStateListOf<String>() }
    val markReady: (String) -> Unit = { key -> if (key !in readyKeys) readyKeys += key }

    fun fail(message: String) {
        error = message
        scene?.let { logScene("SCENE_FAILED ${it.key}: $message", failed = true) }
    }

    LaunchedEffect(Unit) {
        try {
            val (_, hints) = client.root()
            rootHints = hints
            tabs = client.tabs()
            if (tabId == null || tabs.none { it.mediaId == tabId }) tabId = tabs.firstOrNull()?.mediaId
            scene?.path?.forEach { id -> opened += Opened(id, client.item(id).mediaMetadata.title?.toString().orEmpty()) }
            scene?.nowPlaying?.let { client.load(it) }
            started = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e.message ?: "Could not reach the media service")
        }
    }

    // Keeps the position fresh while playing.
    LaunchedEffect(client.isPlaying) {
        while (client.isPlaying) {
            client.tick()
            delay(500)
        }
    }

    // Tells scripts/screenshots.sh when the scene's screen has loaded its children and their artwork.
    val expectedKey = when {
        scene == null -> null
        scene.nowPlaying != null -> "player"
        scene.searchQuery != null -> "search"
        else -> scene.path.lastOrNull() ?: scene.tab
    }
    val sceneReady = expectedKey != null && expectedKey in readyKeys
    LaunchedEffect(sceneReady) {
        if (scene != null && sceneReady) {
            repeat(3) { withFrameNanos { } }
            delay(1_500)
            repeat(3) { withFrameNanos { } }
            logScene("SCENE_READY ${scene.key}")
        }
    }

    BackHandler(enabled = playerOpen || searchQuery != null || opened.isNotEmpty()) {
        when {
            playerOpen -> playerOpen = false
            searchQuery != null -> searchQuery = null
            else -> opened.removeAt(opened.lastIndex)
        }
    }

    val play: (BrowseEntry) -> Unit = { entry -> scope.launch { runCatching { client.play(entry.id) } } }
    val open: (BrowseEntry) -> Unit = { entry ->
        if (entry.isBrowsable) {
            searchQuery = null
            opened += Opened(entry.id, entry.title)
        } else {
            play(entry)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                title = opened.lastOrNull()?.title,
                searching = searchQuery != null,
                onBack = {
                    if (searchQuery != null) searchQuery = null else if (opened.isNotEmpty()) opened.removeAt(opened.lastIndex)
                },
                onSearch = { searchQuery = "" },
            )
            Box(Modifier.weight(1f)) {
                val currentTab = tabId
                when {
                    error != null -> Message(error.orEmpty())
                    !started || currentTab == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    searchQuery != null -> SearchScreen(
                        client = client,
                        initialQuery = searchQuery.orEmpty(),
                        onOpen = open,
                        onReady = { markReady("search") },
                        onFailed = ::fail,
                    )
                    else -> Column {
                        if (opened.isEmpty()) {
                            TabBar(tabs, currentTab) { tabId = it }
                        }
                        FolderScreen(
                            client = client,
                            parentId = opened.lastOrNull()?.id ?: currentTab,
                            rootHints = rootHints,
                            onOpen = open,
                            onReady = markReady,
                            onFailed = ::fail,
                        )
                    }
                }
            }
            if (client.nowPlaying != null && !playerOpen) {
                MiniPlayer(client) { playerOpen = true }
            } else {
                Spacer(Modifier.navigationBarsPadding())
            }
        }
        if (playerOpen && client.nowPlaying != null) {
            NowPlayingScreen(client, onClose = { playerOpen = false }, onReady = { markReady("player") })
        }
    }
}

@Composable
private fun TopBar(title: String?, searching: Boolean, onBack: () -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title != null || searching) {
            IconButton(onClick = onBack) { Icon(SampleIcons.Back, contentDescription = "Back") }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = when {
                searching -> "Search"
                title != null -> title
                else -> "Tidewave"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = if (title == null && !searching) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        DemoChip()
        if (!searching) {
            IconButton(onClick = onSearch) { Icon(SampleIcons.Search, contentDescription = "Search") }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabBar(tabs: List<MediaItem>, selectedId: String, onSelect: (String) -> Unit) {
    val index = tabs.indexOfFirst { it.mediaId == selectedId }.coerceAtLeast(0)
    PrimaryTabRow(selectedTabIndex = index) {
        tabs.forEach { tab ->
            Tab(
                selected = tab.mediaId == selectedId,
                onClick = { onSelect(tab.mediaId) },
                text = { Text(tab.mediaMetadata.title?.toString().orEmpty(), maxLines = 1) },
            )
        }
    }
}

private sealed interface FolderState {
    data object Loading : FolderState

    data class Loaded(val sections: List<BrowseSection>) : FolderState
}

/** One folder of the browse tree, reloaded when the service says its children changed. */
@Composable
private fun FolderScreen(
    client: LibraryClient,
    parentId: String,
    rootHints: StyleHints,
    onOpen: (BrowseEntry) -> Unit,
    onReady: (String) -> Unit,
    onFailed: (String) -> Unit,
) {
    val context = LocalContext.current
    var state by remember(parentId) { mutableStateOf<FolderState>(FolderState.Loading) }
    LaunchedEffect(parentId) {
        suspend fun load() {
            val parent = client.item(parentId)
            val hints = LibraryClient.hintsOf(parent.mediaMetadata.extras).orElse(rootHints)
            val entries = client.children(parentId).map(LibraryClient::entryOf)
            if (!Artwork.preload(context, entries.mapNotNull { it.artworkUri })) {
                onFailed("Artwork of $parentId could not be loaded")
            }
            state = FolderState.Loaded(BrowseLayout.sections(entries, hints))
        }
        try {
            load()
            onReady(parentId)
            client.subscribe(parentId)
            client.changes.filter { it == parentId }.collect { load() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailed(e.message ?: "Could not load $parentId")
        }
    }

    when (val current = state) {
        FolderState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is FolderState.Loaded -> SectionList(current.sections, onOpen)
    }
}

@Composable
private fun SectionList(sections: List<BrowseSection>, onOpen: (BrowseEntry) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)) {
        sections.forEachIndexed { index, section ->
            if (section.showHeader && section.groupTitle != null) {
                item(key = "header-$index") { GroupHeader(section.groupTitle) }
            }
            when (section.style) {
                ContentStyle.Grid -> items(section.entries.chunked(2), key = { row -> "grid-" + row.first().id }) { row ->
                    TwoColumns(row) { entry, modifier -> EntryTile(entry, onClick = { onOpen(entry) }, modifier = modifier) }
                }
                ContentStyle.CategoryGrid -> items(section.entries.chunked(2), key = { row -> "cat-" + row.first().id }) { row ->
                    Box(Modifier.padding(vertical = 4.dp)) {
                        TwoColumns(row) { entry, modifier -> CategoryTile(entry, onClick = { onOpen(entry) }, modifier = modifier.padding(horizontal = 4.dp)) }
                    }
                }
                ContentStyle.List, ContentStyle.CategoryList -> items(section.entries, key = { it.id }) { entry ->
                    EntryRow(entry, category = section.style == ContentStyle.CategoryList, onClick = { onOpen(entry) })
                }
            }
        }
        item(key = "footer") {
            Text(
                "Browse tree served by PlaybackService (MediaLibraryService) · demo content",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(24.dp),
            )
        }
    }
}

/** Search through the service, as a voice or keyboard search from the car does. */
@Composable
private fun SearchScreen(
    client: LibraryClient,
    initialQuery: String,
    onOpen: (BrowseEntry) -> Unit,
    onReady: () -> Unit,
    onFailed: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf(initialQuery) }
    var sections by remember { mutableStateOf<List<BrowseSection>?>(null) }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            sections = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        try {
            val entries = client.search(query).map(LibraryClient::entryOf)
            Artwork.preload(context, entries.mapNotNull { it.artworkUri })
            sections = BrowseLayout.sections(entries, StyleHints(ContentStyle.List, ContentStyle.List))
            onReady()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailed(e.message ?: "Search failed")
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Shows, episodes, albums, tracks") },
            leadingIcon = { Icon(SampleIcons.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val current = sections
        when {
            current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            current.isEmpty() && query.isNotBlank() -> Message("Nothing matches \"$query\"")
            else -> SectionList(current, onOpen)
        }
    }
}

@Composable
private fun MiniPlayer(client: LibraryClient, onOpen: () -> Unit) {
    val item = client.nowPlaying ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = { if (client.durationMs > 0) client.positionMs.toFloat() / client.durationMs else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(item.mediaMetadata.artworkUri?.toString(), size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.mediaMetadata.title?.toString().orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        item.mediaMetadata.artist?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = client::toggle) {
                    Icon(if (client.isPlaying) SampleIcons.Pause else SampleIcons.Play, contentDescription = if (client.isPlaying) "Pause" else "Play")
                }
            }
        }
    }
}

/** The player: what the session plays, with its artwork and position. */
@Composable
private fun NowPlayingScreen(client: LibraryClient, onClose: () -> Unit, onReady: () -> Unit) {
    val item = client.nowPlaying ?: return
    val context = LocalContext.current
    val artwork = item.mediaMetadata.artworkUri?.toString()
    LaunchedEffect(item.mediaId, client.playbackState) {
        val artLoaded = artwork == null || Artwork.load(context, artwork) != null
        if (client.playbackState == Player.STATE_READY && artLoaded) onReady()
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(SampleIcons.Close, contentDescription = "Close") }
                Text("Now playing", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                DemoChip()
            }
            Spacer(Modifier.height(24.dp))
            ArtworkImage(artwork, size = null, modifier = Modifier.fillMaxWidth(), corner = 20.dp)
            Spacer(Modifier.height(28.dp))
            Text(
                item.mediaMetadata.title?.toString().orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Text(
                listOfNotNull(item.mediaMetadata.artist?.toString(), item.mediaMetadata.subtitle?.toString()).distinct().joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(28.dp))
            LinearProgressIndicator(
                progress = { if (client.durationMs > 0) client.positionMs.toFloat() / client.durationMs else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(BrowseLayout.time(client.positionMs), style = MaterialTheme.typography.labelMedium)
                Text(BrowseLayout.time(client.durationMs), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                IconButton(onClick = client::previous) { Icon(SampleIcons.Previous, contentDescription = "Previous", modifier = Modifier.size(32.dp)) }
                FilledIconButton(onClick = client::toggle, modifier = Modifier.size(72.dp)) {
                    Icon(if (client.isPlaying) SampleIcons.Pause else SampleIcons.Play, contentDescription = if (client.isPlaying) "Pause" else "Play", modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = client::next) { Icon(SampleIcons.Next, contentDescription = "Next", modifier = Modifier.size(32.dp)) }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Played by PlaybackService, the same session Android Auto controls. Demo audio is a generated tone sequence.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp).background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}
