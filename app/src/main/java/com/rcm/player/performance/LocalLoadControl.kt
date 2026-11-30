package com.rcm.player.performance

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.upstream.DefaultAllocator
import kotlinx.coroutines.flow.StateFlow

@OptIn(UnstableApi::class)
internal class LocalLoadControl(
    private val policy: StateFlow<PerformancePolicy>,
) : DefaultLoadControl(
    DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    DefaultLoadControl.DEFAULT_MIN_BUFFER_MS, 2_000,
    DefaultLoadControl.DEFAULT_MAX_BUFFER_MS, 15_000,
    DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS, 600,
    DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS, 900,
    DefaultLoadControl.DEFAULT_TARGET_BUFFER_BYTES,
    DefaultLoadControl.DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS, true,
    DefaultLoadControl.DEFAULT_BACK_BUFFER_DURATION_MS,
    DefaultLoadControl.DEFAULT_RETAIN_BACK_BUFFER_FROM_KEYFRAME,
) {
    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val canLoad = super.shouldContinueLoading(parameters)
        // Limita a próxima leitura sem descartar o conteúdo já no buffer.
        return canLoad && (parameters.playerId == PlayerId.PRELOAD ||
            parameters.bufferedDurationUs < policy.value.maxVideoBufferMs * 1_000L)
    }
}
