package com.rcm.player.settings

import com.rcm.player.data.VideoSort
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.FilterProfile
import com.rcm.player.performance.PerformanceProfile
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

internal class InvalidSettingsBackupException : IOException("Backup de preferências inválido")

internal class UnsupportedSettingsBackupVersionException(val version: Long) :
    IOException("Versão incompatível do backup de preferências")

internal object SettingsBackupCodec {
    private const val Format = "com.rcm.player.preferences"
    private const val Version = 1
    private const val MaxBytes = 256 * 1024
    private const val MaxDepth = 16

    fun encode(settings: AppSettings): ByteArray {
        val preferences = settings.validated()
        return JSONObject()
            .put("format", Format)
            .put("version", Version)
            .put("settings", preferences.toJson())
            .toString(2)
            .toByteArray(Charsets.UTF_8)
            .also { if (it.size > MaxBytes) throw InvalidSettingsBackupException() }
    }

    fun decode(input: InputStream): AppSettings {
        val text = decodeText(input)
        return try {
            checkNesting(text)
            val tokener = JSONTokener(text)
            val document = tokener.nextValue() as? JSONObject ?: throw InvalidSettingsBackupException()
            if (tokener.nextClean() != '\u0000' || document.string("format") != Format) {
                throw InvalidSettingsBackupException()
            }
            val version = document.integer("version")
            if (version != Version.toLong()) throw UnsupportedSettingsBackupVersionException(version)
            document.objectValue("settings").toSettings().validated()
        } catch (_: JSONException) {
            throw InvalidSettingsBackupException()
        }
    }

    private fun decodeText(input: InputStream): String {
        val accumulator = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count + accumulator.size() > MaxBytes) throw InvalidSettingsBackupException()
            accumulator.write(buffer, 0, count)
        }
        return try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(accumulator.toByteArray()))
                .toString()
                .removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            throw InvalidSettingsBackupException()
        }
    }

    // Limita o aninhamento antes de entregar dados ao leitor recursivo do Android.
    private fun checkNesting(text: String) {
        var depth = 0
        var inString = false
        var escaped = false
        for (character in text) {
            if (character == '\u0000') throw InvalidSettingsBackupException()
            if (inString) {
                when {
                    escaped -> escaped = false
                    character == '\\' -> escaped = true
                    character == '"' -> inString = false
                }
            } else {
                when (character) {
                    '"' -> inString = true
                    '{', '[' -> if (++depth > MaxDepth) throw InvalidSettingsBackupException()
                    '}', ']' -> if (--depth < 0) throw InvalidSettingsBackupException()
                    '\'', '/', '#', '=', ';' -> throw InvalidSettingsBackupException()
                }
            }
        }
        if (inString || depth != 0) throw InvalidSettingsBackupException()
    }

    private fun AppSettings.toJson(): JSONObject = JSONObject()
        .put("theme", theme.name)
        .put("grid", grid)
        .put("folderGrid", folderGrid)
        .put("sort", sort.name)
        .put("ascending", ascending)
        .put("seekSeconds", seekSeconds)
        .put("doubleTapEnabled", doubleTapEnabled)
        .put("swipeSeekEnabled", swipeSeekEnabled)
        .put("verticalGesturesEnabled", verticalGesturesEnabled)
        .put("holdSpeedEnabled", holdSpeedEnabled)
        .put("pinchZoomEnabled", pinchZoomEnabled)
        .put("preferSoftwareDecoder", preferSoftwareDecoder)
        .put("subtitleScale", subtitleScale.toDouble())
        .put("subtitleTextArgb", subtitleTextArgb)
        .put("subtitleBackgroundArgb", subtitleBackgroundArgb)
        .put("subtitleEdgeEnabled", subtitleEdgeEnabled)
        .put("subtitleBottomPadding", subtitleBottomPadding.toDouble())
        .put("preferredAudioLanguage", preferredAudioLanguage)
        .put("preferredSubtitleLanguage", preferredSubtitleLanguage)
        .put("privateMode", privateMode)
        .put("autoPictureInPicture", autoPictureInPicture)
        .put("backgroundAudio", backgroundAudio)
        .put("performanceProfile", performanceProfile.name)
        .put("thumbnailCacheLimitMb", thumbnailCacheLimitMb)
        .put("filterConfig", filterConfig.toJson())

    private fun FilterConfig.toJson(): JSONObject = JSONObject()
        .put("profile", profile.name)
        .put("minimumDurationMs", minimumDurationMs)
        .put("minimumSizeBytes", minimumSizeBytes)
        .put("minimumResolutionPx", minimumResolutionPx)
        .put("excludedFolders", JSONArray(excludedFolders))
        .put("excludedGlobs", JSONArray(excludedGlobs))
        .put("showHidden", showHidden)
        .put("includeStatuses", includeStatuses)

    private fun JSONObject.toSettings() = AppSettings(
        theme = enumValue<AppTheme>("theme"),
        grid = boolean("grid"),
        folderGrid = if (has("folderGrid")) boolean("folderGrid") else true,
        sort = enumValue<VideoSort>("sort"),
        ascending = boolean("ascending"),
        seekSeconds = int("seekSeconds"),
        doubleTapEnabled = boolean("doubleTapEnabled"),
        swipeSeekEnabled = boolean("swipeSeekEnabled"),
        verticalGesturesEnabled = boolean("verticalGesturesEnabled"),
        holdSpeedEnabled = boolean("holdSpeedEnabled"),
        pinchZoomEnabled = boolean("pinchZoomEnabled"),
        preferSoftwareDecoder = boolean("preferSoftwareDecoder"),
        subtitleScale = decimal("subtitleScale"),
        subtitleTextArgb = int("subtitleTextArgb"),
        subtitleBackgroundArgb = int("subtitleBackgroundArgb"),
        subtitleEdgeEnabled = boolean("subtitleEdgeEnabled"),
        subtitleBottomPadding = decimal("subtitleBottomPadding"),
        preferredAudioLanguage = string("preferredAudioLanguage"),
        preferredSubtitleLanguage = string("preferredSubtitleLanguage"),
        privateMode = boolean("privateMode"),
        autoPictureInPicture = boolean("autoPictureInPicture"),
        backgroundAudio = boolean("backgroundAudio"),
        performanceProfile = enumValue<PerformanceProfile>("performanceProfile"),
        thumbnailCacheLimitMb = int("thumbnailCacheLimitMb"),
        filterConfig = objectValue("filterConfig").toFilter(),
    )

    private fun JSONObject.toFilter() = FilterConfig(
        profile = enumValue<FilterProfile>("profile"),
        minimumDurationMs = integer("minimumDurationMs").nonNegative(),
        minimumSizeBytes = integer("minimumSizeBytes").nonNegative(),
        minimumResolutionPx = int("minimumResolutionPx").also {
            if (it < 0) throw InvalidSettingsBackupException()
        },
        excludedFolders = patterns("excludedFolders"),
        excludedGlobs = patterns("excludedGlobs"),
        showHidden = boolean("showHidden"),
        includeStatuses = boolean("includeStatuses"),
    )

    private fun JSONObject.objectValue(name: String): JSONObject =
        get(name) as? JSONObject ?: throw InvalidSettingsBackupException()

    private fun JSONObject.string(name: String): String =
        get(name) as? String ?: throw InvalidSettingsBackupException()

    private fun JSONObject.boolean(name: String): Boolean =
        get(name) as? Boolean ?: throw InvalidSettingsBackupException()

    private fun JSONObject.integer(name: String): Long = when (val value = get(name)) {
        is Int -> value.toLong()
        is Long -> value
        else -> throw InvalidSettingsBackupException()
    }

    private fun JSONObject.int(name: String): Int {
        val value = integer(name)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw InvalidSettingsBackupException()
        return value.toInt()
    }

    private fun Long.nonNegative() = also { if (it < 0) throw InvalidSettingsBackupException() }

    private fun JSONObject.decimal(name: String): Float =
        (get(name) as? Number)?.toFloat()?.takeIf(Float::isFinite)
            ?: throw InvalidSettingsBackupException()

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(name: String): T {
        val value = string(name)
        return enumValues<T>().firstOrNull { it.name == value } ?: throw InvalidSettingsBackupException()
    }

    private fun JSONObject.patterns(name: String): List<String> {
        val array = get(name) as? JSONArray ?: throw InvalidSettingsBackupException()
        return (0 until array.length()).map { index ->
            val pattern = array.get(index) as? String ?: throw InvalidSettingsBackupException()
            if (pattern.any(Char::isISOControl)) throw InvalidSettingsBackupException()
            pattern.trim()
        }.filter(String::isNotEmpty).distinct()
    }
}
