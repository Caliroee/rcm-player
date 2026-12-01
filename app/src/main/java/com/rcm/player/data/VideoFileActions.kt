package com.rcm.player.data

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class FileRemoval { TRASH, DELETE }
internal sealed interface FileApproval {
    data object LegacyWrite : FileApproval
    data class SystemDialog(val sender: IntentSender) : FileApproval
}

internal data class VideoFileTarget(
    val record: VideoRecord,
    val uri: Uri,
    val canShare: Boolean,
    val canRename: Boolean,
    val removal: FileRemoval?,
)

internal data class FileTrack(val mime: String, val language: String?)

internal data class VideoFileDetails(
    val item: VideoItem,
    val path: String,
    val bitrate: Int?,
    val frameRate: Float?,
    val estimatedFrameRate: Boolean,
    val tracks: List<FileTrack>,
)

internal fun renamedVideoName(stem: String, original: String): String? {
    val name = stem.trim()
    if (name.isEmpty() || name.all { it == '.' } || name.any { it < ' ' || it in "\\/:*?\"<>|" }) return null
    val dot = original.lastIndexOf('.')
    val extension = if (dot in 1 until original.lastIndex) original.substring(dot) else ""
    return (name + extension).takeIf { it.toByteArray(Charsets.UTF_8).size <= 255 }
}

internal class VideoFileActions(private val context: Context) {
    private val resolver get() = context.contentResolver

    fun target(record: VideoRecord, uri: Uri): VideoFileTarget {
        if (uri.isVideoMediaUri) {
            val removal = if (Build.VERSION.SDK_INT >= 30) FileRemoval.TRASH else FileRemoval.DELETE
            return VideoFileTarget(record, uri, canShare = true, canRename = true, removal)
        }
        if (uri.scheme != "content" || !DocumentsContract.isDocumentUri(context, uri)) {
            return VideoFileTarget(record, uri, canShare = false, canRename = false, removal = null)
        }
        val flags = fileCall {
            resolver.query(uri, arrayOf(Document.COLUMN_FLAGS), null, null, null)?.use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }
        } ?: 0
        val write = context.checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED
        val removal = when {
            !write -> null
            Build.VERSION.SDK_INT >= 37 && flags and Document.FLAG_SUPPORTS_TRASH != 0 -> FileRemoval.TRASH
            flags and Document.FLAG_SUPPORTS_DELETE != 0 -> FileRemoval.DELETE
            else -> null
        }
        return VideoFileTarget(record, uri, canShare = flags != 0 || displayName(uri) != null,
            canRename = write && flags and Document.FLAG_SUPPORTS_RENAME != 0, removal = removal)
    }

    fun share(files: List<VideoFileTarget>): Intent? {
        if (files.isEmpty() || files.any { !it.canShare }) return null
        val uris = ArrayList(files.map(VideoFileTarget::uri))
        val clip = ClipData.newRawUri(null, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        return Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = files.map { it.record.mimeType }.distinct().singleOrNull()?.takeIf { it.startsWith("video/") } ?: "video/*"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.first())
            else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun rename(target: VideoFileTarget, name: String, approve: suspend (FileApproval) -> Boolean): Pair<Uri, String>? =
        withContext(Dispatchers.IO) {
            val uri = target.uri
            if (displayName(uri) != target.record.name) return@withContext null
            val renamed = if (uri.isVideoMediaUri) {
                if (!legacyWrite(approve)) return@withContext null
                if (Build.VERSION.SDK_INT < 29) return@withContext renameLegacy(target, name)
                if (Build.VERSION.SDK_INT >= 30 && !approveSystem(approve) {
                    MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender
                }) return@withContext null
                val updated = recover(approve) {
                    if (displayName(uri) != target.record.name) 0
                    else resolver.update(uri, ContentValues(1).apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name) }, null, null)
                }
                uri.takeIf { updated == 1 }
            } else {
                fileCall { DocumentsContract.renameDocument(resolver, uri, name) }
            } ?: return@withContext null
            renamed to (displayName(renamed) ?: name)
        }

    @Suppress("DEPRECATION")
    private fun renameLegacy(target: VideoFileTarget, name: String): Pair<Uri, String>? = fileCall {
        val oldPath = resolver.query(target.uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: return@fileCall null
        val source = File(oldPath)
        val folder = source.parentFile ?: return@fileCall null
        if (source.name != target.record.name || !Files.isRegularFile(source.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            return@fileCall null
        }
        val destination = File(folder, name)
        Files.move(source.toPath(), destination.toPath())
        val rows = fileCall {
            resolver.update(target.uri, ContentValues(2).apply {
                put(MediaStore.MediaColumns.DATA, destination.path)
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            }, null, null)
        }
        if (rows == 1) target.uri to name else {
            Files.move(destination.toPath(), source.toPath())
            null
        }
    }

    suspend fun remove(
        files: List<VideoFileTarget>,
        mode: FileRemoval,
        approve: suspend (FileApproval) -> Boolean,
    ): Int = withContext(Dispatchers.IO) {
        val media = files.filter { it.uri.isVideoMediaUri && displayName(it.uri) == it.record.name }
        val documents = files.filterNot { it.uri.isVideoMediaUri }
        var completed = 0
        if (mode == FileRemoval.TRASH && Build.VERSION.SDK_INT >= 30) {
            for (batch in media.chunked(2_000)) {
                if (!approveSystem(approve) { MediaStore.createTrashRequest(resolver, batch.map { it.uri }, true).intentSender }) {
                    return@withContext completed
                }
                completed += batch.size
            }
        } else if (media.isNotEmpty() && mode == FileRemoval.DELETE && Build.VERSION.SDK_INT < 30) {
            if (!legacyWrite(approve)) return@withContext completed
            for (item in media) {
                val removed = recover(approve) {
                    if (displayName(item.uri) == item.record.name) resolver.delete(item.uri, null, null) else 0
                } ?: return@withContext completed
                if (removed == 1) completed++
            }
        }
        for (item in documents) {
            if (displayName(item.uri) != item.record.name) continue
            val changed = fileCall {
                when (mode) {
                    FileRemoval.TRASH -> Build.VERSION.SDK_INT >= 37 && DocumentsContract.trashDocument(resolver, item.uri) != null
                    FileRemoval.DELETE -> DocumentsContract.deleteDocument(resolver, item.uri)
                }
            }
            if (changed == true) completed++
        }
        completed
    }

    suspend fun details(record: VideoRecord): VideoFileDetails = withContext(Dispatchers.IO) {
        val uri = Uri.parse(record.uri)
        var frameRate: Float? = null
        var estimatedFrameRate = false
        val tracks = fileCall {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                (0 until extractor.trackCount).mapNotNull { index ->
                    val format = extractor.getTrackFormat(index)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: return@mapNotNull null
                    if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        frameRate = fileCall { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                            ?: fileCall { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                    }
                    FileTrack(mime, format.getString(MediaFormat.KEY_LANGUAGE))
                }
            } finally { extractor.release() }
        }.orEmpty()
        val bitrate = fileCall {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (frameRate == null) {
                    frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                }
                if (frameRate == null && Build.VERSION.SDK_INT >= 28 && record.durationMs > 0) {
                    val frames = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull()
                    if (frames != null && frames > 0) {
                        frameRate = (frames * 1000.0 / record.durationMs).toFloat()
                        estimatedFrameRate = true
                    }
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            } finally { retriever.release() }
        }
        val path = record.canonicalPath ?: listOf(record.folderName, record.name).filter(String::isNotBlank).joinToString("/")
        VideoFileDetails(record.item(null), path, bitrate?.takeIf { it > 0 },
            frameRate?.takeIf { it > 0 && it.isFinite() }, estimatedFrameRate, tracks)
    }

    private fun displayName(uri: Uri) = fileCall {
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    private suspend fun legacyWrite(approve: suspend (FileApproval) -> Boolean): Boolean =
        Build.VERSION.SDK_INT >= 29 || context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED || approve(FileApproval.LegacyWrite)

    private suspend fun approveSystem(approve: suspend (FileApproval) -> Boolean, sender: () -> IntentSender): Boolean =
        fileCall(sender)?.let { approve(FileApproval.SystemDialog(it)) } ?: false

    private suspend fun recover(approve: suspend (FileApproval) -> Boolean, change: () -> Int): Int? = try {
        change()
    } catch (blocked: SecurityException) {
        if (Build.VERSION.SDK_INT == 29 && blocked is RecoverableSecurityException &&
            approve(FileApproval.SystemDialog(blocked.userAction.actionIntent.intentSender))) fileCall(change) else null
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        null
    }
}

private val Uri.isVideoMediaUri: Boolean get() {
    val parts = pathSegments
    return scheme == "content" && authority == MediaStore.AUTHORITY && parts.size == 4 &&
        parts[1] == "video" && parts[2] == "media" && parts[3].toLongOrNull() != null
}

private inline fun <T> fileCall(action: () -> T): T? = try {
    action()
} catch (cancel: CancellationException) {
    throw cancel
} catch (_: Exception) {
    null
}
