package com.rcm.player.ui

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rcm.player.R
import com.rcm.player.data.VideoFolder
import com.rcm.player.data.VideoItem
import com.rcm.player.data.VideoRepository
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.data.filter.hasUncertainPlaybackSupport

@Composable
internal fun folderName(folder: VideoFolder): String = if (folder.relativePath.isEmpty()) {
    stringResource(R.string.library_storage_root)
} else {
    folder.name
}

@Composable
internal fun FolderCard(folder: VideoFolder, repository: VideoRepository, grid: Boolean, onOpen: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)
    val cover: @Composable (Modifier) -> Unit = { size ->
        CinemaCover(
            repository, folder.coverUri, folder.modifiedAt,
            modifier = size.aspectRatio(16f / 9).clip(RoundedCornerShape(12.dp)),
        ) {
            Glyph(LibraryGlyph.FOLDER, null, size = 32.dp, tint = RcmCrimson)
        }
    }
    if (grid) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            cover(Modifier.fillMaxWidth())
            FolderLabels(folder, showPath = false)
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            cover(Modifier.width(100.dp))
            FolderLabels(folder, showPath = true, Modifier.weight(1f))
            Glyph(LibraryGlyph.CHEVRON, null, size = 18.dp)
        }
    }
}

@Composable
private fun FolderLabels(folder: VideoFolder, showPath: Boolean, modifier: Modifier = Modifier) {
    val secondary = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.76f)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            folderName(folder), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            pluralStringResource(R.plurals.library_video_count, folder.count, folder.count),
            style = MaterialTheme.typography.bodySmall, color = secondary,
        )
        val path = folder.relativePath.trimEnd('/')
        if (showPath && '/' in path) {
            Text(path, style = MaterialTheme.typography.bodySmall, color = secondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CinemaCover(
    repository: VideoRepository,
    uri: String?,
    modifiedAt: Long,
    modifier: Modifier,
    featured: Boolean = false,
    fallback: @Composable () -> Unit,
) {
    key(uri, modifiedAt) {
        val bitmap by produceState<ImageBitmap?>(null) {
            if (uri != null) value = repository.thumbnailFor(uri, featured)?.asImageBitmap()
        }
        Box(
            modifier.background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
            contentAlignment = Alignment.Center,
        ) {
            val image = bitmap
            if (image == null) fallback()
            else Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
internal fun ContinueWatchingCard(item: VideoItem, repository: VideoRepository, onPlay: () -> Unit) {
    val elapsed = DateUtils.formatElapsedTime(item.positionMs / 1_000)
    val duration = if (item.durationMs > 0) {
        stringResource(R.string.library_resume_time, elapsed, DateUtils.formatElapsedTime(item.durationMs / 1_000))
    } else elapsed
    val quality = qualityLabel(item.width, item.height)?.let { stringResource(it) }
    val metadata = listOfNotNull(duration, quality).joinToString(stringResource(R.string.library_metadata_separator))
    Box(
        Modifier.fillMaxWidth().heightIn(min = 172.dp)
            .clip(RoundedCornerShape(18.dp)).background(RcmObsidian).clickable(onClick = onPlay),
    ) {
        CinemaCover(repository, item.uri, item.modifiedAt, Modifier.matchParentSize(), featured = true) {
            Glyph(LibraryGlyph.FILM, null, size = 44.dp, tint = RcmWhite.copy(alpha = 0.4f))
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.9f)),
        )))
        Spacer(Modifier.fillMaxWidth().heightIn(max = 285.dp).aspectRatio(1.74f))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp, 46.dp, 16.dp, 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).background(RcmNeon, CircleShape))
                        Text(stringResource(R.string.library_continue_shortcut), color = RcmWhite,
                            style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        item.name.substringBeforeLast('.').ifBlank { item.name },
                        color = RcmWhite, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(metadata, color = RcmWhite, style = MaterialTheme.typography.labelMedium)
                }
                Canvas(Modifier.size(46.dp).background(RcmCrimson, CircleShape)) {
                    val unit = size.width / 46
                    drawPath(Path().apply {
                        moveTo(18 * unit, 15 * unit)
                        lineTo(31 * unit, 23 * unit)
                        lineTo(18 * unit, 31 * unit)
                        close()
                    }, RcmWhite)
                }
            }
            if (item.durationMs > 0) {
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(3.dp)
                    .clip(CircleShape).background(RcmWhite.copy(alpha = 0.42f))) {
                    Box(Modifier.fillMaxWidth((item.positionMs.toFloat() / item.durationMs).coerceIn(0f, 1f))
                        .height(3.dp).background(RcmCrimson))
                }
            }
        }
    }
}

@Composable
internal fun VideoCard(
    item: VideoItem,
    repository: VideoRepository,
    grid: Boolean,
    onOverride: (String, ItemOverride) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    selected: Boolean,
    selecting: Boolean,
    onSelect: () -> Unit,
    onDetails: () -> Unit,
    onPlay: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = if (selecting) onSelect else onPlay,
            onLongClick = onSelect,
            onLongClickLabel = stringResource(R.string.file_select),
        ).semantics { if (selecting) this.selected = selected },
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        val actions: @Composable () -> Unit = {
            if (selecting) {
                androidx.compose.material3.Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            } else {
                FilterItemMenu(item.name, item.isFavorite, { onFavorite(item.uri, it) }, onSelect, onDetails) {
                    onOverride(item.uri, it)
                }
            }
        }
        if (grid) {
            Column {
                VideoThumbnail(item, repository, Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VideoLabels(item, Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp))
                    actions()
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoThumbnail(item, repository, Modifier.width(116.dp).clip(RoundedCornerShape(9.dp)))
                VideoLabels(item, Modifier.weight(1f).padding(end = 4.dp))
                actions()
            }
        }
    }
}

@Composable
private fun VideoThumbnail(item: VideoItem, repository: VideoRepository, modifier: Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, item.uri, item.modifiedAt, item.sizeBytes) {
        value = null
        value = repository.thumbnail(item)?.asImageBitmap()
    }
    Box(
        modifier
            .aspectRatio(16f / 9)
            .background(MaterialTheme.colorScheme.secondaryContainer),
    ) {
        val image = bitmap
        if (image == null) {
            Glyph(
                LibraryGlyph.FILM,
                description = null,
                modifier = Modifier.align(Alignment.Center),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        if (item.durationMs > 0) {
            val duration = DateUtils.formatElapsedTime(item.durationMs / 1_000)
            val description = stringResource(R.string.library_duration_description, duration)
            Text(
                text = duration,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .background(Color(0xDE10171D), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .clearAndSetSemantics {
                        contentDescription = description
                    },
            )
        }
        if (item.positionMs > 0 && item.durationMs > 0) {
            val progress = (item.positionMs.toDouble() / item.durationMs).coerceIn(0.0, 1.0).toFloat()
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                color = if (LocalAppTheme.current.usesRcmPalette) RcmCrimson else MaterialTheme.colorScheme.primary,
                trackColor = Color(0xB010171D),
            )
        }
    }
}

@Composable
private fun VideoLabels(item: VideoItem, modifier: Modifier) {
    val context = LocalContext.current
    val quality = qualityLabel(item.width, item.height)?.let { stringResource(it) }
    val size = if (item.sizeBytes > 0) Formatter.formatShortFileSize(context, item.sizeBytes) else null
    val timestamp = if (item.modifiedAt > 0) item.modifiedAt else item.discoveredAt
    val new = timestamp > 0 && item.lastPlayedAt == 0L &&
        System.currentTimeMillis() - timestamp in 0L..(7L * DateUtils.DAY_IN_MILLIS)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.name,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
            )
            if (item.isFavorite) {
                Glyph(LibraryGlyph.STAR, stringResource(R.string.library_favorite_badge), size = 16.dp)
            }
        }
        val metadata = listOfNotNull(quality, size).joinToString(stringResource(R.string.library_metadata_separator))
        if (metadata.isNotEmpty()) {
            Text(
                metadata,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (hasUncertainPlaybackSupport(item.name)) {
            Text(
                stringResource(R.string.phase3_format_warning),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (item.hidden) {
            Text(
                stringResource(R.string.phase3_hidden_badge),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (new) {
            Text(
                stringResource(R.string.library_new),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

private fun qualityLabel(width: Int, height: Int): Int? {
    val shortEdge = minOf(width, height)
    val longEdge = maxOf(width, height)
    if (shortEdge <= 0) return null
    return when {
        shortEdge >= 2_160 || longEdge >= 3_840 -> R.string.library_quality_4k
        shortEdge >= 1_080 || longEdge >= 1_920 -> R.string.library_quality_fhd
        shortEdge >= 720 || longEdge >= 1_280 -> R.string.library_quality_hd
        else -> R.string.library_quality_sd
    }
}

internal enum class LibraryGlyph {
    BACK, CHEVRON, CHECK, CLOSE, CLOCK, FILM, FOLDER, GRID, HEART, LIST, MORE, SEARCH, SETTINGS, SORT, STAR,
}

@Composable
internal fun Glyph(
    glyph: LibraryGlyph,
    description: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    val semantics = if (description == null) Modifier else Modifier.semantics {
        contentDescription = description
    }
    Canvas(modifier.size(size).then(semantics)) {
        val unit = this.size.width / 24f
        val weight = unit * 1.65f
        fun at(x: Int, y: Int) = Offset(x * unit, y * unit)
        fun line(x1: Int, y1: Int, x2: Int, y2: Int) =
            drawLine(tint, at(x1, y1), at(x2, y2), weight, StrokeCap.Round)
        fun circle(radius: Int, x: Int, y: Int) =
            drawCircle(tint, radius * unit, at(x, y), style = Stroke(weight))
        fun rectangle(x: Int, y: Int, w: Int, h: Int) =
            drawRoundRect(tint, at(x, y), Size(w * unit, h * unit), CornerRadius(unit), style = Stroke(weight))

        when (glyph) {
            LibraryGlyph.BACK -> {
                line(4, 12, 20, 12)
                line(4, 12, 11, 5)
                line(4, 12, 11, 19)
            }
            LibraryGlyph.CHEVRON -> {
                line(9, 5, 16, 12)
                line(16, 12, 9, 19)
            }
            LibraryGlyph.CHECK -> {
                line(4, 12, 9, 17)
                line(9, 17, 20, 6)
            }
            LibraryGlyph.CLOSE -> {
                line(6, 6, 18, 18)
                line(6, 18, 18, 6)
            }
            LibraryGlyph.CLOCK -> {
                circle(9, 12, 12)
                line(12, 7, 12, 12)
                line(12, 12, 16, 14)
            }
            LibraryGlyph.FILM -> {
                rectangle(3, 4, 18, 16)
                line(7, 4, 7, 20)
                line(17, 4, 17, 20)
                line(3, 12, 7, 12)
                line(17, 12, 21, 12)
            }
            LibraryGlyph.HEART -> {
                val heart = Path().apply {
                    moveTo(12 * unit, 21 * unit)
                    cubicTo(9 * unit, 18 * unit, 2 * unit, 14 * unit, 2 * unit, 8.5f * unit)
                    cubicTo(2 * unit, 3 * unit, 8 * unit, 1 * unit, 12 * unit, 6 * unit)
                    cubicTo(16 * unit, 1 * unit, 22 * unit, 3 * unit, 22 * unit, 8.5f * unit)
                    cubicTo(22 * unit, 14 * unit, 15 * unit, 18 * unit, 12 * unit, 21 * unit)
                    close()
                }
                drawPath(heart, tint, style = Stroke(weight))
            }
            LibraryGlyph.STAR -> {
                line(12, 3, 15, 9)
                line(15, 9, 22, 10)
                line(22, 10, 17, 15)
                line(17, 15, 18, 21)
                line(18, 21, 12, 18)
                line(12, 18, 6, 21)
                line(6, 21, 7, 15)
                line(7, 15, 2, 10)
                line(2, 10, 9, 9)
                line(9, 9, 12, 3)
            }
            LibraryGlyph.FOLDER -> {
                line(3, 19, 3, 5)
                line(3, 5, 9, 5)
                line(9, 5, 12, 8)
                line(12, 8, 21, 8)
                line(21, 8, 21, 19)
                line(21, 19, 3, 19)
            }
            LibraryGlyph.GRID -> {
                rectangle(3, 3, 7, 7)
                rectangle(14, 3, 7, 7)
                rectangle(3, 14, 7, 7)
                rectangle(14, 14, 7, 7)
            }
            LibraryGlyph.LIST -> {
                for (row in listOf(5, 12, 19)) {
                    drawCircle(tint, weight / 2, at(4, row))
                    line(8, row, 21, row)
                }
            }
            LibraryGlyph.MORE -> {
                for (row in listOf(5, 12, 19)) {
                    drawCircle(tint, weight * 0.82f, at(12, row))
                }
            }
            LibraryGlyph.SEARCH -> {
                circle(6, 10, 10)
                line(15, 15, 21, 21)
            }
            LibraryGlyph.SETTINGS -> {
                line(3, 6, 21, 6)
                line(3, 12, 21, 12)
                line(3, 18, 21, 18)
                line(8, 3, 8, 9)
                line(15, 9, 15, 15)
                line(10, 15, 10, 21)
            }
            LibraryGlyph.SORT -> {
                line(3, 6, 12, 6)
                line(3, 12, 10, 12)
                line(3, 18, 8, 18)
                line(17, 5, 17, 19)
                line(17, 19, 13, 15)
                line(17, 19, 21, 15)
            }
        }
    }
}
