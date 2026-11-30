package com.rcm.player.data

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.Video.Media
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine

internal data class MediaStoreSnapshot(val version: String, val generation: Long)

internal class MediaStoreVideoSource(private val context: Context) : VideoSource {
    private val resolver = context.contentResolver

    @Suppress("DEPRECATION")
    private val pathColumn = if (Build.VERSION.SDK_INT >= 29) Media.RELATIVE_PATH else Media.DATA

    private val projection = buildList {
        addAll(listOf(Media._ID, Media.DISPLAY_NAME, pathColumn, Media.MIME_TYPE, Media.SIZE))
        addAll(listOf(Media.DATE_MODIFIED, Media.DURATION, Media.WIDTH, Media.HEIGHT))
        if (Build.VERSION.SDK_INT >= 29) add(Media.VOLUME_NAME)
    }.toTypedArray()

    fun volumes(): List<String> = if (Build.VERSION.SDK_INT >= 29) {
        MediaStore.getExternalVolumeNames(context).sorted()
    } else {
        listOf(MediaStore.VOLUME_EXTERNAL)
    }

    fun snapshot(volume: String): MediaStoreSnapshot? = if (Build.VERSION.SDK_INT >= 30) {
        MediaStoreSnapshot(MediaStore.getVersion(context, volume), MediaStore.getGeneration(context, volume))
    } else {
        null
    }

    suspend fun ids(volume: String): Set<Long> {
        val active = currentCoroutineContext()
        return withCursor(Media.getContentUri(volume), arrayOf(Media._ID)) { cursor ->
            buildSet {
                while (cursor.moveToNext()) {
                    active.ensureActive()
                    add(cursor.getLong(0))
                }
            }
        }
    }

    override suspend fun read(
        scope: SourceScope,
        onBatch: suspend (List<VideoRecord>) -> Unit,
    ) {
        val (volume, after, through) = scope
        val active = currentCoroutineContext()
        val changed = after != null && through != null
        val selection = when {
            changed -> "${Media.GENERATION_MODIFIED} > ? AND ${Media.GENERATION_MODIFIED} <= ?"
            through != null -> "${Media.GENERATION_MODIFIED} <= ?"
            else -> null
        }
        val args = when {
            changed -> arrayOf(after.toString(), through.toString())
            through != null -> arrayOf(through.toString())
            else -> null
        }
        val result = query(Media.getContentUri(volume), projection, selection, args)
        result.use { cursor ->
            val reader = RecordReader(cursor, volume)
            val batch = ArrayList<VideoRecord>(ScanBatchSize)
            while (cursor.moveToNext()) {
                active.ensureActive()
                batch.add(reader.read())
                if (batch.size == ScanBatchSize) {
                    onBatch(batch)
                    batch.clear()
                }
            }
            if (batch.isNotEmpty()) onBatch(batch)
        }
    }

    suspend fun find(uri: Uri): VideoRecord? {
        val parts = uri.pathSegments
        if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY ||
            parts.size != 4 || parts[1] != "video" || parts[2] != "media" || parts[3].toLongOrNull() == null
        ) return null
        return withCursor(uri, projection) { cursor ->
            if (cursor.moveToFirst()) RecordReader(cursor, parts[0]).read() else null
        }
    }

    suspend fun folder(item: VideoItem): List<VideoRecord> {
        val active = currentCoroutineContext()
        val relativePath = item.relativePath
        val hasRelativePath = Build.VERSION.SDK_INT >= 29
        val selection = when {
            !hasRelativePath -> null
            relativePath.isEmpty() -> "($pathColumn IS NULL OR $pathColumn = '')"
            else -> "($pathColumn = ? OR $pathColumn = ?)"
        }
        val args = if (hasRelativePath && relativePath.isNotEmpty()) {
            arrayOf("$relativePath/", relativePath)
        } else null
        return withCursor(Media.getContentUri(item.volume), projection, selection, args) { cursor ->
            val reader = RecordReader(cursor, item.volume)
            buildList {
                while (cursor.moveToNext()) {
                    active.ensureActive()
                    val record = reader.read()
                    if (record.relativePath == relativePath) add(record)
                }
            }
        }
    }

    private suspend inline fun <T> withCursor(
        uri: Uri,
        projection: Array<String>,
        selection: String? = null,
        args: Array<String>? = null,
        read: (Cursor) -> T,
    ): T {
        return query(uri, projection, selection, args).use(read)
    }

    private suspend fun query(
        uri: Uri,
        projection: Array<String>,
        selection: String?,
        args: Array<String>?,
    ): Cursor = suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            val cursor = resolver.query(uri, projection, selection, args, null, signal)
                ?: error("MediaStore returned no cursor")
            continuation.resume(cursor) { _, openedCursor, _ -> openedCursor.close() }
        } catch (failure: Exception) {
            continuation.resumeWithException(failure)
        }
    }

    private inner class RecordReader(private val cursor: Cursor, private val fallbackVolume: String) {
        private val id = cursor.getColumnIndexOrThrow(Media._ID)
        private val name = cursor.getColumnIndexOrThrow(Media.DISPLAY_NAME)
        private val path = cursor.getColumnIndexOrThrow(pathColumn)
        private val mime = cursor.getColumnIndexOrThrow(Media.MIME_TYPE)
        private val size = cursor.getColumnIndexOrThrow(Media.SIZE)
        private val date = cursor.getColumnIndexOrThrow(Media.DATE_MODIFIED)
        private val duration = cursor.getColumnIndexOrThrow(Media.DURATION)
        private val width = cursor.getColumnIndexOrThrow(Media.WIDTH)
        private val height = cursor.getColumnIndexOrThrow(Media.HEIGHT)
        private val volume = cursor.getColumnIndex(Media.VOLUME_NAME)

        fun read(): VideoRecord {
            val mediaId = cursor.getLong(id)
            val fileName = cursor.getString(name).orEmpty()
            val location = cursor.getString(path).orEmpty()
            val relativePath = if (Build.VERSION.SDK_INT >= 29) {
                location.trim('/')
            } else {
                location.substringBeforeLast('/', "").trimEnd('/')
            }
            val volumeName = if (volume < 0) fallbackVolume else cursor.getString(volume) ?: fallbackVolume
            val physicalPath = if (Build.VERSION.SDK_INT >= 29) {
                physicalVideoPath(volumeName, relativePath, fileName)
            } else {
                legacyPhysicalPath(location)
            }
            val uri = ContentUris.withAppendedId(Media.getContentUri(volumeName), mediaId)
            return VideoRecord(
                uri = uri.toString(),
                mediaId = mediaId,
                name = fileName,
                searchName = normalizeSearch(fileName),
                folderName = relativePath.substringAfterLast('/'),
                relativePath = relativePath,
                volume = volumeName,
                mimeType = cursor.getString(mime).orEmpty(),
                sizeBytes = cursor.getLong(size).coerceAtLeast(0),
                modifiedAt = cursor.getLong(date).coerceAtLeast(0) * 1_000,
                durationMs = cursor.getLong(duration).coerceAtLeast(0),
                width = cursor.getInt(width).coerceAtLeast(0),
                height = cursor.getInt(height).coerceAtLeast(0),
                discoveredAt = 0,
                sourceKey = volumeName,
                canonicalPath = physicalPath,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun legacyPhysicalPath(location: String): String? {
        val primary = Environment.getExternalStorageDirectory().path.trimEnd('/')
        val path = location.removePrefix("$primary/")
        if (path != location) return "external_primary/$path"
        val parts = location.removePrefix("/storage/").split('/', limit = 2)
        val volume = parts.firstOrNull()?.lowercase(java.util.Locale.ROOT) ?: return null
        return if (location.startsWith("/storage/") && parts.size == 2 && '-' in volume) {
            "$volume/${parts[1]}"
        } else null
    }
}
