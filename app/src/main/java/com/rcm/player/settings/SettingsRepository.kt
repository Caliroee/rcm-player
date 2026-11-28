package com.rcm.player.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rcm.player.data.VideoSort
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "rcm_preferences")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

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
        }
    }

    private fun read(preferences: Preferences): AppSettings = AppSettings(
        theme = AppTheme.entries.firstOrNull { it.name == preferences[Keys.theme] } ?: defaults.theme,
        grid = preferences[Keys.grid] ?: defaults.grid,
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
    ).validated()

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val grid = booleanPreferencesKey("library_grid")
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
    }

    private companion object {
        val defaults = AppSettings()
    }
}
