package com.rcm.player.data

import java.io.File
import java.text.Normalizer

internal interface VideoSource {
    suspend fun read(scope: SourceScope, onBatch: suspend (List<VideoRecord>) -> Unit)
}

internal data class SourceScope(
    val key: String,
    val after: Long? = null,
    val through: Long? = null,
    val safRoot: SafRoot? = null,
    val mount: StorageMount? = null,
    val acceptsFolder: (String, String) -> Boolean = { _, _ -> true },
)

internal data class StorageMount(val volume: String, val directory: File) {
    val sourceKey get() = "files:$volume"
}

internal const val MediaStoreRank = 0
internal const val SafRank = 1
internal const val LocalFilesRank = 2
internal const val ScanBatchSize = 192

internal fun videoFingerprint(name: String, size: Long, date: Long): String? =
    if (name.isNotBlank() && size > 0 && date > 0) {
        "$size:${date / 1000}:${Normalizer.normalize(name, Normalizer.Form.NFC)}"
    } else null

internal fun physicalVideoPath(volume: String, relativePath: String, name: String): String? {
    if (volume.startsWith("document:") || name.isBlank() || '/' in name || name in setOf(".", "..")) return null
    val segments = relativePath.split('/').filter(String::isNotEmpty)
    if (segments.any { it == "." || it == ".." }) return null
    val canonicalVolume = if (volume == "external") "external_primary" else volume
    return (listOf(canonicalVolume) + segments + name).joinToString("/")
}

internal fun pathBelow(path: String, ancestor: String): Boolean =
    ancestor.isEmpty() || path == ancestor || path.startsWith("$ancestor/")

internal val LocalSubtitleExtensions = setOf("srt", "ass", "ssa", "vtt")
