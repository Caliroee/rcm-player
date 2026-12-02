package com.rcm.player.player

import android.app.KeyguardManager
import android.app.PictureInPictureUiState
import android.content.ClipData
import android.content.ComponentName
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Trace
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.withResumed
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import com.rcm.player.R
import com.rcm.player.RcmApplication
import com.rcm.player.data.VideoItem
import com.rcm.player.settings.AppSettings
import com.rcm.player.ui.RcmTheme
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {
    private val app by lazy { application as RcmApplication }
    private var connection: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)
    private var settings by mutableStateOf(AppSettings())
    private var aspect by mutableStateOf(VideoAspect.FIT)
    private var orientation by mutableStateOf(VideoOrientation.AUTO)
    private var autoAdvance by mutableStateOf(true)
    private var loading by mutableStateOf(true)
    private var openFailure by mutableIntStateOf(0)
    private var segment by mutableStateOf<PlaybackSegment?>(null)
    private var adjustments by mutableStateOf(PlaybackAdjustments())
    private var pipUiHidden by mutableStateOf(false)
    private var pipWasVisible = false
    private var started = false
    private val pictureInPicture by lazy { PlayerPictureInPicture(this, { controller }, { settings.seekSeconds }) }
    private var opening: Job? = null
    private var preparingQueue: Deferred<PlaybackQueue?>? = null
    private var restoreAspect: Job? = null
    private var subtitleRequestId: String? = null
    private var resumeAfterSubtitlePicker = false
    private var queueRequestId: String? = null
    private var resumeAfterQueuePicker = false
    private var keepExistingQueue = false
    private var awaitingTracedFrame = false
    private var videoSurface: SurfaceView? = null
    private var frameJob: Job? = null
    private var pendingFrame: String? = null

    private val saveFrame = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val name = pendingFrame ?: return@registerForActivityResult
        pendingFrame = null
        updatePictureInPicture()
        val file = File(cacheDir, name)
        frameJob = lifecycleScope.launch {
            val saved = try {
                uri != null && withContext(Dispatchers.IO) {
                    file.inputStream().use { input ->
                        contentResolver.openOutputStream(uri)?.use { output -> input.copyTo(output) } != null
                    }
                }
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { file.delete() }
            }
            if (uri != null) announceFrame(if (saved) R.string.player_frame_saved else R.string.player_frame_save_failed)
        }
    }

    private val chooseSubtitle = registerForActivityResult(object : ActivityResultContracts.OpenDocument() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    }) { uri ->
        val expectedId = subtitleRequestId
        subtitleRequestId = null
        val resume = resumeAfterSubtitlePicker
        resumeAfterSubtitlePicker = false
        if (uri == null || expectedId == null) {
            if (resume && expectedId != null) lifecycleScope.launch { resumeAfterPicker(expectedId) }
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            val subtitle = withContext(Dispatchers.IO) {
                val result = readSubtitle(uri)
                if (result != null) runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                result
            }
            if (controller?.currentMediaItem?.mediaId != expectedId) return@launch
            if (subtitle == null) {
                Toast.makeText(this@PlayerActivity, R.string.player_bad_subtitle, Toast.LENGTH_LONG).show()
            } else {
                configure(PlaybackService.AttachSubtitleKey, subtitle.toPreference())
            }
            if (resume) resumeAfterPicker(expectedId)
        }
    }

    private val chooseQueueVideos = registerForActivityResult(object : ActivityResultContracts.OpenMultipleDocuments() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    }) { uris ->
        val expectedId = queueRequestId ?: return@registerForActivityResult
        val resume = resumeAfterQueuePicker
        queueRequestId = null
        resumeAfterQueuePicker = false
        updatePictureInPicture()
        lifecycleScope.launch {
            val chosen = withContext(Dispatchers.IO) { uris.distinct().mapNotNull { resolveItem(it)?.item } }
            lifecycle.withResumed {
                val player = controller?.takeIf { it.currentMediaItem?.mediaId == expectedId } ?: return@withResumed
                val ids = (0 until player.mediaItemCount).mapTo(HashSet()) { player.getMediaItemAt(it).mediaId }
                val additions = chosen.filter { ids.add(it.mediaId) }
                if (additions.isNotEmpty()) player.addMediaItems(additions)
                else if (uris.isNotEmpty()) Toast.makeText(this@PlayerActivity, R.string.player_queue_no_additions, Toast.LENGTH_SHORT).show()
                if (resume) player.play()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keepExistingQueue = savedInstanceState?.getBoolean(ExistingQueueKey) == true
        if (!keepExistingQueue && intent.action == Intent.ACTION_VIEW) {
            tracePlaybackRequest()
            prepareQueue()
        }
        subtitleRequestId = savedInstanceState?.getString(SubtitleRequestKey)
        resumeAfterSubtitlePicker = savedInstanceState?.getBoolean(ResumePickerKey) == true
        queueRequestId = savedInstanceState?.getString(QueueRequestKey)
        pendingFrame = savedInstanceState?.getString(PendingFrameKey)
            ?.takeIf { it.matches(Regex("rcm-frame-[0-9a-f-]{36}\\.png")) }
        resumeAfterQueuePicker = savedInstanceState?.getBoolean(ResumeQueuePickerKey) == true
        autoAdvance = savedInstanceState?.getBoolean(AdvanceStateKey, true) ?: true
        orientation = savedInstanceState?.getString(OrientationStateKey)?.let(VideoOrientation::fromKey) ?: VideoOrientation.AUTO
        pipWasVisible = isInPictureInPictureMode
        pipUiHidden = pipWasVisible
        pictureInPicture.register()
        enableEdgeToEdge()
        setContent {
            RcmTheme(settings) {
                PlayerScreen(
                    controller = controller,
                    settings = settings,
                    aspect = aspect,
                    orientation = orientation,
                    autoAdvance = autoAdvance,
                    loading = loading,
                    openFailure = openFailure,
                    pipSupported = pictureInPicture.supported,
                    pipUiHidden = pipUiHidden,
                    segment = segment,
                    adjustments = adjustments,
                    onClose = ::finish,
                    onAspect = ::changeAspect,
                    onOrientation = ::changeOrientation,
                    onAutoAdvance = ::changeAutoAdvance,
                    onTrack = ::changeTrack,
                    onChooseSubtitle = ::openSubtitlePicker,
                    onAddToQueue = ::openQueuePicker,
                    onSegment = ::changeSegment,
                    onAdjustment = ::changeAdjustment,
                    onRetry = ::retry,
                    onOpenOtherPlayer = ::openOtherPlayer,
                    onSaveFrame = ::exportFrame,
                    onVideoSurfaceChanged = { videoSurface = it },
                    onControlsVisible = ::setSystemBarsVisible,
                    onPictureInPicture = ::enterPictureInPicture,
                    onVideoBoundsChanged = ::updateVideoBounds,
                )
            }
        }
        lifecycleScope.launch {
            app.settingsRepository.settings.collect {
                settings = it
                updatePictureInPicture()
            }
        }
        connect()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action != Intent.ACTION_VIEW || intent.data?.scheme !in PlaybackService.LocalSchemes) return
        setIntent(intent)
        queueRequestId = null
        keepExistingQueue = false
        tracePlaybackRequest()
        prepareQueue()
        controller?.let(::open)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(ExistingQueueKey, controller?.currentMediaItem != null && !loading && openFailure == 0)
        outState.putString(SubtitleRequestKey, subtitleRequestId)
        outState.putBoolean(ResumePickerKey, resumeAfterSubtitlePicker)
        outState.putString(QueueRequestKey, queueRequestId)
        outState.putBoolean(ResumeQueuePickerKey, resumeAfterQueuePicker)
        outState.putString(PendingFrameKey, pendingFrame)
        outState.putBoolean(AdvanceStateKey, autoAdvance)
        outState.putString(OrientationStateKey, orientation.name)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        started = true
        setVideoOutputAvailable(true)
        updateWakeScreen()
        updatePictureInPicture()
    }

    override fun onResume() {
        super.onResume()
        if (!isInPictureInPictureMode) {
            pipWasVisible = false
            pipUiHidden = false
            applyOrientation()
        }
        updateWakeScreen()
        updatePictureInPicture()
    }

    override fun onStop() {
        started = false
        if (!isChangingConfigurations) {
            if (isFinishing || pipDismissed()) {
                // Fechar a janela ou voltar da tela do player encerra também a sessão.
                opening?.cancel()
                preparingQueue?.cancel()
                preparingQueue = null
                closePlayback()
            } else {
                setVideoOutputAvailable(false)
            }
        }
        updateWakeScreen()
        updatePictureInPicture()
        super.onStop()
    }

    override fun onDestroy() {
        controller?.removeListener(playerEvents)
        pictureInPicture.unregister()
        connection?.let(MediaController::releaseFuture)
        connection = null
        controller = null
        videoSurface = null
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val player = controller?.takeIf { !loading && openFailure == 0 && it.playerError == null }
            ?: return super.dispatchKeyEvent(event)
        if (isInPictureInPictureMode || !event.hasNoModifiers()) return super.dispatchKeyEvent(event)
        val command = when (event.keyCode) {
            KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_SPACE -> Player.COMMAND_PLAY_PAUSE
            KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_L -> Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
            else -> return super.dispatchKeyEvent(event)
        }
        if (!player.isCommandAvailable(command)) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_J -> player.seekRelative(-settings.seekSeconds * 1_000L)
                KeyEvent.KEYCODE_L -> player.seekRelative(settings.seekSeconds * 1_000L)
                else -> if (player.playWhenReady) player.pause() else player.play()
            }
        }
        return true
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && canAutoEnterPictureInPicture()) enterPictureInPicture()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipUiHidden = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            pipWasVisible = true
            if (started) setVideoOutputAvailable(true)
        }
        updateWakeScreen()
        updatePictureInPicture()
    }

    @RequiresApi(31)
    override fun onPictureInPictureUiStateChanged(pipState: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(pipState)
        if (Build.VERSION.SDK_INT >= 35 && pipState.isTransitioningToPip) pipUiHidden = true
    }

    private val playerEvents = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            updateWakeScreen()
            updatePictureInPicture()
        }

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = applyOrientation()

        override fun onRenderedFirstFrame() {
            if (!awaitingTracedFrame) return
            awaitingTracedFrame = false
            tracePoint("RCM.playback.firstFrame")
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            restoreAspect?.cancel()
            aspect = VideoAspect.FIT
            restoreAspect = lifecycleScope.launch {
                val choice = app.videoRepository.playback(id)?.aspectRatio
                if (controller?.currentMediaItem?.mediaId == id) aspect = VideoAspect.fromKey(choice)
            }
        }
    }

    private fun connect() {
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, sessionToken).setListener(object : MediaController.Listener {
            override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                if (this@PlayerActivity.controller === controller) readPlaybackAdjustments(extras)
            }

            override fun onDisconnected(controller: MediaController) {
                if (this@PlayerActivity.controller === controller) {
                    controller.removeListener(playerEvents)
                    this@PlayerActivity.controller = null
                    showFailure(R.string.player_connection_failed)
                }
            }
        }).buildAsync()
        connection = future
        future.addListener({
            if (isDestroyed) return@addListener
            val resolved = runCatching { future.get() }.getOrNull()
            if (resolved == null) {
                showFailure(R.string.player_connection_failed)
                return@addListener
            }
            controller = resolved
            readPlaybackAdjustments(resolved.sessionExtras)
            resolved.addListener(playerEvents)
            setVideoOutputAvailable(started || isInPictureInPictureMode)
            if ((keepExistingQueue || intent.action == ResumePlaybackAction) && resolved.currentMediaItem != null) {
                loading = false
                playerEvents.onMediaItemTransition(resolved.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                applyOrientation()
                updateWakeScreen()
                updatePictureInPicture()
            } else open(resolved)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun open(player: MediaController) {
        opening?.cancel()
        loading = true
        openFailure = 0
        player.pause()
        player.clearMediaItems()
        updatePictureInPicture()
        if (preparingQueue == null) prepareQueue()
        val preparation = preparingQueue
        preparingQueue = null
        if (preparation == null) {
            showFailure(R.string.player_invalid_video)
            return
        }
        opening = lifecycleScope.launch {
            val queue = try {
                preparation.await()
            } finally {
                preparation.cancel()
            }
            if (queue == null) {
                showFailure(R.string.player_file_unreadable)
                return@launch
            }
            changeAutoAdvance(autoAdvance)
            player.setMediaItems(queue.items, queue.startIndex, queue.startPositionMs)
            player.prepare()
            if (started) player.play()
            loading = false
            updatePictureInPicture()
        }
    }

    private fun prepareQueue() {
        preparingQueue?.cancel()
        preparingQueue = intent.data?.takeIf { intent.action == Intent.ACTION_VIEW }?.let { uri ->
            lifecycleScope.async(Dispatchers.IO) {
                val preferences = app.settingsRepository.settings.first()
                resolveQueue(uri, preferences)
            }
        }
    }

    private suspend fun resolveItem(uri: Uri): PreparedVideo? {
        val incoming = localPlaybackUri(uri) ?: return null
        val catalog = app.videoRepository.findByUri(incoming)
        val available = when {
            readablePlaybackUri(incoming) -> incoming
            catalog != null -> Uri.parse(catalog.uri).takeIf(::readablePlaybackUri)
            else -> null
        } ?: return null
        val title = catalog?.name ?: displayName(available)
        val knownId = catalog?.uri ?: available.toString()
        val saved = app.videoRepository.playback(knownId)
        val candidates = catalog?.let { app.videoRepository.adjacentSubtitles(it) }.orEmpty()
        val adjacent = findAdjacentSubtitles(available, candidates)
        val manual = ExternalSubtitle.fromPreference(saved?.subtitleTrackId)
            ?.takeIf { readablePlaybackUri(it.uri) }
            ?.configuration(manual = true)
        val subtitles = adjacent.forVideo(title).map { it.configuration() } + listOfNotNull(manual)
        val selected = mediaItem(available, knownId, title, subtitles)
        val position = saved?.positionMs?.takeIf { it > 0L && (saved.durationMs <= 0 || it + 1_500L < saved.durationMs) } ?: C.TIME_UNSET
        return PreparedVideo(selected, catalog, adjacent, position)
    }

    private suspend fun resolveQueue(uri: Uri, preferences: AppSettings): PlaybackQueue? {
        val (selected, catalog, adjacent, position) = resolveItem(uri) ?: return null
        val knownId = selected.mediaId
        val folder = catalog?.let { app.videoRepository.playlist(it, preferences.sort, preferences.ascending) }.orEmpty()
        val selectedIndex = folder.indexOfFirst { it.uri == knownId }
        val items = if (selectedIndex < 0) listOf(selected) else folder.map { other ->
            if (other.uri == knownId) selected else mediaItem(
                Uri.parse(other.uri),
                other.uri,
                other.name,
                adjacent.forVideo(other.name).map { it.configuration() },
            )
        }
        return PlaybackQueue(items, selectedIndex.coerceAtLeast(0), position)
    }

    private data class PreparedVideo(
        val item: MediaItem,
        val catalog: VideoItem?,
        val adjacent: Map<String, List<ExternalSubtitle>>,
        val resumePosition: Long,
    )

    private fun retry(software: Boolean) {
        val player = controller
        if (player == null) {
            loading = true
            openFailure = 0
            connection?.let(MediaController::releaseFuture)
            connect()
        } else if (openFailure != 0) open(player)
        else if (software) {
            player.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
                putBoolean(PlaybackService.RetrySoftwareKey, true)
            })
        } else {
            player.prepare()
            player.play()
        }
    }

    private fun openOtherPlayer() {
        val item = controller?.currentMediaItem
        val source = if (item == null) {
            intent.data
        } else {
            item.requestMetadata.mediaUri?.takeIf { it.scheme == "content" } ?: Uri.parse(item.mediaId)
        }
        val uri = source?.takeIf { it.scheme == "content" }?.let(::localPlaybackUri)
        if (uri == null) {
            Toast.makeText(this, R.string.player_open_other_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(null, uri)
        }
        val chooser = Intent.createChooser(view, getString(R.string.player_open_other)).apply {
            putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(
                ComponentName(this@PlayerActivity, PlayerActivity::class.java),
                ComponentName("com.rcm.player", PlayerActivity::class.java.name),
                ComponentName("com.rcm.player.debug", PlayerActivity::class.java.name),
            ))
        }
        try {
            startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.player_open_other_unavailable, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.player_open_other_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportFrame() {
        if (frameJob?.isActive == true || pendingFrame != null) return
        val surface = videoSurface ?: return announceFrame(R.string.player_frame_capture_failed)
        val id = controller?.currentMediaItem?.mediaId ?: return
        val file = File(cacheDir, "rcm-frame-${UUID.randomUUID()}.png")
        frameJob = lifecycleScope.launch {
            var pickerOpened = false
            try {
                val bitmap = captureVideoFrame(surface) ?: return@launch announceFrame(R.string.player_frame_capture_failed)
                try {
                    withContext(Dispatchers.IO) {
                        file.outputStream().use { output ->
                            if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output)) {
                                throw IOException()
                            }
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || controller?.currentMediaItem?.mediaId != id) return@launch
                pendingFrame = file.name
                controller?.pause()
                updatePictureInPicture()
                saveFrame.launch("RCM-${System.currentTimeMillis()}.png")
                pickerOpened = true
            } catch (_: IOException) {
                announceFrame(R.string.player_frame_save_failed)
            } catch (_: ActivityNotFoundException) {
                announceFrame(R.string.player_frame_save_failed)
            } finally {
                if (!pickerOpened) {
                    pendingFrame = null
                    withContext(NonCancellable + Dispatchers.IO) { file.delete() }
                }
            }
        }
    }

    private fun announceFrame(@StringRes message: Int) {
        if (!isFinishing && !isDestroyed) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun changeAspect(value: VideoAspect) {
        restoreAspect?.cancel()
        aspect = value
        configure(PlaybackService.AspectKey, value.name)
    }

    private fun changeOrientation(value: VideoOrientation) {
        orientation = value
        applyOrientation()
    }

    private fun applyOrientation() {
        if (!started || pipUiHidden || isInPictureInPictureMode) return
        val video = controller?.videoSize ?: return
        val requested = when (orientation) {
            VideoOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            VideoOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            VideoOrientation.AUTO -> when {
                video.width <= 0 || video.height <= 0 -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                video.width * video.pixelWidthHeightRatio > video.height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
        if (requestedOrientation != requested) requestedOrientation = requested
    }

    private fun changeTrack(type: Int, key: String?) = configure(
        if (type == C.TRACK_TYPE_TEXT) PlaybackService.TextKey else PlaybackService.AudioKey,
        playerTrackKey(key),
    )

    private fun changeAutoAdvance(value: Boolean) {
        autoAdvance = value
        controller?.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putBoolean(PlaybackService.AutoAdvanceKey, value)
        })
    }

    private fun configure(key: String, value: String?) {
        val player = controller ?: return
        player.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putString(PlaybackService.MediaKey, player.currentMediaItem?.mediaId)
            putString(key, value)
        })
    }

    private fun openSubtitlePicker() {
        val player = controller ?: return
        subtitleRequestId = player.currentMediaItem?.mediaId ?: return
        resumeAfterSubtitlePicker = player.playWhenReady
        player.pause()
        updatePictureInPicture()
        chooseSubtitle.launch(arrayOf("*/*"))
    }

    private fun openQueuePicker() {
        val player = controller ?: return
        queueRequestId = player.currentMediaItem?.mediaId ?: return
        resumeAfterQueuePicker = player.playWhenReady
        player.pause()
        updatePictureInPicture()
        try {
            chooseQueueVideos.launch(arrayOf("video/*"))
        } catch (_: ActivityNotFoundException) {
            queueRequestId = null
            if (resumeAfterQueuePicker) player.play()
            resumeAfterQueuePicker = false
            updatePictureInPicture()
            Toast.makeText(this, R.string.library_file_picker_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun changeSegment(action: SegmentAction) {
        val player = controller ?: return
        val id = player.currentMediaItem?.mediaId ?: return
        val result = player.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putString(PlaybackService.MediaKey, id)
            putString(PlaybackService.SegmentActionKey, action.name)
            putLong(PlaybackService.SegmentPositionKey, player.currentPosition)
        })
        result.addListener({
            if (!isDestroyed && controller === player && player.currentMediaItem?.mediaId == id &&
                runCatching { result.get().resultCode }.getOrNull() != SessionResult.RESULT_SUCCESS
            ) Toast.makeText(this, R.string.player_segment_invalid, Toast.LENGTH_SHORT).show()
        }, ContextCompat.getMainExecutor(this))
    }

    private fun readSegment(extras: Bundle): PlaybackSegment? {
        val id = extras.getString(PlaybackService.MediaKey) ?: return null
        val start = extras.getLong(PlaybackService.SegmentStartKey, C.TIME_UNSET).takeIf { it >= 0 } ?: return null
        val end = extras.getLong(PlaybackService.SegmentEndKey, C.TIME_UNSET).takeIf { it > start }
        return PlaybackSegment(id, start, end)
    }

    private fun readPlaybackAdjustments(extras: Bundle) {
        segment = readSegment(extras)
        adjustments = PlaybackAdjustments(
            subtitleDelayMs = extras.getInt(PlaybackService.SubtitleDelayKey),
            volumePercent = extras.getInt(PlaybackService.VolumeBoostKey, NormalVolumePercent),
        )
    }

    private fun changeAdjustment(adjustment: PlaybackAdjustment, value: Int) {
        val player = controller ?: return
        val id = player.currentMediaItem?.mediaId ?: return
        val subtitle = adjustment == PlaybackAdjustment.SUBTITLE_SYNC
        val key = if (subtitle) PlaybackService.SubtitleDelayKey else PlaybackService.VolumeBoostKey
        val message = if (subtitle) R.string.player_subtitle_sync_unavailable else R.string.player_volume_boost_unavailable
        val result = player.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putString(PlaybackService.MediaKey, id)
            putInt(key, value)
        })
        result.addListener({
            if (!isDestroyed && controller === player && player.currentMediaItem?.mediaId == id &&
                runCatching { result.get().resultCode }.getOrNull() != SessionResult.RESULT_SUCCESS
            ) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }, ContextCompat.getMainExecutor(this))
    }

    private suspend fun resumeAfterPicker(mediaId: String) = lifecycle.withResumed {
        controller?.takeIf { it.currentMediaItem?.mediaId == mediaId }?.play()
    }

    private fun showFailure(@StringRes message: Int) {
        awaitingTracedFrame = false
        loading = false
        openFailure = message
        updateWakeScreen()
        updatePictureInPicture()
    }

    private fun tracePlaybackRequest() {
        awaitingTracedFrame = Build.VERSION.SDK_INT >= 29 && Trace.isEnabled()
        if (awaitingTracedFrame) tracePoint("RCM.playback.request")
    }

    private fun tracePoint(name: String) {
        Trace.beginSection(name)
        Trace.endSection()
    }

    private fun updateWakeScreen() {
        if (started && !pipUiHidden && !isInPictureInPictureMode && controller?.isPlaying == true) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun canAutoEnterPictureInPicture(): Boolean =
        started && !isFinishing && !isInPictureInPictureMode && settings.autoPictureInPicture &&
            subtitleRequestId == null && queueRequestId == null && pendingFrame == null && !loading && openFailure == 0 &&
            controller?.let(pictureInPicture::canAutoEnter) == true

    private fun updatePictureInPicture() = pictureInPicture.update(canAutoEnterPictureInPicture())

    private fun pipDismissed(): Boolean {
        if (!pipWasVisible && !isInPictureInPictureMode) return false
        // A tela bloqueada também pode parar uma Activity cuja janela PiP ainda existe.
        return getSystemService(PowerManager::class.java)?.isInteractive != false &&
            getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true
    }

    private fun enterPictureInPicture() {
        if (pictureInPicture.enter()) {
            pipUiHidden = true
            pipWasVisible = true
            updateWakeScreen()
        }
    }

    private fun updateVideoBounds(rect: Rect?) {
        if (pictureInPicture.setSourceRect(rect)) updatePictureInPicture()
    }

    private fun setVideoOutputAvailable(available: Boolean) {
        controller?.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putBoolean(PlaybackService.VideoOutputKey, available)
        })
    }

    private fun closePlayback() {
        controller?.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
            putBoolean(PlaybackService.ClosePlaybackKey, true)
        })
    }

    private fun setSystemBarsVisible(visible: Boolean) {
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) insets.show(WindowInsetsCompat.Type.systemBars())
        else insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private const val ExistingQueueKey = "keep_player_queue"
        private const val AdvanceStateKey = "auto_advance"
        private const val OrientationStateKey = "video_orientation"
        private const val SubtitleRequestKey = "subtitle_request"
        private const val ResumePickerKey = "resume_after_subtitle_picker"
        private const val QueueRequestKey = "queue_request"
        private const val ResumeQueuePickerKey = "resume_after_queue_picker"
        private const val PendingFrameKey = "pending_frame"
        internal const val ResumePlaybackAction = "com.rcm.player.RESUME_PLAYBACK"

        fun intent(context: Context, uri: Uri): Intent =
            Intent(context, PlayerActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")

        internal fun resumeIntent(context: Context): Intent =
            Intent(context, PlayerActivity::class.java).setAction(ResumePlaybackAction)
    }
}
