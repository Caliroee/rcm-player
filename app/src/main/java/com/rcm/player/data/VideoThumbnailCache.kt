package com.rcm.player.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal class VideoThumbnailCache(private val context: Context) {
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val lowRam = activityManager?.isLowRamDevice == true
    private val memoryLimit = ((activityManager?.memoryClass ?: 64) * 1_048_576L / 32)
        .coerceIn(1_048_576, 12_582_912).toInt()
    private val memory = object : LruCache<String, Bitmap>(memoryLimit) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val directory = File(context.cacheDir, "video-thumbnails")
    private val diskLock = Any()
    private val diskLimit = if (lowRam) 16_777_216L else 50_331_648L
    private var diskUsage: Long? = null
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(if (lowRam) 1 else 2)
    private val thumbnailSize = if (lowRam) 192 else 256

    suspend fun load(item: VideoItem): Bitmap? = withContext(decodeDispatcher) {
        val key = imageKey(item)
        memory.get(key)?.let { return@withContext it }
        val disk = File(directory, "$key.jpg")
        if (disk.isFile) {
            BitmapFactory.decodeFile(disk.path)?.let {
                memory.put(key, it)
                return@withContext it
            }
        }
        suspendCancellableCoroutine<Bitmap?> { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            val uri = Uri.parse(item.uri)
            val native = if (Build.VERSION.SDK_INT >= 29) {
                val size = Size(thumbnailSize, thumbnailSize)
                attempt { context.contentResolver.loadThumbnail(uri, size, signal) }
            } else null
            val bitmap = native ?: if (continuation.isActive) fallback(uri, item) else null
            if (!continuation.isActive) return@suspendCancellableCoroutine
            if (bitmap != null) {
                memory.put(key, bitmap)
                attempt { store(disk, bitmap) }
            }
            continuation.resume(bitmap)
        }
    }

    private fun fallback(uri: Uri, item: VideoItem): Bitmap? = attempt {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            if (Build.VERSION.SDK_INT >= 27) {
                retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, thumbnailSize, thumbnailSize)
            } else {
                val pixels = item.width.toLong() * item.height
                if (pixels in 1..2_100_000) {
                    retriever.getFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { frame ->
                        val ratio = minOf(1f, thumbnailSize.toFloat() / maxOf(frame.width, frame.height))
                        val width = (frame.width * ratio).toInt().coerceAtLeast(1)
                        val height = (frame.height * ratio).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(frame, width, height, true).also { scaled ->
                            if (scaled !== frame) frame.recycle()
                        }
                    }
                } else null
            }
        } finally {
            retriever.release()
        }
    }

    private fun imageKey(item: VideoItem): String {
        val source = "1|$thumbnailSize|${item.uri}|${item.modifiedAt}|${item.sizeBytes}"
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xff
                append(HEX[value shr 4])
                append(HEX[value and 0x0f])
            }
        }
    }

    private fun store(destination: File, bitmap: Bitmap) {
        synchronized(diskLock) {
            if (!directory.mkdirs() && !directory.isDirectory) return
            val files = { directory.listFiles { entry -> entry.extension == "jpg" }.orEmpty() }
            val usage = diskUsage ?: files().sumOf(File::length)
            val priorLength = destination.length()
            val temporary = File.createTempFile("thumbnail-", ".tmp", directory)
            try {
                val encoded = temporary.outputStream().buffered().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 84, it) }
                if (!encoded || !temporary.renameTo(destination)) return
                var currentSize = usage + destination.length() - priorLength
                if (currentSize > diskLimit) {
                    for (file in files().sortedBy(File::lastModified)) {
                        if (currentSize <= diskLimit) break
                        val length = file.length()
                        if (file.delete()) currentSize -= length
                    }
                }
                diskUsage = currentSize
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        }
    }

    private inline fun <T> attempt(action: () -> T): T? = try {
        action()
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    private companion object {
        const val HEX = "0123456789abcdef"
    }
}
