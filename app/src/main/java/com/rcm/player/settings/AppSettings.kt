package com.rcm.player.settings

import com.rcm.player.data.VideoSort
import com.rcm.player.data.filter.FilterConfig

enum class AppTheme { SYSTEM, LIGHT, DARK, AMOLED, DYNAMIC }

data class AppSettings(
    val theme: AppTheme = AppTheme.SYSTEM,
    val grid: Boolean = false,
    val sort: VideoSort = VideoSort.NAME,
    val ascending: Boolean = true,
    val seekSeconds: Int = 10,
    val doubleTapEnabled: Boolean = true,
    val swipeSeekEnabled: Boolean = true,
    val verticalGesturesEnabled: Boolean = true,
    val holdSpeedEnabled: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    val preferSoftwareDecoder: Boolean = false,
    val subtitleScale: Float = 1f,
    val subtitleTextArgb: Int = 0xFFFFFFFF.toInt(),
    val subtitleBackgroundArgb: Int = 0x99000000.toInt(),
    val subtitleEdgeEnabled: Boolean = true,
    val subtitleBottomPadding: Float = 0.08f,
    val preferredAudioLanguage: String = "pt-BR",
    val preferredSubtitleLanguage: String = "pt-BR",
    val privateMode: Boolean = false,
    val autoPictureInPicture: Boolean = false,
    val backgroundAudio: Boolean = false,
    val filterConfig: FilterConfig = FilterConfig(),
    val useAllFiles: Boolean = false,
) {
    internal fun validated(): AppSettings = copy(
        seekSeconds = seekSeconds.coerceIn(1, 120),
        subtitleScale = if (subtitleScale.isFinite()) subtitleScale.coerceIn(0.5f, 2f) else 1f,
        subtitleBottomPadding = if (subtitleBottomPadding.isFinite()) {
            subtitleBottomPadding.coerceIn(0f, 0.45f)
        } else {
            0.08f
        },
        preferredAudioLanguage = preferredAudioLanguage.trim().ifBlank { "pt-BR" },
        preferredSubtitleLanguage = preferredSubtitleLanguage.trim().ifBlank { "pt-BR" },
    )
}
