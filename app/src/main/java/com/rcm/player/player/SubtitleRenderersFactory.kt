package com.rcm.player.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer

@OptIn(UnstableApi::class)
internal class SubtitleRenderersFactory(context: Context, private val delayMs: () -> Int) : DefaultRenderersFactory(context) {
    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        out.add(SubtitleTimingRenderer(TextRenderer(output, outputLooper), delayMs))
    }
}

@OptIn(UnstableApi::class)
private class SubtitleTimingRenderer(renderer: Renderer, private val delayMs: () -> Int) : ForwardingRenderer(renderer) {
    private var timeline = Timeline.EMPTY
    private val period = Timeline.Period()
    private var periodUid: Any? = null
    private var offsetUs = 0L
    private var endUs = Long.MAX_VALUE

    override fun setTimeline(timeline: Timeline) {
        super.setTimeline(timeline)
        this.timeline = timeline
        updateEnd()
    }

    override fun enable(
        configuration: RendererConfiguration,
        formats: Array<out Format>,
        stream: SampleStream,
        positionUs: Long,
        joining: Boolean,
        mayRenderStartOfStream: Boolean,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        updateStream(offsetUs, mediaPeriodId)
        super.enable(configuration, formats, stream, subtitlePositionUs(positionUs, delayMs(), endUs),
            joining, mayRenderStartOfStream, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun replaceStream(
        formats: Array<out Format>,
        stream: SampleStream,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        updateStream(offsetUs, mediaPeriodId)
        super.replaceStream(formats, stream, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun resetPosition(positionUs: Long, sampleStreamIsResetToKeyFrame: Boolean) {
        super.resetPosition(subtitlePositionUs(positionUs, delayMs(), endUs), sampleStreamIsResetToKeyFrame)
    }

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(subtitlePositionUs(positionUs, delayMs(), endUs), elapsedRealtimeUs)
    }

    private fun updateStream(offsetUs: Long, id: MediaSource.MediaPeriodId) {
        this.offsetUs = offsetUs
        periodUid = id.periodUid
        updateEnd()
    }

    private fun updateEnd() {
        val index = periodUid?.let(timeline::getIndexOfPeriod) ?: C.INDEX_UNSET
        val duration = if (index == C.INDEX_UNSET) C.TIME_UNSET else timeline.getPeriod(index, period).durationUs
        // Usa o relógio original no fim do vídeo para não prolongar a reprodução.
        endUs = if (duration == C.TIME_UNSET) Long.MAX_VALUE else offsetUs + duration
    }
}
