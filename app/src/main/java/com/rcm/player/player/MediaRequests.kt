package com.rcm.player.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.File
import java.util.Locale

internal data class PlaybackQueue(val items: List<MediaItem>, val startIndex: Int, val startPositionMs: Long)

internal data class ExternalSubtitle(val uri: Uri, val mime: String, val language: String? = null) {
    fun toPreference() = "${PlaybackService.ExternalPrefix}$mime:${Uri.encode(uri.toString())}"

    fun configuration(manual: Boolean = false): MediaItem.SubtitleConfiguration {
        val builder = MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(mime).setLanguage(language)
        if (manual) builder.setId(PlaybackService.ManualSubtitleTrack)
        return builder.build()
    }

    companion object {
        fun fromPreference(key: String?): ExternalSubtitle? {
            if (key?.startsWith(PlaybackService.ExternalPrefix) != true) return null
            val parts = key.removePrefix(PlaybackService.ExternalPrefix).split(':', limit = 2)
            val mime = parts.firstOrNull()?.takeIf { it in SubtitleMimeTypes.values } ?: return null
            val uri = parts.getOrNull(1)?.let { Uri.parse(Uri.decode(it)) } ?: return null
            return ExternalSubtitle(uri, mime)
        }
    }
}

internal fun localPlaybackUri(uri: Uri): Uri? {
    if (uri.scheme == "content") return uri.takeIf { !it.authority.isNullOrBlank() }
    if (uri.scheme != "file" || !uri.authority.isNullOrEmpty()) return null
    val path = uri.path ?: return null
    val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
    val canonical = file.path
    if (!canonical.startsWith("/storage/") && !canonical.startsWith("/mnt/media_rw/")) return null
    if (PrivateStoragePath.containsMatchIn(canonical)) return null
    return Uri.fromFile(file)
}

internal fun Context.readablePlaybackUri(uri: Uri): Boolean {
    val localUri = localPlaybackUri(uri) ?: return false
    if (localUri.scheme == "file") return localUri.path?.let { File(it).isFile && File(it).canRead() } == true
    return runCatching {
        contentResolver.openAssetFileDescriptor(localUri, "r")?.use { true } ?: false
    }.getOrDefault(false)
}

internal fun Context.displayName(uri: Uri): String? {
    if (uri.scheme == "file") return uri.lastPathSegment
    return runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }
}

internal fun Context.readSubtitle(uri: Uri): ExternalSubtitle? {
    val localUri = localPlaybackUri(uri) ?: return null
    val name = displayName(localUri) ?: return null
    val mime = subtitleMime(name) ?: return null
    return ExternalSubtitle(localUri, mime).takeIf { readablePlaybackUri(localUri) }
}

internal fun Context.findAdjacentSubtitles(
    uri: Uri,
    catalogCandidates: List<Pair<String, Uri>>,
): Map<String, List<ExternalSubtitle>> {
    val sources = if (uri.scheme == "file") catalogCandidates + fileSubtitleCandidates(uri) else catalogCandidates
    val map = mutableMapOf<String, MutableList<ExternalSubtitle>>()
    for ((name, candidate) in sources.distinctBy { it.second }) {
        val mime = subtitleMime(name) ?: continue
        if (!readablePlaybackUri(candidate)) continue
        val basename = name.substringBeforeLast('.')
        map.getOrPut(basename.lowercase(Locale.ROOT)) { mutableListOf() }.add(ExternalSubtitle(candidate, mime))
        val language = basename.substringAfterLast('.', "").takeIf { LanguageTag.matches(it) } ?: continue
        val withoutLanguage = basename.substringBeforeLast('.').lowercase(Locale.ROOT)
        map.getOrPut(withoutLanguage) { mutableListOf() }.add(ExternalSubtitle(candidate, mime, language))
    }
    return map
}

internal fun mediaItem(uri: Uri, id: String, title: String?, subtitles: List<MediaItem.SubtitleConfiguration>): MediaItem =
    MediaItem.Builder()
        .setUri(uri)
        .setMediaId(id)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
        .setSubtitleConfigurations(subtitles)
        .build()

internal fun Map<String, List<ExternalSubtitle>>.forVideo(name: String?) =
    name?.let { get(it.substringBeforeLast('.').lowercase(Locale.ROOT)) }.orEmpty()

private fun fileSubtitleCandidates(uri: Uri): List<Pair<String, Uri>> =
    uri.path?.let { File(it).parentFile }?.listFiles().orEmpty()
        .filter { it.isFile && subtitleMime(it.name) != null }
        .map { it.name to Uri.fromFile(it) }

private fun subtitleMime(name: String) = SubtitleMimeTypes[name.substringAfterLast('.', "").lowercase(Locale.ROOT)]

private val PrivateStoragePath = Regex("/Android/(?:data|obb)(?:/|$)", RegexOption.IGNORE_CASE)
private val LanguageTag = Regex("[a-zA-Z]{2,3}(?:-[a-zA-Z0-9]{2,8})*")
private val SubtitleMimeTypes = mapOf(
    "srt" to "application/x-subrip",
    "ass" to "text/x-ssa",
    "ssa" to "text/x-ssa",
    "vtt" to "text/vtt",
)
