package com.rcm.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import com.rcm.player.performance.BytesPerMb
import com.rcm.player.performance.PerformanceController
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal class VideoThumbnailCache(
    private val context: Context,
    private val performance: PerformanceController,
    scope: CoroutineScope,
) {
    private val memory = object : LruCache<String, Bitmap>(performance.state.value.memoryCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val directory by lazy { File(context.cacheDir, "video-thumbnails") }
    private val diskLock = Any()
    private val cacheGeneration = AtomicLong()
    private var diskUsage: Long? = null

    init {
        scope.launch(Dispatchers.IO) {
            performance.state.map { it.memoryCacheBytes to it.diskCacheLimitMb }.distinctUntilChanged()
                .collect { (memoryBytes, diskMb) ->
                    synchronized(diskLock) {
                        memory.resize(memoryBytes)
                        attempt { prune(diskMb * BytesPerMb) }
                    }
                }
        }
    }

    suspend fun clear(): Boolean = withContext(Dispatchers.IO) {
        synchronized(diskLock) {
            cacheGeneration.incrementAndGet()
            memory.evictAll()
            diskUsage = null
            val files = directory.listFiles { file -> file.extension in setOf("jpg", "tmp") }
            if (files == null) return@synchronized !directory.exists()
            var cleared = true
            for (file in files) {
                if (!file.delete() && file.exists()) cleared = false
            }
            cleared
        }
    }

    suspend fun load(item: VideoRecord, featured: Boolean): Bitmap? = withContext(performance.thumbnailDispatcher()) {
        val policy = performance.state.value
        val thumbnailSize = policy.thumbnailSizePx * if (featured && !policy.reduceAnimations) 2 else 1
        val generation = cacheGeneration.get()
        val key = imageKey(item, thumbnailSize)
        memory.get(key)?.let { return@withContext it }
        val disk = File(directory, "$key.jpg")
        if (disk.isFile) {
            BitmapFactory.decodeFile(disk.path)?.let {
                publish(generation, key, it) {
                    val now = System.currentTimeMillis()
                    if (now - disk.lastModified() >= AccessTimeIntervalMs) disk.setLastModified(now)
                }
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
            val bitmap = native ?: if (continuation.isActive) fallback(uri, item, thumbnailSize) else null
            if (!continuation.isActive) return@suspendCancellableCoroutine
            if (bitmap != null) {
                publish(generation, key, bitmap) { store(disk, bitmap) }
            }
            continuation.resume(bitmap)
        }
    }

    private fun fallback(uri: Uri, item: VideoRecord, thumbnailSize: Int): Bitmap? = attempt {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file") {
                retriever.setDataSource(requireNotNull(uri.path))
            } else {
                retriever.setDataSource(context, uri)
            }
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

    private fun imageKey(item: VideoRecord, thumbnailSize: Int): String {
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

    private fun publish(generation: Long, key: String, bitmap: Bitmap, disk: () -> Unit) {
        synchronized(diskLock) {
            if (generation != cacheGeneration.get()) return
            memory.put(key, bitmap)
            attempt(disk)
        }
    }

    private fun store(destination: File, bitmap: Bitmap) {
        if (!directory.mkdirs() && !directory.isDirectory) return
        val usage = diskUsage ?: thumbnails().sumOf(File::length)
        val priorLength = destination.length()
        val temporary = File.createTempFile("thumbnail-", ".tmp", directory)
        try {
            val encoded = temporary.outputStream().buffered().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 84, it) }
            if (!encoded || !temporary.renameTo(destination)) return
            diskUsage = usage + destination.length() - priorLength
            prune(performance.state.value.diskCacheLimitMb * BytesPerMb)
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun prune(limit: Long) {
        var usage = diskUsage ?: thumbnails().sumOf(File::length)
        if (usage > limit) {
            for (file in thumbnails().sortedBy(File::lastModified)) {
                if (usage <= limit) break
                val length = file.length()
                if (file.delete()) usage -= length
            }
        }
        diskUsage = usage
    }

    private fun thumbnails(): Array<out File> = directory.listFiles { file -> file.extension == "jpg" }.orEmpty()

    private inline fun <T> attempt(action: () -> T): T? = try {
        action()
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    private companion object {
        const val HEX = "0123456789abcdef"
        const val AccessTimeIntervalMs = 30 * 60 * 1_000L
    }
}
