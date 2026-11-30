package com.rcm.player.data

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.rcm.player.data.filter.isVideoCandidate
import java.util.ArrayDeque
import java.util.Locale
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine

internal class DocumentTreeVideoSource(context: Context) : VideoSource {
    private val resolver = context.contentResolver

    fun activePermissions(): Set<String> = resolver.persistedUriPermissions
        .filter { it.isReadPermission }.mapTo(mutableSetOf()) { it.uri.toString() }

    suspend fun describe(uri: Uri): SafRoot? {
        if (uri.scheme != "content" || uri.authority.isNullOrBlank() || !DocumentsContract.isTreeUri(uri)) return null
        val id = DocumentsContract.getTreeDocumentId(uri)
        val document = DocumentsContract.buildDocumentUriUsingTree(uri, id)
        return query(document, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)).use { cursor ->
            if (!cursor.moveToFirst() || cursor.getString(1) != Document.MIME_TYPE_DIR) return@use null
            val name = cursor.getString(0)?.takeIf(::validName)
            val (volume, path) = physicalDocument(uri, id) ?: ("document:$uri" to name.orEmpty())
            SafRoot(
                treeUri = uri.toString(),
                name = name ?: path.substringAfterLast('/').ifBlank { id },
                volume = volume,
                relativePath = path,
            )
        }
    }

    fun childrenUri(root: SafRoot): Uri {
        val tree = Uri.parse(root.treeUri)
        return DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    }

    override suspend fun read(scope: SourceScope, onBatch: suspend (List<VideoRecord>) -> Unit) {
        val root = requireNotNull(scope.safRoot)
        if (!scope.acceptsFolder(root.volume, root.relativePath)) return
        val tree = Uri.parse(root.treeUri)
        val pending = ArrayDeque<Folder>()
        pending.add(Folder(DocumentsContract.getTreeDocumentId(tree), root.relativePath, root.name, false))
        val visited = HashSet<String>()
        val batch = ArrayList<VideoRecord>(ScanBatchSize)
        val active = currentCoroutineContext()
        while (pending.isNotEmpty()) {
            active.ensureActive()
            val folder = pending.removeLast()
            if (!visited.add(folder.id)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder.id)
            query(children, Projection).use { cursor ->
                val hiddenByNomedia = folder.hasNomedia || cursor.containsNomedia()
                cursor.moveToPosition(-1)
                while (cursor.moveToNext()) {
                    active.ensureActive()
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1)?.takeIf(::validName) ?: continue
                    val mime = cursor.getString(2)
                    if (mime == Document.MIME_TYPE_DIR) {
                        val childPath = childPath(folder.path, name)
                        if (scope.acceptsFolder(root.volume, childPath)) {
                            pending.add(Folder(id, childPath, name, hiddenByNomedia))
                        }
                        continue
                    }
                    val virtual = cursor.getInt(5) and Document.FLAG_VIRTUAL_DOCUMENT != 0
                    if (virtual || !isVideoCandidate(name, mime)) continue
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    val physical = physicalDocument(docUri, id)?.let { (volume, path) ->
                        physicalVideoPath(volume, path.substringBeforeLast('/', ""), path.substringAfterLast('/'))
                    }
                    batch.add(
                        VideoRecord(
                            uri = docUri.toString(),
                            mediaId = 0,
                            name = name,
                            searchName = normalizeSearch(name),
                            folderName = folder.name,
                            relativePath = folder.path,
                            volume = root.volume,
                            mimeType = mime.orEmpty(),
                            sizeBytes = cursor.getLong(3).coerceAtLeast(0),
                            modifiedAt = cursor.getLong(4).coerceAtLeast(0),
                            durationMs = 0,
                            width = 0,
                            height = 0,
                            discoveredAt = 0,
                            sourceKey = root.treeUri,
                            sourceRank = SafRank,
                            canonicalPath = physical,
                            parentUri = DocumentsContract.buildDocumentUriUsingTree(tree, folder.id).toString(),
                            hasNomedia = hiddenByNomedia,
                        ),
                    )
                    if (batch.size == ScanBatchSize) {
                        onBatch(batch)
                        batch.clear()
                    }
                }
            }
        }
        if (batch.isNotEmpty()) onBatch(batch)
    }

    suspend fun subtitles(parent: Uri): List<Pair<String, Uri>> {
        val id = DocumentsContract.getDocumentId(parent)
        val active = currentCoroutineContext()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(parent, id)
        return query(children, Projection).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    active.ensureActive()
                    val name = cursor.getString(1)?.takeIf(::validName) ?: continue
                    val child = cursor.getString(0) ?: continue
                    if (cursor.getString(2) != Document.MIME_TYPE_DIR &&
                        cursor.getInt(5) and Document.FLAG_VIRTUAL_DOCUMENT == 0 &&
                        name.substringAfterLast('.', "").lowercase(Locale.ROOT) in LocalSubtitleExtensions
                    ) add(name to DocumentsContract.buildDocumentUriUsingTree(parent, child))
                }
            }
        }
    }

    private suspend fun Cursor.containsNomedia(): Boolean {
        val active = currentCoroutineContext()
        while (moveToNext()) {
            active.ensureActive()
            if (getString(1).equals(".nomedia", ignoreCase = true) && getString(2) != Document.MIME_TYPE_DIR) return true
        }
        return false
    }

    private suspend fun query(uri: Uri, projection: Array<String>): Cursor =
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                val cursor = resolver.query(uri, projection, null, null, null, signal)
                    ?: error("Document provider returned no cursor")
                continuation.resume(cursor) { _, opened, _ -> opened.close() }
            } catch (failure: Exception) {
                continuation.resumeWithException(failure)
            }
        }

    private data class Folder(val id: String, val path: String, val name: String, val hasNomedia: Boolean)

    private companion object {
        val Projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS,
        )

        fun physicalDocument(uri: Uri, id: String): Pair<String, String>? {
            if (uri.authority != "com.android.externalstorage.documents" || ':' !in id) return null
            val mount = id.substringBefore(':').lowercase(Locale.ROOT)
            if (mount != "primary" && !VolumeUuid.matches(mount)) return null
            val path = id.substringAfter(':').trim('/')
            if (path.isNotEmpty() && path.split('/').any { !validName(it) }) return null
            return (if (mount == "primary") "external_primary" else mount) to path
        }

        val VolumeUuid = Regex("[0-9a-f]{4}-[0-9a-f]{4}|[0-9a-f]{8}(?:-[0-9a-f]+)+")

        fun validName(name: String) = name.isNotBlank() && name != "." && name != ".." && '/' !in name

        fun childPath(parent: String, name: String) = if (parent.isEmpty()) name else "$parent/$name"
    }
}
