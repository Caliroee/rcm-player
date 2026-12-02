package com.rcm.player.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.rcm.player.RcmApplication
import com.rcm.player.data.PlaybackState
import com.rcm.player.performance.LocalLoadControl
import com.rcm.player.settings.AppSettings
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val app by lazy { application as RcmApplication }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: PlaybackEngine? = null
    private val player get() = checkNotNull(engine).player
    private val session get() = checkNotNull(engine).session
    private var activeId: String? = null
    private var activeHistoryRevision = 0L
    private var activeChoices = VideoChoices()
    private var hasPlayedItem = false
    private var lastDuration = 0L
    private var preferencesReady = false
    private var preferences = AppSettings()
    private var choicesReady = false
    private var videoOutputAvailable = true
    private var autoAdvance = true
    private var segment: PlaybackSegment? = null
    private var segmentEndMessage: PlayerMessage? = null
    private val volumeBoost = SessionVolumeBoost()

    @Volatile
    private var subtitleDelayMs = 0

    private val audioSessionListener = object : AnalyticsListener {
        override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
            val previous = volumeBoost.percent
            volumeBoost.setAudioSession(audioSessionId)
            if (previous != volumeBoost.percent) publishPlaybackAdjustments()
        }
    }

    @Volatile
    private var softwareDecoderPreferred = false
    @Volatile
    private var retryWithSoftware = false

    override fun onCreate() {
        super.onCreate()
        val context = applicationContext
        val codecSelector = MediaCodecSelector { mimeType, secure, tunneling ->
            MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling).sortedBy {
                if (softwareDecoderPreferred || retryWithSoftware) !it.softwareOnly else !it.hardwareAccelerated
            }
        }
        val renderers = SubtitleRenderersFactory(context) { subtitleDelayMs }
            .setMediaCodecSelector(codecSelector)
            .setEnableDecoderFallback(true)
        val localData = DefaultDataSource.Factory(context)
        val playableData = DataSource.Factory { LocalPlaybackDataSource(localData.createDataSource()) }
        val player = ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(playableData))
            .setLoadControl(LocalLoadControl(app.performance.state))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
        val sessionActivity = PendingIntent.getActivity(
            context, 0, PlayerActivity.resumeIntent(context), PendingIntent.FLAG_IMMUTABLE,
        )
        val session = MediaSession.Builder(context, player)
            .setSessionActivity(sessionActivity)
            .setCallback(sessionCallback)
            .build()
        engine = PlaybackEngine(player, session)
        player.addListener(playbackListener)
        player.addAnalyticsListener(audioSessionListener)
        scope.launch {
            app.settingsRepository.settings.collect { updated ->
                preferences = updated
                softwareDecoderPreferred = updated.preferSoftwareDecoder
                preferencesReady = true
                applyTrackSelections()
                enforceBackgroundPreference()
            }
        }
        scope.launch {
            while (true) {
                delay(5_000)
                if (player.isPlaying) {
                    hasPlayedItem = true
                    saveCurrentProgress()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = engine?.session

    override fun onTaskRemoved(rootIntent: Intent?) {
        closePlayback()
    }

    override fun onDestroy() {
        saveCurrentProgress()
        segmentEndMessage?.cancel()
        segmentEndMessage = null
        scope.cancel()
        player.removeListener(playbackListener)
        player.removeAnalyticsListener(audioSessionListener)
        volumeBoost.release()
        session.release()
        player.release()
        engine = null
        super.onDestroy()
    }

    private val playbackListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            app.playbackDiagnostics.record(error.errorCode)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            if (id == activeId) return
            retryWithSoftware = false
            if (segment != null) updateSegment(null)
            activeId = id
            // Só uma nova reprodução pode voltar a preencher o histórico após a limpeza.
            activeHistoryRevision = app.videoRepository.playbackHistoryRevision
            activeChoices = VideoChoices()
            hasPlayedItem = id != null && player.isPlaying
            choicesReady = false
            lastDuration = 0
            applyTrackSelections()
            if (id != null) scope.launch {
                val saved = app.videoRepository.playback(id)
                if (activeId != id || choicesReady) return@launch
                activeChoices = VideoChoices.from(saved)
                choicesReady = true
                applyTrackSelections()
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    val resume = saved?.positionMs?.takeIf { saved.durationMs <= 0 || it + 1_500 < saved.durationMs } ?: 0
                    if (resume > 0 && player.currentPosition < 1_000) player.seekTo(resume)
                }
                val subtitle = ExternalSubtitle.fromPreference(saved?.subtitleTrackId)
                if (subtitle != null && !hasManualSubtitle(subtitle)) {
                    val readable = withContext(Dispatchers.IO) { readablePlaybackUri(subtitle.uri) }
                    if (readable && activeId == id && activeChoices.text == subtitle.toPreference() && !hasManualSubtitle(subtitle)) {
                        attachSubtitle(subtitle)
                    }
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            applyTrackSelections()
            enforceBackgroundPreference()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) hasPlayedItem = true
            else if (segment?.endMs == null || !player.playWhenReady || player.playbackState != Player.STATE_BUFFERING) {
                saveCurrentProgress()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) enforceBackgroundPreference()
            else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                val loop = segment?.takeIf { it.endMs != null && it.mediaId == player.currentMediaItem?.mediaId }
                if (loop != null) {
                    player.seekTo(loop.startMs)
                    player.play()
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val oldId = oldPosition.mediaItem?.mediaId
            if (reason == Player.DISCONTINUITY_REASON_SEEK && oldId == newPosition.mediaItem?.mediaId &&
                segment?.excludes(newPosition.positionMs) == true
            ) updateSegment(null)
            if (oldId == activeId && oldId != newPosition.mediaItem?.mediaId && hasPlayedItem) {
                val position = if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) 0 else oldPosition.positionMs
                saveProgress(oldId, position, lastDuration, activeChoices)
            } else if (oldId == activeId && reason == Player.DISCONTINUITY_REASON_SEEK && hasPlayedItem &&
                !(segment?.endMs != null && segment?.startMs == newPosition.positionMs)
            ) {
                saveCurrentProgress()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) lastDuration = player.duration.coerceAtLeast(0)
            if (playbackState == Player.STATE_ENDED) saveCurrentProgress()
            enforceBackgroundPreference()
        }
    }

    private fun hasManualSubtitle(subtitle: ExternalSubtitle): Boolean =
        player.currentMediaItem?.localConfiguration?.subtitleConfigurations?.any {
            it.id == ManualSubtitleTrack && it.uri == subtitle.uri
        } == true

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val local = controller.uid == Process.myUid()
            if (!local && !session.isMediaNotificationController(controller) && !controller.isTrusted) {
                return MediaSession.ConnectionResult.reject()
            }
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            if (local) {
                return result.setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(ConfigurePlayback).build(),
                ).build()
            }
            return result.setAvailablePlayerCommands(
                Player.Commands.Builder().addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_BACK,
                    Player.COMMAND_SEEK_FORWARD,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                ).build(),
            ).build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (controller.uid != Process.myUid() || customCommand != ConfigurePlayback) {
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_PERMISSION_DENIED))
            }
            if (args.getBoolean(ClosePlaybackKey)) closePlayback()
            if (args.containsKey(VideoOutputKey)) {
                videoOutputAvailable = args.getBoolean(VideoOutputKey)
                enforceBackgroundPreference()
                applyTrackSelections()
            }
            if (args.containsKey(AutoAdvanceKey)) {
                autoAdvance = args.getBoolean(AutoAdvanceKey)
                updateAutomaticAdvance()
            }
            if (args.containsKey(SegmentActionKey)) {
                val result = if (editSegment(args)) SessionResult.RESULT_SUCCESS else SessionResult.RESULT_ERROR_BAD_VALUE
                return Futures.immediateFuture(SessionResult(result))
            }
            if (args.containsKey(SubtitleDelayKey) || args.containsKey(VolumeBoostKey)) {
                val result = if (editPlaybackAdjustment(args)) SessionResult.RESULT_SUCCESS else SessionResult.RESULT_ERROR_BAD_VALUE
                return Futures.immediateFuture(SessionResult(result))
            }
            if (args.getBoolean(RetrySoftwareKey)) {
                retryWithSoftware = true
                player.stop()
                player.prepare()
                player.play()
            }
            if (activeId != null && args.getString(MediaKey) == activeId) {
                if (args.containsKey(AspectKey)) activeChoices = activeChoices.copy(aspect = args.getString(AspectKey))
                if (args.containsKey(AudioKey)) activeChoices = activeChoices.copy(audio = args.getString(AudioKey))
                if (args.containsKey(TextKey)) activeChoices = activeChoices.copy(text = args.getString(TextKey))
                ExternalSubtitle.fromPreference(args.getString(AttachSubtitleKey))?.let(::attachSubtitle)
                choicesReady = true
                applyTrackSelections()
                saveCurrentProgress(includeUnplayed = true)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun editSegment(args: Bundle): Boolean {
        val mediaId = activeId?.takeIf { it == args.getString(MediaKey) } ?: return false
        val action = SegmentAction.entries.firstOrNull { it.name == args.getString(SegmentActionKey) } ?: return false
        if (action == SegmentAction.CLEAR) {
            updateSegment(null)
            return true
        }
        if (!player.isCurrentMediaItemSeekable || player.duration <= PlaybackSegment.MinimumLengthMs) return false
        val position = args.getLong(SegmentPositionKey, C.TIME_UNSET)
        if (position !in 0..player.duration) return false
        val next = when (action) {
            SegmentAction.MARK_START -> PlaybackSegment(mediaId, position)
            SegmentAction.MARK_END -> segment?.takeIf { it.mediaId == mediaId }?.withEnd(position, player.duration) ?: return false
            SegmentAction.CLEAR -> null
        }
        updateSegment(next)
        return true
    }

    private fun updateSegment(value: PlaybackSegment?) {
        segmentEndMessage?.cancel()
        segmentEndMessage = null
        segment = value
        updateAutomaticAdvance()
        publishPlaybackAdjustments()
        val end = value?.endMs ?: return
        segmentEndMessage = player.createMessage { _, _ ->
            if (segment == value && player.currentMediaItem?.mediaId == value.mediaId) player.seekTo(value.startMs)
        }.setLooper(Looper.getMainLooper())
            .setPosition(player.currentMediaItemIndex, end)
            .setDeleteAfterDelivery(false)
            .send()
        if (value.excludes(player.currentPosition)) player.seekTo(value.startMs)
    }

    private fun editPlaybackAdjustment(args: Bundle): Boolean {
        if (activeId == null || args.getString(MediaKey) != activeId) return false
        if (args.containsKey(SubtitleDelayKey)) {
            val delay = args.getInt(SubtitleDelayKey)
            if (!supportsSubtitleDelay(delay) || !player.isCurrentMediaItemSeekable ||
                !player.currentTracks.isTypeSelected(C.TRACK_TYPE_TEXT)
            ) return false
            if (subtitleDelayMs != delay) {
                subtitleDelayMs = delay
                // Descarta legendas calculadas com o relógio anterior.
                player.seekTo(player.currentPosition)
            }
        } else {
            val percent = args.getInt(VolumeBoostKey)
            val hasAudio = player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
            val applied = (hasAudio || percent == NormalVolumePercent) && volumeBoost.apply(player.audioSessionId, percent)
            publishPlaybackAdjustments()
            return applied
        }
        publishPlaybackAdjustments()
        return true
    }

    private fun publishPlaybackAdjustments() {
        session.setSessionExtras(Bundle().apply {
            segment?.let { loop ->
                putString(MediaKey, loop.mediaId)
                putLong(SegmentStartKey, loop.startMs)
                loop.endMs?.let { putLong(SegmentEndKey, it) }
            }
            putInt(SubtitleDelayKey, subtitleDelayMs)
            putInt(VolumeBoostKey, volumeBoost.percent)
        })
    }

    private fun updateAutomaticAdvance() {
        player.setPauseAtEndOfMediaItems(!autoAdvance || segment?.endMs != null)
    }

    private fun closePlayback() {
        saveCurrentProgress()
        player.pause()
        subtitleDelayMs = 0
        volumeBoost.release()
        player.clearMediaItems()
        publishPlaybackAdjustments()
        stopSelf()
    }

    private fun enforceBackgroundPreference() {
        if (videoOutputAvailable || !player.playWhenReady) return
        val noAudio = player.playbackState == Player.STATE_READY && !player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
        if (!preferences.backgroundAudio || noAudio) player.pause()
    }

    private fun attachSubtitle(subtitle: ExternalSubtitle) {
        val item = player.currentMediaItem ?: return
        val local = item.localConfiguration ?: return
        if (subtitle.uri.scheme !in LocalSchemes) return
        activeChoices = activeChoices.copy(text = subtitle.toPreference())
        val subtitles = local.subtitleConfigurations.filterNot { it.id == ManualSubtitleTrack }
        val updated = item.buildUpon().setSubtitleConfigurations(subtitles + subtitle.configuration(manual = true)).build()
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        player.replaceMediaItem(index, updated)
        player.seekTo(index, position)
    }

    private fun applyTrackSelections() {
        val tracks = player.currentTracks
        val current = player.trackSelectionParameters
        val builder = current.buildUpon()
            .setPreferredAudioLanguages(preferences.preferredAudioLanguage, "pt-BR", "pt")
            .setPreferredTextLanguages(preferences.preferredSubtitleLanguage, "pt-BR", "pt")
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !videoOutputAvailable)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !videoOutputAvailable || activeChoices.text == CaptionsOff)
        for (type in intArrayOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT)) {
            val key = if (type == C.TRACK_TYPE_AUDIO) activeChoices.audio else activeChoices.text
            val choices = tracks.choices(type)
            val track = if (key?.startsWith(ExternalPrefix) == true) {
                choices.firstOrNull { it.format.id == ManualSubtitleTrack }
            } else {
                choices.findSavedTrack(key, PlayerTrack::key)
            }
            if (track != null) builder.setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.index))
        }
        val next = builder.build()
        if (next != current) player.trackSelectionParameters = next
    }

    private fun saveCurrentProgress(includeUnplayed: Boolean = false) {
        if (player.playerError != null || (!hasPlayedItem && !includeUnplayed)) return
        val id = activeId ?: return
        if (id != player.currentMediaItem?.mediaId) return
        val duration = player.duration.takeIf { it > 0 } ?: lastDuration
        val position = if (player.playbackState == Player.STATE_ENDED) 0 else player.currentPosition.coerceAtLeast(0)
        if (duration == 0L && !hasPlayedItem && !includeUnplayed) return
        lastDuration = duration
        saveProgress(id, position, duration, activeChoices)
    }

    private fun saveProgress(id: String?, position: Long, duration: Long, choices: VideoChoices) {
        if (!choicesReady || !preferencesReady || preferences.privateMode || id == null) return
        val repository = app.videoRepository
        val revision = activeHistoryRevision
        if (revision != repository.playbackHistoryRevision) return
        writes.launch {
            repository.savePlayback(id, position, duration, revision, choices.audio, choices.text, choices.aspect)
        }
    }

    private class LocalPlaybackDataSource(private val upstream: DataSource) : DataSource by upstream {
        override fun open(dataSpec: DataSpec): Long {
            if (dataSpec.uri.scheme !in LocalSchemes) throw IOException("Unsupported playback URI")
            return upstream.open(dataSpec)
        }
    }

    private data class PlaybackEngine(val player: ExoPlayer, val session: MediaSession)

    private data class VideoChoices(val audio: String? = null, val text: String? = null, val aspect: String? = null) {
        companion object {
            fun from(saved: PlaybackState?) = VideoChoices(saved?.audioTrackId, saved?.subtitleTrackId, saved?.aspectRatio)
        }
    }

    companion object {
        internal val ConfigurePlayback = SessionCommand("com.rcm.player.CONFIGURE_PLAYBACK", Bundle.EMPTY)
        internal const val AutoAdvanceKey = "autoAdvance"
        internal const val MediaKey = "mediaId"
        internal const val SegmentActionKey = "segmentAction"
        internal const val SegmentPositionKey = "segmentPosition"
        internal const val SegmentStartKey = "segmentStart"
        internal const val SegmentEndKey = "segmentEnd"
        internal const val SubtitleDelayKey = "subtitleDelayMs"
        internal const val VolumeBoostKey = "volumeBoostPercent"
        internal const val AspectKey = "aspect"
        internal const val AudioKey = "audio"
        internal const val TextKey = "text"
        internal const val AttachSubtitleKey = "attachSubtitle"
        internal const val RetrySoftwareKey = "softwareRetry"
        internal const val VideoOutputKey = "videoOutput"
        internal const val ClosePlaybackKey = "closePlayback"
        internal const val CaptionsOff = "off"
        internal const val ManualSubtitleTrack = "rcm-external-subtitle"
        internal const val ExternalPrefix = "external:"
        internal val LocalSchemes = setOf("content", "file")
        private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    }
}
