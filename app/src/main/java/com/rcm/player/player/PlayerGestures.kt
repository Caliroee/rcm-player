package com.rcm.player.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.rcm.player.R
import com.rcm.player.settings.AppSettings
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal sealed interface GestureFeedback {
    data class Seek(val position: Long, val duration: Long) : GestureFeedback
    data class Level(@StringRes val label: Int, val percent: Int) : GestureFeedback
    data object Boost : GestureFeedback
}

private enum class GestureType { UNDECIDED, SEEK, BRIGHTNESS, VOLUME, ZOOM }

internal fun Modifier.playerGestures(
    activity: Activity?,
    player: Player,
    settings: AppSettings,
    locked: Boolean,
    sensitivity: Long,
    onToggleControls: () -> Unit,
    onInteraction: () -> Unit,
    onFeedback: (GestureFeedback?) -> Unit,
    onZoom: (Float) -> Float,
): Modifier {
    return pointerInput(player, settings, locked) {
        if (locked) return@pointerInput
        val environment = this
        detectTapGestures(
            onTap = { onToggleControls() },
            onDoubleTap = if (settings.doubleTapEnabled) { position ->
                val edge = 26.dp.toPx()
                if (position.x >= edge && position.x <= size.width - edge && position.y >= edge && position.y <= size.height - edge) {
                    val seekMs = settings.seekSeconds * 1_000L
                    when {
                        position.x < size.width / 3f -> player.seekRelative(-seekMs)
                        position.x > size.width * 2f / 3f -> player.seekRelative(seekMs)
                        player.playWhenReady -> player.pause()
                        else -> player.play()
                    }
                    onInteraction()
                }
            } else null,
            onLongPress = if (settings.holdSpeedEnabled) ({}) else null,
            onPress = { position ->
                val edge = with(environment) { 26.dp.toPx() }
                if (settings.holdSpeedEnabled && position.x >= edge && position.x <= size.width - edge &&
                    position.y >= edge && position.y <= size.height - edge
                ) coroutineScope {
                    val original = player.playbackParameters
                    var accelerated = false
                    val hold = launch {
                        delay(viewConfiguration.longPressTimeoutMillis)
                        if (player.isPlaying) {
                            accelerated = true
                            player.setPlaybackSpeed(2f)
                            onFeedback(GestureFeedback.Boost)
                        }
                    }
                    try {
                        tryAwaitRelease()
                    } finally {
                        hold.cancel()
                        if (accelerated) {
                            player.playbackParameters = original
                            onFeedback(null)
                        }
                    }
                }
            },
        )
    }.pointerInput(player, settings, locked, sensitivity) {
        if (locked) return@pointerInput
        val host = activity ?: return@pointerInput
        val audio = host.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val edge = 26.dp.toPx()
        awaitEachGesture {
            val initial = awaitFirstDown(requireUnconsumed = false)
            if (initial.position.x < edge || initial.position.x > size.width - edge ||
                initial.position.y < edge || initial.position.y > size.height - edge
            ) return@awaitEachGesture
            var movement = Offset.Zero
            var mode = GestureType.UNDECIDED
            var seekTo = player.currentPosition
            val startPosition = seekTo
            val duration = player.duration
            val seekRange = (duration / 3).coerceIn(20_000L, 120_000L)
            var initialLevel: Float? = null
            var complete = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.none { it.pressed }) {
                        complete = true
                        break
                    }
                    if (settings.pinchZoomEnabled && event.changes.count { it.pressed } > 1 &&
                        (mode == GestureType.UNDECIDED || mode == GestureType.ZOOM)
                    ) {
                        val amount = event.calculateZoom()
                        if (amount.isFinite() && abs(amount - 1f) > 0.001f) {
                            mode = GestureType.ZOOM
                            val zoom = onZoom(amount)
                            onFeedback(GestureFeedback.Level(R.string.player_gesture_zoom, (zoom * 100).roundToInt()))
                            event.changes.forEach { it.consume() }
                        }
                        continue
                    }
                    if (mode == GestureType.ZOOM) continue
                    val pointer = event.changes.firstOrNull { it.id == initial.id } ?: break
                    val delta = pointer.positionChange()
                    if (pointer.isConsumed) break
                    if (delta == Offset.Zero) continue
                    movement += delta
                    if (mode == GestureType.UNDECIDED) {
                        if (movement.getDistance() < viewConfiguration.touchSlop) continue
                        mode = when {
                            abs(movement.x) > abs(movement.y) && settings.swipeSeekEnabled &&
                                duration > 0 && player.isCurrentMediaItemSeekable -> GestureType.SEEK
                            abs(movement.y) > abs(movement.x) && settings.verticalGesturesEnabled ->
                                if (initial.position.x < size.width / 2f) GestureType.BRIGHTNESS else GestureType.VOLUME
                            else -> break
                        }
                    }
                    pointer.consume()
                    when (mode) {
                        GestureType.SEEK -> {
                            val distance = (movement.x.toDouble() / size.width.coerceAtLeast(1) * seekRange).toLong()
                            seekTo = (startPosition + distance).coerceIn(0, duration)
                            onFeedback(GestureFeedback.Seek(seekTo, duration))
                        }
                        GestureType.BRIGHTNESS -> {
                            val start = initialLevel ?: host.windowBrightness().also { initialLevel = it }
                            val value = (start - movement.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                            host.window.attributes = host.window.attributes.apply { screenBrightness = value }
                            onFeedback(GestureFeedback.Level(R.string.player_gesture_brightness, (value * 100).roundToInt()))
                        }
                        GestureType.VOLUME -> {
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val start = initialLevel ?: (audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max).also { initialLevel = it }
                            val value = (start - movement.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max).roundToInt(), 0) }
                            val actual = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
                            onFeedback(GestureFeedback.Level(R.string.player_gesture_volume, actual))
                        }
                        GestureType.ZOOM, GestureType.UNDECIDED -> Unit
                    }
                }
            } finally {
                if (complete && mode == GestureType.SEEK) player.seekTo(seekTo)
                if (mode != GestureType.UNDECIDED) onFeedback(null)
            }
        }
    }
}

private fun Activity.windowBrightness(): Float {
    val level = window.attributes.screenBrightness
    if (level >= 0f) return level
    return Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 127).coerceIn(0, 255) / 255f
}
