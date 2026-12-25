package io.github.halilozel1903.automedia.sample

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.halilozel1903.automedia.core.CompletionStatus

/** The artwork at [uri], loaded through the content provider; a tinted placeholder until it is there. */
@Composable
fun ArtworkImage(uri: String?, size: Dp?, modifier: Modifier = Modifier, corner: Dp = 8.dp, tint: Boolean = false) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(Artwork.cached(uri)) }
    LaunchedEffect(uri) {
        if (uri != null && bitmap == null) bitmap = Artwork.load(context, uri)
    }
    val shape = RoundedCornerShape(corner)
    val sized = if (size != null) modifier.size(size) else modifier.aspectRatio(1f)
    Box(sized.clip(shape).background(if (tint) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (tint) ColorFilter.tint(MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** The explicit and downloaded badges, as Android Auto shows them next to the subtitle. */
@Composable
fun Badges(entry: BrowseEntry) {
    if (entry.isExplicit) {
        Box(
            Modifier
                .padding(end = 6.dp)
                .size(16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text("E", color = MaterialTheme.colorScheme.surface, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
    if (entry.isDownloaded) {
        Icon(
            SampleIcons.Download,
            contentDescription = "Downloaded",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 4.dp).size(16.dp),
        )
    }
}

/** A list row: artwork, title, subtitle with badges, and the completion state or a chevron. */
@Composable
fun EntryRow(entry: BrowseEntry, category: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(entry.artworkUri, size = if (category) 32.dp else 56.dp, tint = category)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = listOfNotNull(entry.subtitle, BrowseLayout.timeLeft(entry)).joinToString(" · ")
            if (subtitle.isNotEmpty() || entry.isExplicit || entry.isDownloaded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badges(entry)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (entry.completion == CompletionStatus.PartiallyPlayed && entry.progress != null) {
                LinearProgressIndicator(
                    progress = { entry.progress.toFloat() },
                    modifier = Modifier.padding(top = 6.dp).fillMaxWidth(0.6f).height(4.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        CompletionMark(entry)
    }
}

/** The right edge of a row: a chevron for folders, a dot for new items, a check for played ones. */
@Composable
fun CompletionMark(entry: BrowseEntry) {
    when {
        entry.isBrowsable -> Icon(SampleIcons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        entry.completion == CompletionStatus.NotPlayed ->
            Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
        entry.completion == CompletionStatus.FullyPlayed ->
            Icon(SampleIcons.Check, contentDescription = "Played", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        else -> Spacer(Modifier.size(10.dp))
    }
}

/** A grid tile: large artwork with the title and subtitle under it. */
@Composable
fun EntryTile(entry: BrowseEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(6.dp)) {
        ArtworkImage(entry.artworkUri, size = null, modifier = Modifier.fillMaxWidth(), corner = 12.dp)
        Spacer(Modifier.height(8.dp))
        Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Badges(entry)
            entry.subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A category tile: a small tinted icon and the title, as Android Auto draws category grids. */
@Composable
fun CategoryTile(entry: BrowseEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtworkImage(entry.artworkUri, size = 36.dp, tint = true)
            Spacer(Modifier.width(12.dp))
            Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A section header (the group title hint). */
@Composable
fun GroupHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

/** The small "Demo content" label in the top bar. */
@Composable
fun DemoChip() {
    Box(
        Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text("Demo content", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Two tiles per row, for grid sections. */
@Composable
fun <T> TwoColumns(items: List<T>, content: @Composable (T, Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { content(it, Modifier.weight(1f)) }
        repeat(2 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}
