package com.rcm.player.player

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.SurfaceView
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline as MediaTimeline
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.rcm.player.R
import com.rcm.player.RcmApplication
import com.rcm.player.performance.PerformanceProfile
import com.rcm.player.settings.AppSettings
import com.rcm.player.ui.LocalAppTheme
import com.rcm.player.ui.RcmNeon
import java.text.NumberFormat
import kotlinx.coroutines.delay

internal enum class VideoAspect(@StringRes val label: Int) {
    FIT(R.string.player_aspect_fit),
    FILL(R.string.player_aspect_fill),
    CROP(R.string.player_aspect_crop),
    WIDE(R.string.player_aspect_wide),
    CLASSIC(R.string.player_aspect_classic),
    ORIGINAL(R.string.player_aspect_original),
    STRETCH(R.string.player_aspect_stretch);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.name == key } ?: FIT
    }
}

internal enum class VideoOrientation(@StringRes val label: Int) {
    AUTO(R.string.player_orientation_auto), PORTRAIT(R.string.player_orientation_portrait), LANDSCAPE(R.string.player_orientation_landscape);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.name == key } ?: PORTRAIT
    }
}

internal enum class PlayerPanel {
    MORE, AUDIO, SUBTITLES, SPEED, MODES, ORIENTATION, ASPECT, SLEEP, DETAILS, SEGMENT, QUEUE, SUBTITLE_SYNC, VOLUME_BOOST
}

internal data class PlayerUiState(
    val id: String? = null,
    val title: String? = null,
    val duration: Long = 0,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val seekable: Boolean = false,
    val previous: Boolean = false,
    val next: Boolean = false,
    val speed: Float = 1f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    val tracks: Tracks = Tracks.EMPTY,
    val textDisabled: Boolean = false,
    val videoSize: VideoSize = VideoSize.UNKNOWN,
    val failure: PlaybackException? = null,
    val timeline: MediaTimeline = MediaTimeline.EMPTY,
    val currentIndex: Int = 0,
)

private fun Player.readUiState() = PlayerUiState(
    id = currentMediaItem?.mediaId,
    title = mediaMetadata.title?.toString(),
    duration = duration.coerceAtLeast(0),
    playing = isPlaying,
    buffering = playbackState == Player.STATE_BUFFERING,
    seekable = isCurrentMediaItemSeekable,
    previous = hasPreviousMediaItem(),
    next = hasNextMediaItem(),
    speed = playbackParameters.speed,
    repeatMode = repeatMode,
    shuffle = shuffleModeEnabled,
    tracks = currentTracks,
    textDisabled = C.TRACK_TYPE_TEXT in trackSelectionParameters.disabledTrackTypes,
    videoSize = videoSize,
    failure = playerError,
    timeline = currentTimeline,
    currentIndex = currentMediaItemIndex,
)

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerScreen(
    controller: MediaController?,
    settings: AppSettings,
    aspect: VideoAspect,
    orientation: VideoOrientation,
    autoAdvance: Boolean,
    segment: PlaybackSegment?,
    adjustments: PlaybackAdjustments,
    loading: Boolean,
    @StringRes openFailure: Int,
    pipSupported: Boolean,
    pipUiHidden: Boolean,
    onClose: () -> Unit,
    onAspect: (VideoAspect) -> Unit,
    onOrientation: (VideoOrientation) -> Unit,
    onAutoAdvance: (Boolean) -> Unit,
    onTrack: (Int, String?) -> Unit,
    onChooseSubtitle: () -> Unit,
    onAddToQueue: () -> Unit,
    onSegment: (SegmentAction) -> Unit,
    onAdjustment: (PlaybackAdjustment, Int) -> Unit,
    onRetry: (Boolean) -> Unit,
    onOpenOtherPlayer: () -> Unit,
    onSaveFrame: () -> Unit,
    onVideoSurfaceChanged: (SurfaceView?) -> Unit,
    onControlsVisible: (Boolean) -> Unit,
    onPictureInPicture: () -> Unit,
    onVideoBoundsChanged: (Rect?) -> Unit,
) {
    var state by remember(controller) { mutableStateOf(controller?.readUiState() ?: PlayerUiState()) }
    var visible by rememberSaveable { mutableStateOf(true) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf<PlayerPanel?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var zoom by remember(state.id, aspect) { mutableFloatStateOf(1f) }
    var gestureFeedback by remember(state.id) { mutableStateOf<GestureFeedback?>(null) }
    var scrubPosition by remember(state.id) { mutableStateOf<Long?>(null) }
    val scrubbing = scrubPosition != null
    var sleepAt by rememberSaveable { mutableLongStateOf(0L) }
    val failure = state.failure
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val error = if (openFailure != 0) openFailure else failure?.let { playbackErrorLabel(it.errorCode) } ?: 0
    val activity = LocalContext.current as? Activity

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                state = player.readUiState()
            }
        }
        controller?.addListener(listener)
        state = controller?.readUiState() ?: PlayerUiState()
        onDispose { controller?.removeListener(listener) }
    }

    val context = LocalContext.current
    val touchExploration = rememberTouchExploration(context)
    val policy by (context.applicationContext as RcmApplication).performance.state.collectAsStateWithLifecycle()
    LaunchedEffect(touchExploration) {
        if (touchExploration) visible = true
    }
    LaunchedEffect(state.id, state.playing, visible, panel, revision, locked, gestureFeedback, touchExploration, scrubbing) {
        if (!touchExploration && visible && state.playing && panel == null && !locked && gestureFeedback == null && !scrubbing) {
            delay(3_800)
            visible = false
        }
    }
    LaunchedEffect(visible, locked, error, loading, pipUiHidden) {
        onControlsVisible(!pipUiHidden && ((visible && !locked) || error != 0 || loading))
        if (pipUiHidden) {
            panel = null
            gestureFeedback = null
        }
    }
    LaunchedEffect(controller, sleepAt) {
        if (sleepAt > 0) {
            delay((sleepAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            controller?.pause()
            sleepAt = 0L
            visible = true
        }
    }
    BackHandler(enabled = locked && !pipUiHidden) {
        locked = false
        visible = true
    }
    fun showControls() {
        visible = true
        revision++
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (controller != null) {
            VideoSurface(
                controller,
                if (pipUiHidden) VideoAspect.FIT else aspect,
                state.videoSize,
                if (pipUiHidden) 1f else zoom,
                settings,
                onVideoBoundsChanged,
                onVideoSurfaceChanged,
            )
        }
        if (pipUiHidden) return@Box
        if (controller != null) {
            Box(
                Modifier.fillMaxSize().playerGestures(
                    activity = activity,
                    player = controller,
                    settings = settings,
                    locked = locked || error != 0 || loading || panel != null || touchExploration,
                    sensitivity = state.duration,
                    onToggleControls = { if (!locked && error == 0 && !loading) { visible = !visible; revision++ } },
                    onInteraction = ::showControls,
                    onFeedback = { gestureFeedback = it },
                    onZoom = { amount -> zoom = (zoom * amount).coerceIn(1f, 3f); zoom },
                ),
            )
        }

        if (error != 0) {
            PlayerError(
                error, state, settings.preferSoftwareDecoder, onRetry, onOpenOtherPlayer, onClose,
                Modifier.align(Alignment.Center),
            )
        } else {
            if ((loading || state.buffering) && !policy.reduceAnimations) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = playerAccent)
            } else if (loading || state.buffering) {
                Text(stringResource(R.string.phase4_loading_video), Modifier.align(Alignment.Center), color = Color.White)
            }
            if (visible && !locked) {
                Column(
                    Modifier.fillMaxWidth().align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)))
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 5.dp, end = 5.dp, top = 4.dp, bottom = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerAction(PlayerGlyph.BACK, R.string.player_back, onClick = onClose)
                        Text(
                            state.title ?: stringResource(R.string.player_title),
                            modifier = Modifier.weight(1f),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PlayerAction(
                            PlayerGlyph.ROTATE,
                            if (landscape) R.string.player_rotate_portrait else R.string.player_rotate_landscape,
                        ) { onOrientation(if (landscape) VideoOrientation.PORTRAIT else VideoOrientation.LANDSCAPE); showControls() }
                        PlayerAction(PlayerGlyph.MORE, R.string.player_options, enabled = state.id != null) {
                            showControls()
                            panel = PlayerPanel.MORE
                        }
                    }
                }
                if (controller != null && state.id != null) {
                    key(state.id) {
                        PlayerControls(
                            controller, state, settings.seekSeconds,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            onInteraction = ::showControls,
                            onScrub = { scrubPosition = it },
                            onLock = { locked = true; panel = null; visible = false },
                            onPanel = { panel = it; showControls() },
                            onPictureInPicture = onPictureInPicture.takeIf { pipSupported },
                            touchExploration = touchExploration,
                        )
                    }
                }
            }
            val mediaId = state.id
            val scrub = scrubPosition
            if (mediaId != null && scrub != null && state.videoSize.width > 0 && Build.VERSION.SDK_INT >= 27 &&
                policy.effectiveProfile != PerformanceProfile.ECONOMY && !touchExploration
            ) {
                SeekFramePreview(mediaId, scrub, Modifier.align(Alignment.Center))
            }
            if (locked) {
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.safeGestures))
                        .padding(12.dp),
                ) {
                    Surface(color = Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(14.dp)) {
                        PlayerAction(PlayerGlyph.LOCK, R.string.player_unlock) { locked = false; showControls() }
                    }
                }
            }
            gestureFeedback?.let { gesture ->
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                ) {
                    val message = when (gesture) {
                        is GestureFeedback.Seek -> stringResource(R.string.player_gesture_seek, clockTime(gesture.position), clockTime(gesture.duration))
                        is GestureFeedback.Level -> stringResource(gesture.label, gesture.percent)
                        GestureFeedback.Boost -> stringResource(R.string.player_gesture_boost)
                    }
                    Text(message, Modifier.padding(16.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (!pipUiHidden && controller != null && error == 0) {
        panel?.let {
            PlayerMenu(
                panel = it,
                state = state,
                aspect = aspect,
                orientation = orientation,
                autoAdvance = autoAdvance,
                segment = segment?.takeIf { loop -> loop.mediaId == state.id },
                adjustments = adjustments,
                sleepAt = sleepAt,
                player = controller,
                onShow = { panel = it },
                onDismiss = { panel = null; showControls() },
                onAspect = onAspect,
                onOrientation = onOrientation,
                onTrack = onTrack,
                onChooseSubtitle = onChooseSubtitle,
                onAddToQueue = onAddToQueue,
                onSegment = onSegment,
                onAdjustment = onAdjustment,
                onSaveFrame = onSaveFrame,
                onAutoAdvance = onAutoAdvance,
                onSpeed = { controller.setPlaybackSpeed(it) },
                onRepeat = { repeat, shuffle -> controller.repeatMode = repeat; controller.shuffleModeEnabled = shuffle },
                onSleep = { minutes -> sleepAt = if (minutes > 0) SystemClock.elapsedRealtime() + minutes * 60_000L else 0 },
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: MediaController,
    aspect: VideoAspect,
    video: VideoSize,
    zoom: Float,
    settings: AppSettings,
    onVideoBoundsChanged: (Rect?) -> Unit,
    onVideoSurfaceChanged: (SurfaceView?) -> Unit,
) {
    val density = LocalDensity.current
    val reportVideoBounds by rememberUpdatedState(onVideoBoundsChanged)
    val reportSurface by rememberUpdatedState(onVideoSurfaceChanged)
    val boundsListener = remember {
        View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            val source = (view as? PlayerView)?.videoSurfaceView ?: view
            val bounds = Rect()
            reportVideoBounds(bounds.takeIf { source.getGlobalVisibleRect(it) })
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val frameRatio = when (aspect) {
            VideoAspect.WIDE -> 16f / 9f
            VideoAspect.CLASSIC -> 4f / 3f
            else -> null
        }
        val width = when {
            frameRatio != null -> minOf(maxWidth, maxHeight * frameRatio)
            aspect == VideoAspect.ORIGINAL && video.width > 0 -> minOf(maxWidth, with(density) { video.width.toDp() })
            else -> maxWidth
        }
        val height = when {
            frameRatio != null -> width / frameRatio
            aspect == VideoAspect.ORIGINAL && video.height > 0 -> minOf(maxHeight, with(density) { video.height.toDp() })
            else -> maxHeight
        }
        val resize = when (aspect) {
            VideoAspect.FIT, VideoAspect.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            VideoAspect.FILL, VideoAspect.CROP, VideoAspect.WIDE, VideoAspect.CLASSIC -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            VideoAspect.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        }
        AndroidView(
            modifier = Modifier.size(width, height),
            factory = { PlayerView(it).apply {
                useController = false
                setShutterBackgroundColor(AndroidColor.BLACK)
                setEnableComposeSurfaceSyncWorkaround(true)
                addOnLayoutChangeListener(boundsListener)
                videoSurfaceView?.addOnLayoutChangeListener(boundsListener)
                reportSurface(videoSurfaceView as? SurfaceView)
            } },
            onReset = null,
            onRelease = {
                it.player = null
                it.removeOnLayoutChangeListener(boundsListener)
                it.videoSurfaceView?.removeOnLayoutChangeListener(boundsListener)
                reportSurface(null)
                reportVideoBounds(null)
            },
            update = { view ->
                if (view.player !== player) view.player = player
                if (view.resizeMode != resize) view.resizeMode = resize
                view.videoSurfaceView?.let {
                    val scale = if (aspect == VideoAspect.CROP) zoom * 1.12f else zoom
                    it.scaleX = scale
                    it.scaleY = scale
                }
                view.subtitleView?.apply {
                    setApplyEmbeddedStyles(false)
                    setApplyEmbeddedFontSizes(false)
                    setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * settings.subtitleScale)
                    setBottomPaddingFraction(settings.subtitleBottomPadding)
                    setStyle(CaptionStyleCompat(
                        settings.subtitleTextArgb,
                        settings.subtitleBackgroundArgb,
                        AndroidColor.TRANSPARENT,
                        if (settings.subtitleEdgeEnabled) CaptionStyleCompat.EDGE_TYPE_OUTLINE else CaptionStyleCompat.EDGE_TYPE_NONE,
                        AndroidColor.BLACK,
                        null,
                    ))
                }
            },
        )
    }
}

@Composable
@kotlin.OptIn(ExperimentalLayoutApi::class)
private fun PlayerControls(
    player: MediaController,
    state: PlayerUiState,
    seconds: Int,
    modifier: Modifier,
    onInteraction: () -> Unit,
    onScrub: (Long?) -> Unit,
    onLock: () -> Unit,
    onPanel: (PlayerPanel) -> Unit,
    onPictureInPicture: (() -> Unit)?,
    touchExploration: Boolean,
) {
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.safeGestures))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Timeline(player, state.duration, state.seekable, state.playing, touchExploration, onInteraction, onScrub)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            PlayerAction(PlayerGlyph.PREVIOUS, R.string.player_previous, enabled = state.previous) {
                player.seekToPreviousMediaItem(); onInteraction()
            }
            PlayerAction(PlayerGlyph.REWIND, stringResource(R.string.player_skip_back, seconds), enabled = state.seekable) {
                player.seekRelative(-seconds * 1_000L); onInteraction()
            }
            PlayerAction(if (state.playing) PlayerGlyph.PAUSE else PlayerGlyph.PLAY,
                if (state.playing) R.string.player_pause else R.string.player_play,
                highlighted = true,
            ) { if (player.isPlaying) player.pause() else player.play(); onInteraction() }
            PlayerAction(PlayerGlyph.FORWARD, stringResource(R.string.player_skip_forward, seconds), enabled = state.seekable) {
                player.seekRelative(seconds * 1_000L); onInteraction()
            }
            PlayerAction(PlayerGlyph.NEXT, R.string.player_next, enabled = state.next) {
                player.seekToNextMediaItem(); onInteraction()
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            PlayerAction(PlayerGlyph.LOCK, R.string.player_lock, onClick = onLock)
            PlayerAction(PlayerGlyph.ASPECT, R.string.player_aspect, onClick = { onPanel(PlayerPanel.ASPECT) })
            PlayerAction(PlayerGlyph.REPEAT, R.string.player_modes, onClick = { onPanel(PlayerPanel.MODES) })
            if (onPictureInPicture != null) {
                PlayerAction(
                    PlayerGlyph.PIP,
                    R.string.player_picture_in_picture,
                    enabled = state.videoSize.width > 0 && state.videoSize.height > 0,
                    onClick = onPictureInPicture,
                )
            }
            TextButton(onClick = { onPanel(PlayerPanel.SPEED) }) {
                Text(stringResource(R.string.player_speed_value, localizedNumber(state.speed)), color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Timeline(
    player: MediaController,
    duration: Long,
    seekable: Boolean,
    playing: Boolean,
    touchExploration: Boolean,
    onInteraction: () -> Unit,
    onScrub: (Long?) -> Unit,
) {
    var position by remember(player) { mutableLongStateOf(player.currentPosition.coerceAtLeast(0)) }
    var dragged by remember { mutableFloatStateOf(-1f) }
    var remaining by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(player, playing, duration, touchExploration) {
        do {
            position = player.currentPosition.coerceAtLeast(0)
            if (playing) delay(if (touchExploration) 1_000 else 250)
        } while (playing)
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                position = newPosition.positionMs.coerceAtLeast(0)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            onScrub(null)
        }
    }
    val fraction = if (dragged >= 0) dragged else (position.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f)
    val displayPosition = if (dragged >= 0) (dragged * duration).toLong() else position
    val elapsedTime = clockTime(displayPosition)
    val totalTime = clockTime(duration)
    val leftTime = clockTime((duration - displayPosition).coerceAtLeast(0))
    val timelineLabel = stringResource(R.string.phase4_timeline)
    val timelineValue = stringResource(R.string.phase4_timeline_status, elapsedTime, totalTime)
    val elapsedLabel = stringResource(R.string.phase4_elapsed, elapsedTime)
    val timeLabel = if (remaining) stringResource(R.string.phase4_remaining, leftTime)
        else stringResource(R.string.phase4_total, totalTime)
    val timeAction = stringResource(if (remaining) R.string.phase4_show_total else R.string.phase4_show_remaining)
    val slider: @Composable (Modifier) -> Unit = { modifier ->
        Slider(
            value = fraction,
            onValueChange = { fraction ->
                dragged = fraction
                onScrub((fraction * duration).toLong())
            },
            onValueChangeFinished = {
                if (dragged >= 0) player.seekTo((dragged * duration).toLong())
                dragged = -1f
                onScrub(null)
                onInteraction()
            },
            enabled = seekable && duration > 0,
            modifier = modifier.padding(horizontal = 9.dp).semantics {
                contentDescription = timelineLabel
                stateDescription = timelineValue
            },
            colors = SliderDefaults.colors(thumbColor = playerAccent, activeTrackColor = playerAccent, inactiveTrackColor = Color.White.copy(alpha = 0.35f)),
        )
    }
    val elapsed: @Composable () -> Unit = {
        Text(
            elapsedTime, color = Color.White, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clearAndSetSemantics { contentDescription = elapsedLabel },
        )
    }
    val total: @Composable () -> Unit = {
        val toggle = { remaining = !remaining; onInteraction() }
        TextButton(
            onClick = toggle,
            modifier = Modifier.semantics { onClick(label = timeAction, action = null) },
        ) {
            val text = if (remaining) stringResource(R.string.player_time_remaining, leftTime) else totalTime
            Text(
                text, color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clearAndSetSemantics { contentDescription = timeLabel },
            )
        }
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                elapsed()
                total()
            }
            slider(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            elapsed()
            slider(Modifier.weight(1f))
            total()
        }
    }
}

@Composable
private fun rememberTouchExploration(context: android.content.Context): Boolean {
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        enabled = manager?.isTouchExplorationEnabled == true
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

@Composable
private fun PlayerError(
    @StringRes message: Int,
    state: PlayerUiState,
    preferSoftware: Boolean,
    onRetry: (Boolean) -> Unit,
    onOpenOtherPlayer: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val failure = state.failure
    var showDetails by rememberSaveable(failure?.errorCode) { mutableStateOf(false) }
    Column(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(message), color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        if (failure != null) Text(failure.errorCodeName, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        if (failure != null || message != R.string.player_invalid_video) {
            Button(onClick = { onRetry(false) }) { Text(stringResource(R.string.player_try_again)) }
        }
        FlowRow(horizontalArrangement = Arrangement.Center) {
            val decoderIssue = message == R.string.player_codec_error || message == R.string.player_codec_unsupported
            if (decoderIssue && !preferSoftware) {
                TextButton(onClick = { onRetry(true) }) { Text(stringResource(R.string.player_try_software), color = playerAccent) }
            }
            if (failure != null || message == R.string.player_file_unreadable) {
                TextButton(onClick = onOpenOtherPlayer) { Text(stringResource(R.string.player_open_other), color = Color.White) }
            }
            if (failure != null) {
                TextButton(onClick = { showDetails = true }) { Text(stringResource(R.string.player_details), color = Color.White) }
            }
            TextButton(onClick = onClose) { Text(stringResource(R.string.player_back), color = Color.White) }
        }
    }
    if (showDetails && failure != null) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text(stringResource(R.string.player_details)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(failure.errorCodeName, style = MaterialTheme.typography.bodyMedium)
                    PlayerDetails(state)
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetails = false }) { Text(stringResource(R.string.player_close)) }
            },
        )
    }
}

internal fun Player.seekRelative(distance: Long) {
    if (!isCurrentMediaItemSeekable) return
    val limit = duration.takeIf { it > 0 } ?: Long.MAX_VALUE
    seekTo((currentPosition + distance).coerceIn(0, limit))
}

internal fun clockTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1_000
    val hours = seconds / 3_600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val rest = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$rest" else "$minutes:$rest"
}

internal fun localizedNumber(value: Float): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(value)

private val playerAccent: Color
    @Composable get() = if (LocalAppTheme.current.usesRcmPalette) RcmNeon else Color(0xFF9AF0CB)
