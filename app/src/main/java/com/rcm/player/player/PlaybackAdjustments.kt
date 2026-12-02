package com.rcm.player.player

import kotlin.math.log10
import kotlin.math.roundToInt

internal const val SubtitleSyncStepMs = 250
internal const val SubtitleSyncLimitMs = 5_000
internal const val NormalVolumePercent = 100
internal const val MaxVolumePercent = 200

internal enum class PlaybackAdjustment { SUBTITLE_SYNC, VOLUME_BOOST }

internal data class PlaybackAdjustments(
    val subtitleDelayMs: Int = 0,
    val volumePercent: Int = NormalVolumePercent,
)

internal fun supportsSubtitleDelay(delayMs: Int): Boolean =
    delayMs in -SubtitleSyncLimitMs..SubtitleSyncLimitMs && delayMs % SubtitleSyncStepMs == 0

internal fun subtitlePositionUs(positionUs: Long, delayMs: Int, endUs: Long): Long =
    if (positionUs >= endUs) positionUs else positionUs - 1_000L * delayMs

internal fun targetGainMb(volumePercent: Int): Int =
    (2_000 * log10(volumePercent.coerceIn(NormalVolumePercent, MaxVolumePercent) / 100.0)).roundToInt()
