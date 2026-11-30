package com.rcm.player.data.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterPipelineTest {
    @Test
    fun recognizesEachExtensionCaseInsensitivelyAndOnlyAtEndOfName() {
        val extensions = listOf(
            "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3g2", "ts", "m2ts", "mts",
            "mpg", "mpeg", "flv", "wmv", "ogv",
        )
        for (extension in extensions) {
            assertTrue(extension, isVideoCandidate("Vídeo de férias.$extension", null))
            assertTrue(extension, isVideoCandidate("Vídeo de férias.${extension.uppercase()}", "application/octet-stream"))
            assertFalse(extension, isVideoCandidate("not_a_video.$extension.txt", "text/plain"))
        }
        assertTrue(isVideoCandidate("video", "video/x-matroska"))
        assertFalse(isVideoCandidate("video", "video/"))
        assertFalse(isVideoCandidate("video", "audio/mp4"))
        assertFalse(isVideoCandidate("video", null))
        assertEquals(listOf("mov", "avi", "3g2", "m2ts", "mts", "flv", "wmv", "ogv"),
            extensions.filter { hasUncertainPlaybackSupport("clip.$it") })
    }

    @Test
    fun avoidsReadingMetadataForCandidatesAlreadyRejectedByCheapRules() {
        val rejected = video("DCIM/.thumbnails/clip.mp4").copy(
            width = null, height = null, durationMs = null, sizeBytes = 8_000L,
        )
        assertEquals(FilterStatus.FILTERED, evaluate(rejected).status)
        assertEquals(
            listOf(FilterReason.DOT_NAME, FilterReason.CACHE_OR_TEMP_PATH, FilterReason.BELOW_MIN_SIZE),
            evaluate(rejected).reasons,
        )
        assertEquals(
            listOf(FilterReason.TYPE_UNRECOGNIZED),
            evaluate(video("Movies/clip.mp4.txt").copy(mimeType = "text/plain")).reasons,
        )
    }

    @Test
    fun requiresConfirmationForAudioFilesAndInconclusiveInspection() {
        val noIndexMetadata = video().copy(width = null, height = null, durationMs = null)
        assertEquals(FilterStatus.NEEDS_METADATA, evaluate(noIndexMetadata).status)
        for (name in listOf("voice.MP4", "audio.3GP")) {
            assertEquals(
                listOf(FilterReason.NO_VIDEO_TRACK),
                evaluate(noIndexMetadata.copy(displayName = name, relativePath = "Movies/$name", videoTrack = VideoTrack.ABSENT)).reasons,
            )
        }
        assertEquals(
            listOf(FilterReason.VIDEO_TRACK_UNCONFIRMED),
            evaluate(noIndexMetadata.copy(videoTrack = VideoTrack.UNCONFIRMED)).reasons,
        )
        assertEquals(
            listOf(FilterReason.VIDEO_TRACK_UNCONFIRMED),
            evaluate(noIndexMetadata.copy(metadataInspected = true)).reasons,
        )
        assertEquals(FilterStatus.VISIBLE, evaluate(noIndexMetadata.copy(videoTrack = VideoTrack.PRESENT)).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(video()).status)
        assertEquals(FilterStatus.NEEDS_METADATA, evaluate(video().copy(durationMs = null)).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(video().copy(durationMs = null, metadataInspected = true)).status)
    }

    @Test
    fun standardThresholdsIncludeEqualityForDurationAndSize() {
        val atThreshold = video().copy(durationMs = 3_000L, sizeBytes = 200_000L)
        val below = atThreshold.copy(durationMs = 2_999L, sizeBytes = 199_999L)
        assertEquals(
            listOf(FilterReason.BELOW_MIN_DURATION, FilterReason.BELOW_MIN_SIZE),
            evaluate(below).reasons,
        )
        assertEquals(FilterStatus.VISIBLE, evaluate(atThreshold).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(atThreshold.copy(durationMs = 3_001L, sizeBytes = 200_001L)).status)
    }

    @Test
    fun strictThresholdMeasuresResolutionBySmallerSideInEitherOrientation() {
        val strict = FilterConfig(profile = FilterProfile.STRICT)
        val atThreshold = video().copy(durationMs = 10_000L, sizeBytes = 1_000_000L, width = 480, height = 1_280)
        assertEquals(FilterStatus.VISIBLE, evaluate(atThreshold, strict).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(atThreshold.copy(width = 1_280, height = 480), strict).status)
        assertEquals(
            listOf(FilterReason.BELOW_MIN_DURATION, FilterReason.BELOW_MIN_SIZE, FilterReason.BELOW_MIN_RESOLUTION),
            evaluate(atThreshold.copy(durationMs = 9_999L, sizeBytes = 999_999L, width = 479), strict).reasons,
        )
        assertEquals(FilterStatus.VISIBLE, evaluate(atThreshold.copy(width = 481), strict).status)
    }

    @Test
    fun zeroDisablesThresholdsAndUnknownValuesAreDifferentFromZero() {
        val custom = FilterConfig(
            profile = FilterProfile.CUSTOM,
            minimumDurationMs = 0L, minimumSizeBytes = 0L, minimumResolutionPx = 0,
        )
        assertEquals(FilterThresholds(0L, 0L, 0), custom.thresholds)
        val noData = video().copy(
            durationMs = null, sizeBytes = null, width = null, height = null, videoTrack = VideoTrack.PRESENT,
        )
        assertEquals(FilterStatus.VISIBLE, evaluate(noData, FilterConfig(profile = FilterProfile.STRICT)).status)
        val zeroData = video().copy(durationMs = 0L, sizeBytes = 0L, width = 1, height = 1)
        assertEquals(FilterStatus.VISIBLE, evaluate(zeroData, custom).status)
        assertEquals(listOf(FilterReason.BELOW_MIN_DURATION, FilterReason.BELOW_MIN_SIZE), evaluate(zeroData).reasons)
    }

    @Test
    fun matchesEachCacheAndTemporaryFolderByCompleteSegment() {
        for (name in listOf(".thumbnails", ".cache", "CACHE", "temp", "tmp")) {
            assertEquals(name, listOf(FilterReason.CACHE_OR_TEMP_PATH), relevantReasons("Movies/$name/clip.mp4"))
            assertEquals(name, emptyList<FilterReason>(), relevantReasons("Movies/${name.trimStart('.')}ados/clip.mp4"))
        }
    }

    @Test
    fun matchesTrashAndPendingNamesWithoutMatchingUnrelatedNames() {
        val targets = listOf(
            "Movies/.Trash-123/clip.mp4", "Movies/.trashBin/clip.mp4", "LOST.DIR/clip.mp4",
            "Movies/.trashed-100-clip.mp4", "Movies/.pending-100-clip.mp4",
        )
        for (path in targets) {
            assertEquals(path, listOf(FilterReason.TRASH_OR_PENDING_PATH), relevantReasons(path))
        }
        assertEquals(emptyList<FilterReason>(), relevantReasons("Movies/Trash Boat/pending-release.mp4"))
    }

    @Test
    fun matchesManufacturerThemeAndWallpaperOnlyUnderRecognizedFolders() {
        for (folder in listOf("MIUI/theme", "miui/wallpaper", "Huawei/Themes", "Samsung/Wallpapers")) {
            assertEquals(folder, listOf(FilterReason.OEM_THEME_OR_WALLPAPER), relevantReasons("$folder/HD/clip.mp4"))
        }
        assertEquals(emptyList<FilterReason>(), relevantReasons("Movies/wallpaper/clip.mp4"))
        assertEquals(emptyList<FilterReason>(), relevantReasons("MIUI/theme party/clip.mp4"))
    }

    @Test
    fun matchesMessengerAnimationsWithoutExcludingOtherWebmVideos() {
        val targets = listOf(
            "WhatsApp/Media/WhatsApp Animated Gifs/clip.mp4",
            "Telegram/stickers/Sticker.WEBM",
            "Android/media/org.telegram.messenger/Telegram Stickers/sticker.webm",
        )
        for (path in targets) {
            assertEquals(path, listOf(FilterReason.MESSENGER_ANIMATION), relevantReasons(path))
        }
        for (path in listOf("Movies/stickers/clip.webm", "Telegram/stickers/clip.mp4", "Telegram/Telegram Video/clip.webm")) {
            assertEquals(path, emptyList<FilterReason>(), relevantReasons(path))
        }
    }

    @Test
    fun matchesAppAndGameAssetsWithoutSuppressingAllAndroidMedia() {
        val targets = listOf("Android/obb/com.game/file.mp4", "Android/data/com.app/files/assets/intro.mp4",
            "Android/media/com.game/resources/intro.mp4", "Games/Name/assets/intro.mp4")
        for (path in targets) {
            assertEquals(path, listOf(FilterReason.APP_OR_GAME_ASSET), relevantReasons(path))
        }
        assertEquals(emptyList<FilterReason>(), relevantReasons("Android/media/com.app/Downloads/clip.mp4"))
        assertEquals(emptyList<FilterReason>(), relevantReasons("Movies/assets/clip.mp4"))
    }

    @Test
    fun matchesMotionPhotoOnlyWithConclusiveShortDurationAndExplicitContext() {
        val custom = FilterConfig(profile = FilterProfile.CUSTOM, minimumDurationMs = 0L)
        val separateClip = video("Movies/IMG_001_Live-Photo.MP4").copy(durationMs = 2_999L)
        assertEquals(listOf(FilterReason.MOTION_PHOTO_CLIP), evaluate(separateClip, custom).reasons)
        val motionFolder = video("DCIM/Motion Photos/VACATION.MP4").copy(durationMs = 1_000L)
        assertEquals(listOf(FilterReason.MOTION_PHOTO_CLIP), evaluate(motionFolder, custom).reasons)
        assertEquals(FilterStatus.VISIBLE, evaluate(separateClip.copy(durationMs = 3_000L), custom).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(separateClip.copy(durationMs = null, metadataInspected = true), custom).status)
        val shortVideo = video("DCIM/Summer.MP4").copy(durationMs = 1_000L)
        assertEquals(FilterStatus.VISIBLE, evaluate(shortVideo, custom).status)
        assertEquals(listOf(FilterReason.BELOW_MIN_DURATION), evaluate(shortVideo).reasons)
    }

    @Test
    fun recognizesScreenRecordingsInsideHeuristicFoldersButStillAppliesThresholds() {
        val messenger = video("Telegram/Telegram Stickers/Screenrecord_2026.webm")
        assertEquals(FilterStatus.VISIBLE, evaluate(messenger).status)
        val assets = video("Android/data/com.game/assets/Screen Recordings/Clip.mp4")
        assertEquals(FilterStatus.VISIBLE, evaluate(assets).status)
        val motionFolder = video("DCIM/Live Photos/Gravação de tela - video.mp4").copy(durationMs = 2_000L)
        assertEquals(listOf(FilterReason.BELOW_MIN_DURATION), evaluate(motionFolder).reasons)
    }

    @Test
    fun matchesCustomFolderDescendantsAndGlobsWithoutOverMatching() {
        val custom = FilterConfig(
            profile = FilterProfile.CUSTOM,
            excludedFolders = listOf("/Movies/Clipes a excluir/"),
            excludedGlobs = listOf("Camera/*-sample.mp4", "Filmes/**/Prévia-?.mkv", "**/exact.bin"),
        )
        val blocked = listOf(
            "movies/Clipes a excluir/2026/Video.mp4",
            "Camera/MY-SAMPLE.MP4",
            "Filmes/Prévia-🎬.mkv",
            "Filmes/Fotos/Mais/Prévia-1.mkv",
            "exact.bin",
            "Diversos/Vídeos/Exact.BIN",
        )
        for (path in blocked) {
            assertEquals(path, listOf(FilterReason.CUSTOM_EXCLUSION), evaluate(video(path), custom).reasons)
        }
        for (path in listOf("Movies/Clipes a excluir 2/Video.mp4", "Camera/subfolder/Video-sample.mp4", "Filmes/Prévia-12.mkv")) {
            assertEquals(path, FilterStatus.VISIBLE, evaluate(video(path), custom).status)
        }
        assertEquals(FilterStatus.VISIBLE, evaluate(video(blocked.first()), custom.copy(profile = FilterProfile.STANDARD)).status)
    }

    @Test
    fun hidesDotNamesInheritedNomediaAndAppOverridesInStableOrder() {
        val hidden = video("Movies/.private/.clip.mp4").copy(
            hasNomediaAncestor = true,
            override = ItemOverride.ALWAYS_HIDE,
        )
        val decision = evaluate(hidden)
        assertEquals(
            listOf(FilterReason.MANUALLY_HIDDEN, FilterReason.NOMEDIA_ANCESTOR, FilterReason.DOT_NAME),
            decision.reasons,
        )
        assertEquals(FilterReason.MANUALLY_HIDDEN, decision.primaryReason)
        assertTrue(decision.isHidden)
        assertFalse(decision.canRevealInFilteredList)
        val withHidden = evaluate(hidden, FilterConfig(showHidden = true))
        assertEquals(FilterStatus.VISIBLE, withHidden.status)
        assertTrue(withHidden.isHidden)
        assertTrue(withHidden.canRevealInFilteredList)
        assertEquals(listOf(FilterReason.NOMEDIA_ANCESTOR), evaluate(video().copy(hasNomediaAncestor = true)).reasons)
        assertEquals(listOf(FilterReason.DOT_NAME), evaluate(video("Movies/.clip.mp4")).reasons)
    }

    @Test
    fun statusesAreOptInAndOnlyTheRecognizedStatusFolderDotIsExempted() {
        val status = video("Android/media/com.whatsapp/WhatsApp/Media/.Statuses/clip.mp4")
        val off = evaluate(status)
        assertEquals(listOf(FilterReason.STATUS_SOURCE_DISABLED), off.reasons)
        assertFalse(off.canRevealInFilteredList)
        val enabled = FilterConfig(includeStatuses = true)
        assertEquals(FilterStatus.VISIBLE, evaluate(status, enabled).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(video("Telegram/Telegram Stories/clip.mp4"), enabled).status)
        val underDotParent = video("Android/.media/com.whatsapp/WhatsApp/Media/.Statuses/clip.mp4")
        assertEquals(listOf(FilterReason.DOT_NAME), evaluate(underDotParent, enabled).reasons)
        assertEquals(listOf(FilterReason.NOMEDIA_ANCESTOR), evaluate(status.copy(hasNomediaAncestor = true), enabled).reasons)
        assertEquals(listOf(FilterReason.DOT_NAME), evaluate(video("Movies/.Statuses/clip.mp4"), enabled).reasons)
    }

    @Test
    fun alwaysShowBypassesRelevanceButRespectsVisibilityTypeAndTrack() {
        val small = video("Movies/cache/small.mp4").copy(sizeBytes = 50_000L, durationMs = 1_500L)
        assertEquals(FilterStatus.FILTERED, evaluate(small).status)
        val override = small.copy(override = ItemOverride.ALWAYS_SHOW)
        assertEquals(FilterStatus.VISIBLE, evaluate(override).status)
        assertEquals(FilterStatus.VISIBLE, evaluate(override, FilterConfig(profile = FilterProfile.STRICT)).status)
        assertEquals(FilterStatus.NEEDS_METADATA, evaluate(override.copy(width = null, height = null)).status)
        assertEquals(listOf(FilterReason.NO_VIDEO_TRACK), evaluate(override.copy(videoTrack = VideoTrack.ABSENT)).reasons)
        assertEquals(listOf(FilterReason.NOMEDIA_ANCESTOR), evaluate(override.copy(hasNomediaAncestor = true)).reasons)
        val manuallyHidden = video().copy(override = ItemOverride.ALWAYS_HIDE)
        assertEquals(listOf(FilterReason.MANUALLY_HIDDEN), evaluate(manuallyHidden).reasons)
        assertEquals(FilterStatus.VISIBLE, evaluate(manuallyHidden.copy(override = ItemOverride.DEFAULT)).status)
    }

    @Test
    fun showingEverythingStillEnforcesTypeTrackVisibilityAndScope() {
        val all = FilterConfig(profile = FilterProfile.SHOW_ALL)
        val clutter = video("MIUI/theme/cache/clip.mp4").copy(sizeBytes = 2L, durationMs = 1L)
        assertEquals(FilterStatus.VISIBLE, evaluate(clutter, all).status)
        assertEquals(listOf(FilterReason.DOT_NAME), evaluate(video(".Trash/clip.mp4"), all).reasons)
        assertEquals(listOf(FilterReason.STATUS_SOURCE_DISABLED),
            evaluate(video("WhatsApp/Media/.Statuses/status.mp4"), all).reasons)
        assertEquals(listOf(FilterReason.NO_VIDEO_TRACK), evaluate(clutter.copy(videoTrack = VideoTrack.ABSENT), all).reasons)
        for (outside in listOf(clutter.copy(accessible = false), clutter.copy(inScope = false),
            clutter.copy(pending = true), clutter.copy(trashed = true))
        ) {
            val decision = evaluate(outside.copy(override = ItemOverride.ALWAYS_SHOW), all)
            assertEquals(FilterStatus.IGNORED, decision.status)
            assertFalse(decision.canRevealInFilteredList)
            assertTrue(decision.reasons.isEmpty())
        }
    }

    private fun evaluate(input: FilterInput, config: FilterConfig = FilterConfig()): FilterDecision =
        FilterPipeline(config).evaluate(input)

    private fun relevantReasons(path: String) = evaluate(video(path), FilterConfig(showHidden = true)).reasons

    private fun video(path: String = "Movies/clip.mp4") = FilterInput(
        displayName = path.substringAfterLast('/'),
        relativePath = path,
        mimeType = "video/mp4",
        sizeBytes = 2_000_000L,
        durationMs = 12_000L,
        width = 1_920,
        height = 1_080,
    )
}
