package com.rcm.player.data

import android.app.ActivityManager
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.PowerManager
import com.rcm.player.data.filter.VideoTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class VideoMetadataReader(private val context: Context) {
    private val probeDispatcher = Dispatchers.IO.limitedParallelism(
        if (context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true) 1 else 2,
    )
    private val economyDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    suspend fun read(record: VideoRecord): VideoMetadataCache =
        withContext(if (powerManager?.isPowerSaveMode == true) economyDispatcher else probeDispatcher) {
            val retriever = MediaMetadataRetriever()
            var duration = 0L
            var width = 0
            var height = 0
            var track = VideoTrack.UNCONFIRMED
            try {
                val uri = Uri.parse(record.uri)
                if (uri.scheme == "file") {
                    retriever.setDataSource(requireNotNull(uri.path))
                } else {
                    retriever.setDataSource(context, uri)
                }
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                track = when {
                    width > 0 && height > 0 || hasVideo.equals("yes", ignoreCase = true) -> VideoTrack.PRESENT
                    hasAudio.equals("yes", ignoreCase = true) -> VideoTrack.ABSENT
                    else -> VideoTrack.UNCONFIRMED
                }
            } catch (_: RuntimeException) {
                // A inspeção fica inconclusiva quando o contêiner ou a leitura falha.
            } finally {
                runCatching { retriever.release() }
            }
            VideoMetadataCache(
                record.uri, record.sizeBytes, record.modifiedAt, ReaderVersion,
                duration.coerceAtLeast(0), width.coerceAtLeast(0), height.coerceAtLeast(0), track.name,
            )
        }

    companion object {
        const val ReaderVersion = 1
    }
}
