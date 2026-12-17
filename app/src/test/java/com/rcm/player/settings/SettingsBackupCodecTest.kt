package com.rcm.player.settings

import com.rcm.player.data.VideoSort
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.FilterProfile
import com.rcm.player.performance.PerformanceProfile
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupCodecTest {
    @Test
    fun allThemesRoundTrip() {
        for (theme in AppTheme.entries) {
            val document = documentFor(AppSettings(theme = theme))
            assertEquals(theme.name, document.getJSONObject("settings").getString("theme"))
            assertEquals(theme, decode(document).theme)
        }
    }

    @Test
    fun olderBackupsUseCinemaFoldersAndPreserveVideoLayout() {
        val document = documentFor(AppSettings(grid = false))
        document.getJSONObject("settings").remove("folderGrid")
        val restored = decode(document)
        assertEquals(true, restored.folderGrid)
        assertFalse(restored.grid)
    }

    @Test
    fun preferencesRoundTrip() {
        val source = AppSettings(
            theme = AppTheme.AMOLED,
            grid = true,
            folderGrid = false,
            sort = VideoSort.DURATION,
            ascending = false,
            seekSeconds = 15,
            doubleTapEnabled = false,
            swipeSeekEnabled = false,
            verticalGesturesEnabled = false,
            holdSpeedEnabled = false,
            pinchZoomEnabled = false,
            preferSoftwareDecoder = true,
            subtitleScale = 1.5f,
            subtitleTextArgb = 0xFFEEDDCC.toInt(),
            subtitleBackgroundArgb = 0x9900EE00.toInt(),
            subtitleEdgeEnabled = false,
            subtitleBottomPadding = 0.1f,
            preferredAudioLanguage = "en",
            preferredSubtitleLanguage = "pt",
            privateMode = true,
            autoPictureInPicture = true,
            backgroundAudio = true,
            performanceProfile = PerformanceProfile.ECONOMY,
            thumbnailCacheLimitMb = 128,
            filterConfig = FilterConfig(
                profile = FilterProfile.CUSTOM,
                minimumDurationMs = 7000,
                minimumSizeBytes = 3_000_000_000L,
                minimumResolutionPx = 720,
                excludedFolders = listOf("Vídeos/temporários", "Trailers [{teste}]"),
                excludedGlobs = listOf("**/prévia-?.mp4"),
                showHidden = true,
                includeStatuses = true,
            ),
        )

        assertEquals(source, SettingsBackupCodec.encode(source).inputStream().use(SettingsBackupCodec::decode))
    }

    @Test
    fun storageAccessStaysOutsideDocument() {
        val document = documentFor(AppSettings(useAllFiles = true))
        val payload = document.getJSONObject("settings")
        assertFalse(payload.has("useAllFiles"))

        payload.put("useAllFiles", true)
        payload.put("history", JSONArray().put("content://rcm.example/video"))

        assertFalse(decode(document).useAllFiles)
    }

    @Test
    fun rejectsUnsupportedVersion() {
        val document = documentFor().put("version", 97)
        val error = assertThrows(UnsupportedSettingsBackupVersionException::class.java) { decode(document) }

        assertEquals(97L, error.version)
    }

    @Test
    fun rejectsForeignFormatAndMissingFields() {
        assertThrows(InvalidSettingsBackupException::class.java) {
            decode(documentFor().put("format", "outro.aplicativo"))
        }
        assertThrows(InvalidSettingsBackupException::class.java) {
            decode(documentFor().put("settings", JSONObject()))
        }
    }

    @Test
    fun rejectsInvalidTypesEnumsAndPatterns() {
        val documents = listOf(
            documentFor().mutateSettings { put("grid", "true") },
            documentFor().mutateSettings { put("theme", "UNRECOGNIZED") },
            documentFor().mutateSettings { put("subtitleTextArgb", 7_000_000_000L) },
            documentFor().mutateSettings { getJSONObject("filterConfig").put("minimumDurationMs", -1) },
            documentFor().mutateSettings {
                getJSONObject("filterConfig").put("excludedGlobs", JSONArray().put("**\nsegundo"))
            },
        )

        for (document in documents) {
            assertThrows(InvalidSettingsBackupException::class.java) { decode(document) }
        }
    }

    @Test
    fun rejectsCorruptedDocuments() {
        val malformedDocuments = listOf(
            "[[[[".toByteArray(),
            byteArrayOf(0xC3.toByte(), 0x28),
            (documentFor().toString() + "{}").toByteArray(),
            (documentFor().toString() + "\u0000").toByteArray(),
        )
        for (bytes in malformedDocuments) {
            assertThrows(InvalidSettingsBackupException::class.java) {
                bytes.inputStream().use(SettingsBackupCodec::decode)
            }
        }
    }

    @Test
    fun limitsDocumentSizeAndNesting() {
        val deeplyNested = "[".repeat(40) + "]".repeat(40)
        for (bytes in listOf(ByteArray(270_000) { ' '.code.toByte() }, deeplyNested.toByteArray())) {
            assertThrows(InvalidSettingsBackupException::class.java) {
                bytes.inputStream().use(SettingsBackupCodec::decode)
            }
        }
    }

    private fun documentFor(settings: AppSettings = AppSettings()) =
        JSONObject(String(SettingsBackupCodec.encode(settings), Charsets.UTF_8))

    private fun decode(document: JSONObject) =
        document.toString().byteInputStream().use(SettingsBackupCodec::decode)

    private fun JSONObject.mutateSettings(mutation: JSONObject.() -> Unit): JSONObject =
        apply { getJSONObject("settings").mutation() }
}
