package com.rcm.player.data.filter

import java.util.Locale

enum class FilterProfile { STANDARD, STRICT, SHOW_ALL, CUSTOM }

enum class ItemOverride { DEFAULT, ALWAYS_SHOW, ALWAYS_HIDE }

enum class VideoTrack { UNKNOWN, PRESENT, ABSENT, UNCONFIRMED }

enum class FilterStatus { VISIBLE, FILTERED, NEEDS_METADATA, IGNORED }

enum class FilterReason {
    STATUS_SOURCE_DISABLED,
    MANUALLY_HIDDEN,
    NOMEDIA_ANCESTOR,
    DOT_NAME,
    TYPE_UNRECOGNIZED,
    NO_VIDEO_TRACK,
    VIDEO_TRACK_UNCONFIRMED,
    CUSTOM_EXCLUSION,
    TRASH_OR_PENDING_PATH,
    CACHE_OR_TEMP_PATH,
    OEM_THEME_OR_WALLPAPER,
    MESSENGER_ANIMATION,
    APP_OR_GAME_ASSET,
    MOTION_PHOTO_CLIP,
    BELOW_MIN_DURATION,
    BELOW_MIN_SIZE,
    BELOW_MIN_RESOLUTION,
}

data class FilterThresholds(
    val minimumDurationMs: Long,
    val minimumSizeBytes: Long,
    val minimumResolutionPx: Int,
)

data class FilterConfig(
    val profile: FilterProfile = FilterProfile.STANDARD,
    val minimumDurationMs: Long = 3_000L,
    val minimumSizeBytes: Long = 200_000L,
    val minimumResolutionPx: Int = 0,
    val excludedFolders: List<String> = emptyList(),
    val excludedGlobs: List<String> = emptyList(),
    val showHidden: Boolean = false,
    val includeStatuses: Boolean = false,
) {
    val thresholds: FilterThresholds
        get() = when (profile) {
            FilterProfile.STANDARD -> FilterThresholds(3_000L, 200_000L, 0)
            FilterProfile.STRICT -> FilterThresholds(10_000L, 1_000_000L, 480)
            FilterProfile.SHOW_ALL -> FilterThresholds(0, 0, 0)
            FilterProfile.CUSTOM -> FilterThresholds(
                minimumDurationMs.coerceAtLeast(0),
                minimumSizeBytes.coerceAtLeast(0),
                minimumResolutionPx.coerceAtLeast(0),
            )
        }
}

data class FilterInput(
    val displayName: String,
    val relativePath: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val hasNomediaAncestor: Boolean = false,
    val override: ItemOverride = ItemOverride.DEFAULT,
    val videoTrack: VideoTrack = VideoTrack.UNKNOWN,
    val accessible: Boolean = true,
    val inScope: Boolean = true,
    val pending: Boolean = false,
    val trashed: Boolean = false,
    val metadataInspected: Boolean = false,
)

data class FilterDecision(
    val status: FilterStatus,
    val reasons: List<FilterReason>,
    val isHidden: Boolean,
    val canRevealInFilteredList: Boolean,
) {
    val primaryReason: FilterReason? get() = reasons.firstOrNull()
}

private val videoExtensions = setOf(
    "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3g2", "ts", "m2ts", "mts",
    "mpg", "mpeg", "flv", "wmv", "ogv",
)
private val uncertainExtensions = setOf("mov", "avi", "3g2", "m2ts", "mts", "flv", "wmv", "ogv")
private val cacheFolders = setOf(".thumbnails", ".cache", "cache", "temp", "tmp")
private val oemResources = mapOf(
    "miui" to setOf("theme", "themes", "wallpaper", "wallpapers"),
    "huawei" to setOf("themes", "wallpaper", "wallpapers"),
    "samsung" to setOf("themes", "wallpaper", "wallpapers"),
)
private val stickerFolders = setOf("stickers", "telegram stickers")
private val assetFolders = setOf("assets", "resources")
private val screenRecordingFolders = setOf(
    "screenrecord", "screenrecords", "screenrecorder", "screen recording",
    "screen recordings", "screen recorder", "gravações de tela", "gravacoes de tela",
)
private val screenRecordingName = Regex(
    "^(screen[ _.-]?(record|recording|recorder)|grava[çc][ãa]o[ _.-]de[ _.-]tela)([ _.-]|[0-9]|$)",
)
private val motionPhotoFolders = setOf("live photo", "live photos", "motion photo", "motion photos")
private val motionPhotoName = Regex("(^|[ _.-])(live|motion)[ _.-]?photo([ _.-]|$)")
private val whatsappFolders = setOf("whatsapp", "whatsapp business", "com.whatsapp", "com.whatsapp.w4b")

fun isVideoCandidate(displayName: String, mimeType: String?): Boolean =
    displayName.videoExtension() in videoExtensions ||
        mimeType?.trim()?.let { it.startsWith("video/", ignoreCase = true) && it.length > 6 } == true

fun hasUncertainPlaybackSupport(displayName: String): Boolean =
    displayName.videoExtension() in uncertainExtensions

class FilterPipeline(private val config: FilterConfig) {
    private val thresholds = config.thresholds
    private val excludedFolderPrefixes = if (config.profile == FilterProfile.CUSTOM) {
        config.excludedFolders.mapNotNull { folder ->
            folder.trim().trim('/').lowercase(Locale.ROOT).takeIf(String::isNotEmpty)?.plus("/")
        }.distinct()
    } else {
        emptyList()
    }
    private val excludedGlobs = if (config.profile == FilterProfile.CUSTOM) {
        config.excludedGlobs.map { it.trim().trim('/').lowercase(Locale.ROOT) }
            .filter(String::isNotEmpty)
            .distinct()
            .map(::PathGlob)
    } else {
        emptyList()
    }

    fun evaluate(input: FilterInput): FilterDecision {
        if (!input.accessible || !input.inScope || input.pending || input.trashed) {
            return FilterDecision(FilterStatus.IGNORED, emptyList(), false, false)
        }

        val name = input.displayName.lowercase(Locale.ROOT)
        val folderOrPath = input.relativePath.trim('/').lowercase(Locale.ROOT)
        val filePath = when {
            folderOrPath.isEmpty() -> name
            folderOrPath.substringAfterLast('/') == name -> folderOrPath
            else -> "$folderOrPath/$name"
        }
        val segments = filePath.split('/')
        val folders = segments.subList(0, segments.lastIndex)
        val statusFolderIndex = folders.indexOfFirst { it == ".statuses" }.takeIf { index ->
            index > 0 && folders.subList(0, index).any { it in whatsappFolders }
        } ?: -1
        val isStatus = statusFolderIndex >= 0 ||
            folders.containsPair("telegram", "telegram stories")
        val statusDisabled = isStatus && !config.includeStatuses
        val manualHidden = input.override == ItemOverride.ALWAYS_HIDE
        val dotHidden = segments.indices.any { index ->
            segments[index].startsWith('.') && index != statusFolderIndex
        }
        val hidden = manualHidden || input.hasNomediaAncestor || dotHidden

        val isCandidate = isVideoCandidate(name, input.mimeType)
        val smallerSide = minOf(input.width ?: 0, input.height ?: 0).takeIf { it > 0 }
        val trackConfirmed = smallerSide != null || input.videoTrack == VideoTrack.PRESENT
        val inspected = input.metadataInspected || input.videoTrack != VideoTrack.UNKNOWN
        val duration = input.durationMs?.takeIf { it >= 0 }
        val size = input.sizeBytes?.takeIf { it >= 0 }
        val relevanceEnabled = config.profile != FilterProfile.SHOW_ALL &&
            input.override != ItemOverride.ALWAYS_SHOW

        val reasons = buildList {
            if (statusDisabled) add(FilterReason.STATUS_SOURCE_DISABLED)
            if (hidden && !config.showHidden) {
                if (manualHidden) add(FilterReason.MANUALLY_HIDDEN)
                if (input.hasNomediaAncestor) add(FilterReason.NOMEDIA_ANCESTOR)
                if (dotHidden) add(FilterReason.DOT_NAME)
            }
            when {
                !isCandidate -> add(FilterReason.TYPE_UNRECOGNIZED)
                input.videoTrack == VideoTrack.ABSENT -> add(FilterReason.NO_VIDEO_TRACK)
                inspected && !trackConfirmed -> add(FilterReason.VIDEO_TRACK_UNCONFIRMED)
            }
            if (relevanceEnabled && isCandidate) {
                addAll(relevanceReasons(filePath, segments, folders, name, size, duration, smallerSide))
            }
        }
        val status = when {
            reasons.isNotEmpty() -> FilterStatus.FILTERED
            !inspected && (!trackConfirmed || duration == null || smallerSide == null) -> FilterStatus.NEEDS_METADATA
            else -> FilterStatus.VISIBLE
        }
        return FilterDecision(status, reasons, hidden, !statusDisabled && (!hidden || config.showHidden))
    }

    private fun relevanceReasons(
        filePath: String,
        segments: List<String>,
        folders: List<String>,
        name: String,
        size: Long?,
        duration: Long?,
        smallerSide: Int?,
    ): List<FilterReason> = buildList {
        if (excludedFolderPrefixes.any(filePath::startsWith) || excludedGlobs.any { it.matches(segments) }) {
            add(FilterReason.CUSTOM_EXCLUSION)
        }
        if (segments.any { it.startsWith(".trash") || it == "lost.dir" } || name.startsWith(".pending-")) {
            add(FilterReason.TRASH_OR_PENDING_PATH)
        }
        if (folders.any { it in cacheFolders }) add(FilterReason.CACHE_OR_TEMP_PATH)
        if ((0 until folders.lastIndex).any { folders[it + 1] in oemResources[folders[it]].orEmpty() }) {
            add(FilterReason.OEM_THEME_OR_WALLPAPER)
        }
        val screenRecording = folders.any { it in screenRecordingFolders } ||
            screenRecordingName.containsMatchIn(name.substringBeforeLast('.'))
        if (!screenRecording) {
            if ("whatsapp animated gifs" in folders ||
                (name.endsWith(".webm") && isTelegramStickerFolder(folders))
            ) {
                add(FilterReason.MESSENGER_ANIMATION)
            }
            if (isAppOrGameAsset(folders)) add(FilterReason.APP_OR_GAME_ASSET)
            if (duration != null && duration < 3_000L &&
                (folders.any { it in motionPhotoFolders } ||
                    motionPhotoName.containsMatchIn(name.substringBeforeLast('.')))
            ) {
                add(FilterReason.MOTION_PHOTO_CLIP)
            }
        }
        if (duration != null && duration < thresholds.minimumDurationMs) add(FilterReason.BELOW_MIN_DURATION)
        if (size != null && size < thresholds.minimumSizeBytes) add(FilterReason.BELOW_MIN_SIZE)
        if (smallerSide != null && smallerSide < thresholds.minimumResolutionPx) {
            add(FilterReason.BELOW_MIN_RESOLUTION)
        }
    }
}

private fun String.videoExtension(): String = substringAfterLast('.', "").lowercase(Locale.ROOT)

private fun List<String>.containsPair(first: String, second: String): Boolean =
    (0 until lastIndex).any { this[it] == first && this[it + 1] == second }

private fun isTelegramStickerFolder(folders: List<String>): Boolean {
    if ("telegram stickers" in folders) return true
    val telegram = folders.indexOfFirst { it == "telegram" || it == "org.telegram.messenger" }
    return telegram >= 0 && folders.subList(telegram + 1, folders.size).any { it in stickerFolders }
}

private fun isAppOrGameAsset(folders: List<String>): Boolean {
    if (folders.containsPair("android", "obb")) return true
    if (folders.size < 3) return false
    return (0..folders.size - 3).any { index ->
        val knownAppScope = folders[index] == "android" &&
            (folders[index + 1] == "data" || folders[index + 1] == "media")
        val assetStart = when {
            knownAppScope -> index + 3
            folders[index] == "games" -> index + 2
            else -> folders.size
        }
        folders.subList(assetStart, folders.size).any { it in assetFolders }
    }
}
