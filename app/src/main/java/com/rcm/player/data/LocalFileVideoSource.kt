package com.rcm.player.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.webkit.MimeTypeMap
import com.rcm.player.data.filter.isVideoCandidate
import java.io.File
import java.nio.file.Files
import java.util.ArrayDeque
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class LocalFileVideoSource(private val context: Context) : VideoSource {
    fun hasAccess(): Boolean = Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    fun mounts(): List<StorageMount> {
        if (Build.VERSION.SDK_INT < 30 || !hasAccess()) return emptyList()
        val storage = context.getSystemService(StorageManager::class.java) ?: return emptyList()
        return storage.storageVolumes.mapNotNull { volume ->
            val directory = volume.directory?.canonicalFile?.takeIf(File::isDirectory) ?: return@mapNotNull null
            if (volume.state !in listOf(Environment.MEDIA_MOUNTED, Environment.MEDIA_MOUNTED_READ_ONLY)) {
                return@mapNotNull null
            }
            val name = if (volume.isPrimary) "external_primary" else volume.uuid?.lowercase(Locale.ROOT)
            name?.let { StorageMount(it, directory) }
        }.distinctBy { it.volume }
    }

    override suspend fun read(scope: SourceScope, onBatch: suspend (List<VideoRecord>) -> Unit) {
        check(hasAccess()) { "All-files access is unavailable" }
        val mount = requireNotNull(scope.mount)
        if (!scope.acceptsFolder(mount.volume, "")) return
        val root = mount.directory
        val pending = ArrayDeque<Folder>()
        pending.add(Folder(root, "", false))
        val visited = HashSet<String>()
        val batch = ArrayList<VideoRecord>(ScanBatchSize)
        val active = currentCoroutineContext()
        while (pending.isNotEmpty()) {
            active.ensureActive()
            val folder = pending.removeLast()
            if (!visited.add(folder.file.path)) continue
            val children = folder.file.listFiles()
            if (children == null && folder.file == root) error("Storage root is unavailable")
            if (children == null) continue
            val hiddenByNomedia = folder.hasNomedia || children.any {
                it.name.equals(".nomedia", ignoreCase = true) && it.isFile && !Files.isSymbolicLink(it.toPath())
            }
            for (child in children) {
                active.ensureActive()
                if (Files.isSymbolicLink(child.toPath())) continue
                val relativePath = if (folder.path.isEmpty()) child.name else "${folder.path}/${child.name}"
                if (child.isDirectory) {
                    if (isPublicPath(relativePath) && scope.acceptsFolder(mount.volume, relativePath)) {
                        pending.add(Folder(child, relativePath, hiddenByNomedia))
                    }
                    continue
                }
                if (!child.isFile || !child.canRead()) continue
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(child.extension.lowercase(Locale.ROOT))
                if (!isVideoCandidate(child.name, mime)) continue
                batch.add(
                    VideoRecord(
                        uri = Uri.fromFile(child).toString(),
                        mediaId = 0,
                        name = child.name,
                        searchName = normalizeSearch(child.name),
                        folderName = folder.path.substringAfterLast('/'),
                        relativePath = folder.path,
                        volume = mount.volume,
                        mimeType = mime.orEmpty(),
                        sizeBytes = child.length().coerceAtLeast(0),
                        modifiedAt = child.lastModified().coerceAtLeast(0),
                        durationMs = 0,
                        width = 0,
                        height = 0,
                        discoveredAt = 0,
                        sourceKey = mount.sourceKey,
                        sourceRank = LocalFilesRank,
                        canonicalPath = physicalVideoPath(mount.volume, folder.path, child.name),
                        hasNomedia = hiddenByNomedia,
                    ),
                )
                if (batch.size == ScanBatchSize) {
                    onBatch(batch)
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) onBatch(batch)
    }

    fun subtitles(uri: Uri): List<Pair<String, Uri>> {
        if (!hasAccess()) return emptyList()
        val file = uri.path?.let(::File) ?: return emptyList()
        return file.parentFile?.listFiles().orEmpty()
            .filter { it.isFile && it.canRead() && !Files.isSymbolicLink(it.toPath()) &&
                it.extension.lowercase(Locale.ROOT) in LocalSubtitleExtensions
            }
            .map { it.name to Uri.fromFile(it) }
    }

    private fun isPublicPath(path: String): Boolean {
        val normalized = path.lowercase(Locale.ROOT)
        return !pathBelow(normalized, "android/data") && !pathBelow(normalized, "android/obb")
    }

    private data class Folder(val file: File, val path: String, val hasNomedia: Boolean)
}
