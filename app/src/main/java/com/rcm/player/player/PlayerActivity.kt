package com.rcm.player.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.rcm.player.R
import com.rcm.player.RcmApplication
import com.rcm.player.settings.AppSettings
import com.rcm.player.ui.RcmTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    private var opening: Job? = null
    private var restoreAspect: Job? = null
    private var subtitleRequestId: String? = null
    private var resumeAfterSubtitlePicker = false
    private var keepExistingQueue = false

    private val chooseSubtitle = registerForActivityResult(object : ActivityResultContracts.OpenDocument() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    }) { uri ->
        val expectedId = subtitleRequestId
        subtitleRequestId = null
        val resume = resumeAfterSubtitlePicker
        resumeAfterSubtitlePicker = false
        if (uri == null || expectedId == null) {
            if (resume) controller?.play()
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
            if (resume) controller?.play()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keepExistingQueue = savedInstanceState?.getBoolean(ExistingQueueKey) == true
        subtitleRequestId = savedInstanceState?.getString(SubtitleRequestKey)
        resumeAfterSubtitlePicker = savedInstanceState?.getBoolean(ResumePickerKey) == true
        autoAdvance = savedInstanceState?.getBoolean(AdvanceStateKey, true) ?: true
        orientation = savedInstanceState?.getString(OrientationStateKey)?.let(VideoOrientation::fromKey) ?: VideoOrientation.AUTO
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
                    onClose = ::finish,
                    onAspect = ::changeAspect,
                    onOrientation = ::changeOrientation,
                    onAutoAdvance = ::changeAutoAdvance,
                    onTrack = ::changeTrack,
                    onChooseSubtitle = ::openSubtitlePicker,
                    onRetry = ::retry,
                    onControlsVisible = ::setSystemBarsVisible,
                )
            }
        }
        lifecycleScope.launch { app.settingsRepository.settings.collect { settings = it } }
        connect()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        keepExistingQueue = false
        controller?.let(::open)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(ExistingQueueKey, controller?.currentMediaItem != null && !loading && openFailure == 0)
        outState.putString(SubtitleRequestKey, subtitleRequestId)
        outState.putBoolean(ResumePickerKey, resumeAfterSubtitlePicker)
        outState.putBoolean(AdvanceStateKey, autoAdvance)
        outState.putString(OrientationStateKey, orientation.name)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        if (!isChangingConfigurations) controller?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        controller?.removeListener(playerEvents)
        if (isFinishing) controller?.clearMediaItems()
        connection?.let(MediaController::releaseFuture)
        controller = null
        super.onDestroy()
    }

    private val playerEvents = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = updateWakeScreen(isPlaying)

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = applyOrientation()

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
            resolved.addListener(playerEvents)
            if (keepExistingQueue && resolved.currentMediaItem != null) {
                loading = false
                playerEvents.onMediaItemTransition(resolved.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                applyOrientation()
                updateWakeScreen(resolved.isPlaying)
            } else open(resolved)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun open(player: MediaController) {
        opening?.cancel()
        loading = true
        openFailure = 0
        player.pause()
        player.clearMediaItems()
        val request = intent.data?.takeIf { intent.action == Intent.ACTION_VIEW }
        if (request == null) {
            showFailure(R.string.player_invalid_video)
            return
        }
        opening = lifecycleScope.launch {
            val preferences = app.settingsRepository.settings.first()
            val queue = withContext(Dispatchers.IO) { resolveQueue(request, preferences) }
            if (queue == null) {
                showFailure(R.string.player_file_unreadable)
                return@launch
            }
            changeAutoAdvance(autoAdvance)
            player.setMediaItems(queue.items, queue.startIndex, queue.startPositionMs)
            player.prepare()
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) player.play()
            loading = false
        }
    }

    private suspend fun resolveQueue(uri: Uri, preferences: AppSettings): PlaybackQueue? {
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
        val adjacent = findAdjacentSubtitles(available, catalog)
        val manual = ExternalSubtitle.fromPreference(saved?.subtitleTrackId)
            ?.takeIf { readablePlaybackUri(it.uri) }
            ?.configuration(manual = true)
        val subtitles = adjacent.forVideo(title).map { it.configuration() } + listOfNotNull(manual)
        val selected = mediaItem(available, knownId, title, subtitles)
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
        val position = saved?.positionMs?.takeIf { it > 0L && (saved.durationMs <= 0 || it + 1_500L < saved.durationMs) } ?: C.TIME_UNSET
        return PlaybackQueue(items, selectedIndex.coerceAtLeast(0), position)
    }

    private fun retry(software: Boolean) {
        val player = controller
        if (player == null) {
            loading = true
            openFailure = 0
            connection?.let(MediaController::releaseFuture)
            connect()
        } else if (openFailure != 0) open(player)
        else if (software) {
            lifecycleScope.launch { app.settingsRepository.update { it.copy(preferSoftwareDecoder = true) } }
            player.sendCustomCommand(PlaybackService.ConfigurePlayback, Bundle().apply {
                putBoolean(PlaybackService.RetrySoftwareKey, true)
            })
        } else {
            player.prepare()
            player.play()
        }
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
        key,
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
        resumeAfterSubtitlePicker = player.isPlaying
        chooseSubtitle.launch(arrayOf("*/*"))
    }

    private fun showFailure(@StringRes message: Int) {
        loading = false
        openFailure = message
    }

    private fun updateWakeScreen(playing: Boolean) {
        if (playing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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

        fun intent(context: Context, uri: Uri): Intent =
            Intent(context, PlayerActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
    }
}
