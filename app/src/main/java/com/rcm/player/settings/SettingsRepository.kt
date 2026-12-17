package com.rcm.player.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rcm.player.data.VideoSort
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.FilterProfile
import com.rcm.player.performance.PerformanceProfile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "rcm_preferences")

internal data class HiddenVideoAccess(
    val protected: Boolean = false,
    val authenticated: Boolean = false,
    val ready: Boolean = false,
) {
    val locked: Boolean get() = !ready || protected && !authenticated
}

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore
    private val hiddenAuthentication = MutableStateFlow(false)

    internal val hiddenAccess: Flow<HiddenVideoAccess> = combine(
        dataStore.data.map { it[Keys.protectHidden] ?: false }.catch { error ->
            if (error is IOException) emit(true) else throw error
        },
        hiddenAuthentication,
    ) { enabled, authenticated -> HiddenVideoAccess(enabled, authenticated, ready = true) }

    internal fun unlockHiddenVideos() { hiddenAuthentication.value = true }

    internal fun lockHiddenVideos() { hiddenAuthentication.value = false }

    internal suspend fun setHiddenProtection(enabled: Boolean) {
        lockHiddenVideos()
        // A proteção pertence ao dispositivo e fica fora do backup JSON.
        dataStore.edit { it[Keys.protectHidden] = enabled }
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map(::read)

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { preferences ->
            val value = transform(read(preferences)).validated()
            preferences[Keys.theme] = value.theme.name
            preferences[Keys.grid] = value.grid
            preferences[Keys.folderGrid] = value.folderGrid
            preferences[Keys.sort] = value.sort.name
            preferences[Keys.ascending] = value.ascending
            preferences[Keys.seekSeconds] = value.seekSeconds
            preferences[Keys.doubleTap] = value.doubleTapEnabled
            preferences[Keys.swipeSeek] = value.swipeSeekEnabled
            preferences[Keys.verticalGestures] = value.verticalGesturesEnabled
            preferences[Keys.holdSpeed] = value.holdSpeedEnabled
            preferences[Keys.pinchZoom] = value.pinchZoomEnabled
            preferences[Keys.softwareDecoder] = value.preferSoftwareDecoder
            preferences[Keys.subtitleScale] = value.subtitleScale
            preferences[Keys.subtitleText] = value.subtitleTextArgb
            preferences[Keys.subtitleBackground] = value.subtitleBackgroundArgb
            preferences[Keys.subtitleEdge] = value.subtitleEdgeEnabled
            preferences[Keys.subtitlePadding] = value.subtitleBottomPadding
            preferences[Keys.audioLanguage] = value.preferredAudioLanguage
            preferences[Keys.subtitleLanguage] = value.preferredSubtitleLanguage
            preferences[Keys.privateMode] = value.privateMode
            preferences[Keys.autoPictureInPicture] = value.autoPictureInPicture
            preferences[Keys.backgroundAudio] = value.backgroundAudio
            preferences[Keys.useAllFiles] = value.useAllFiles
            preferences[Keys.filterProfile] = value.filterConfig.profile.name
            preferences[Keys.minimumDuration] = value.filterConfig.minimumDurationMs
            preferences[Keys.minimumSize] = value.filterConfig.minimumSizeBytes
            preferences[Keys.minimumResolution] = value.filterConfig.minimumResolutionPx
            preferences[Keys.excludedFolders] = value.filterConfig.excludedFolders.joinToString("\n")
            preferences[Keys.excludedGlobs] = value.filterConfig.excludedGlobs.joinToString("\n")
            preferences[Keys.showHidden] = value.filterConfig.showHidden
            preferences[Keys.includeStatuses] = value.filterConfig.includeStatuses
            preferences[Keys.performanceProfile] = value.performanceProfile.name
            preferences[Keys.thumbnailCacheLimit] = value.thumbnailCacheLimitMb
        }
    }

    private fun read(preferences: Preferences): AppSettings = AppSettings(
        theme = AppTheme.entries.firstOrNull { it.name == preferences[Keys.theme] } ?: defaults.theme,
        grid = preferences[Keys.grid] ?: defaults.grid,
        folderGrid = preferences[Keys.folderGrid] ?: defaults.folderGrid,
        sort = VideoSort.entries.firstOrNull { it.name == preferences[Keys.sort] } ?: defaults.sort,
        ascending = preferences[Keys.ascending] ?: defaults.ascending,
        seekSeconds = preferences[Keys.seekSeconds] ?: defaults.seekSeconds,
        doubleTapEnabled = preferences[Keys.doubleTap] ?: defaults.doubleTapEnabled,
        swipeSeekEnabled = preferences[Keys.swipeSeek] ?: defaults.swipeSeekEnabled,
        verticalGesturesEnabled = preferences[Keys.verticalGestures] ?: defaults.verticalGesturesEnabled,
        holdSpeedEnabled = preferences[Keys.holdSpeed] ?: defaults.holdSpeedEnabled,
        pinchZoomEnabled = preferences[Keys.pinchZoom] ?: defaults.pinchZoomEnabled,
        preferSoftwareDecoder = preferences[Keys.softwareDecoder] ?: defaults.preferSoftwareDecoder,
        subtitleScale = preferences[Keys.subtitleScale] ?: defaults.subtitleScale,
        subtitleTextArgb = preferences[Keys.subtitleText] ?: defaults.subtitleTextArgb,
        subtitleBackgroundArgb = preferences[Keys.subtitleBackground] ?: defaults.subtitleBackgroundArgb,
        subtitleEdgeEnabled = preferences[Keys.subtitleEdge] ?: defaults.subtitleEdgeEnabled,
        subtitleBottomPadding = preferences[Keys.subtitlePadding] ?: defaults.subtitleBottomPadding,
        preferredAudioLanguage = preferences[Keys.audioLanguage] ?: defaults.preferredAudioLanguage,
        preferredSubtitleLanguage = preferences[Keys.subtitleLanguage] ?: defaults.preferredSubtitleLanguage,
        privateMode = preferences[Keys.privateMode] ?: defaults.privateMode,
        autoPictureInPicture = preferences[Keys.autoPictureInPicture] ?: defaults.autoPictureInPicture,
        backgroundAudio = preferences[Keys.backgroundAudio] ?: defaults.backgroundAudio,
        useAllFiles = preferences[Keys.useAllFiles] ?: defaults.useAllFiles,
        performanceProfile = PerformanceProfile.entries.firstOrNull { it.name == preferences[Keys.performanceProfile] }
            ?: defaults.performanceProfile,
        thumbnailCacheLimitMb = preferences[Keys.thumbnailCacheLimit] ?: defaults.thumbnailCacheLimitMb,
        filterConfig = FilterConfig(
            profile = FilterProfile.entries.firstOrNull { it.name == preferences[Keys.filterProfile] }
                ?: defaults.filterConfig.profile,
            minimumDurationMs = preferences[Keys.minimumDuration] ?: defaults.filterConfig.minimumDurationMs,
            minimumSizeBytes = preferences[Keys.minimumSize] ?: defaults.filterConfig.minimumSizeBytes,
            minimumResolutionPx = preferences[Keys.minimumResolution] ?: defaults.filterConfig.minimumResolutionPx,
            excludedFolders = readPatterns(preferences[Keys.excludedFolders]),
            excludedGlobs = readPatterns(preferences[Keys.excludedGlobs]),
            showHidden = preferences[Keys.showHidden] ?: defaults.filterConfig.showHidden,
            includeStatuses = preferences[Keys.includeStatuses] ?: defaults.filterConfig.includeStatuses,
        ),
    ).validated()

    private fun readPatterns(value: String?): List<String> =
        value.orEmpty().lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().toList()

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val protectHidden = booleanPreferencesKey("protect_hidden_videos")
        val grid = booleanPreferencesKey("library_grid")
        val folderGrid = booleanPreferencesKey("folder_grid")
        val sort = stringPreferencesKey("library_sort")
        val ascending = booleanPreferencesKey("library_ascending")
        val seekSeconds = intPreferencesKey("seek_seconds")
        val doubleTap = booleanPreferencesKey("double_tap")
        val swipeSeek = booleanPreferencesKey("swipe_seek")
        val verticalGestures = booleanPreferencesKey("vertical_gestures")
        val holdSpeed = booleanPreferencesKey("hold_speed")
        val pinchZoom = booleanPreferencesKey("pinch_zoom")
        val softwareDecoder = booleanPreferencesKey("software_decoder")
        val subtitleScale = floatPreferencesKey("subtitle_scale")
        val subtitleText = intPreferencesKey("subtitle_text_argb")
        val subtitleBackground = intPreferencesKey("subtitle_background_argb")
        val subtitleEdge = booleanPreferencesKey("subtitle_edge")
        val subtitlePadding = floatPreferencesKey("subtitle_bottom_padding")
        val audioLanguage = stringPreferencesKey("audio_language")
        val subtitleLanguage = stringPreferencesKey("subtitle_language")
        val privateMode = booleanPreferencesKey("private_mode")
        val autoPictureInPicture = booleanPreferencesKey("pip_on_leave")
        val backgroundAudio = booleanPreferencesKey("background_audio")
        val useAllFiles = booleanPreferencesKey("all_files_enabled")
        val filterProfile = stringPreferencesKey("filter_profile")
        val minimumDuration = longPreferencesKey("filter_minimum_duration_ms")
        val minimumSize = longPreferencesKey("filter_minimum_size_bytes")
        val minimumResolution = intPreferencesKey("filter_minimum_resolution_px")
        val excludedFolders = stringPreferencesKey("filter_excluded_folders")
        val excludedGlobs = stringPreferencesKey("filter_excluded_globs")
        val showHidden = booleanPreferencesKey("show_hidden")
        val includeStatuses = booleanPreferencesKey("include_statuses")
        val performanceProfile = stringPreferencesKey("performance_profile")
        val thumbnailCacheLimit = intPreferencesKey("thumbnail_cache_limit_mb")
    }

    private companion object {
        val defaults = AppSettings()
    }
}
