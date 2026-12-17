package com.rcm.player.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rcm.player.data.filter.FilterReason
import java.text.Normalizer
import java.util.Locale

enum class MediaAccess { NONE, PARTIAL, FULL }

enum class VideoSort { NAME, DATE, DURATION, SIZE }

data class ScanState(
    val running: Boolean = false,
    val processed: Int = 0,
    val failed: Boolean = false,
)

data class VideoFolder(
    val volume: String,
    val relativePath: String,
    val name: String,
    val count: Int,
    val coverUri: String? = null,
    val modifiedAt: Long = 0,
) {
    val key: String get() = "$volume:$relativePath"
}

data class MonitoredFolder(
    val folder: VideoFolder,
    val enabled: Boolean,
    val recursive: Boolean,
    val excluded: Boolean,
    val treeUri: String?,
    val available: Boolean,
)

data class FilteredVideo(val video: VideoItem, val reasons: List<FilterReason>)

data class VideoItem(
    val uri: String,
    val name: String,
    val folderName: String,
    val relativePath: String,
    val volume: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val positionMs: Long,
    val lastPlayedAt: Long,
    val discoveredAt: Long,
    val hidden: Boolean = false,
    val filterReasons: String = "",
    val isFavorite: Boolean = false,
)

@Entity(tableName = "video_playback")
data class PlaybackState(
    @PrimaryKey val uri: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
    val audioTrackId: String?,
    val subtitleTrackId: String?,
    val aspectRatio: String?,
)

private val combiningMarks = Regex("\\p{M}+")

internal fun normalizeSearch(text: String): String = Normalizer
    .normalize(text, Normalizer.Form.NFD)
    .replace(combiningMarks, "")
    .lowercase(Locale.ROOT)
