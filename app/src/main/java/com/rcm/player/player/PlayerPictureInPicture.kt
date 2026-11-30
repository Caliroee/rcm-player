package com.rcm.player.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.rcm.player.R
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
internal class PlayerPictureInPicture(
    private val activity: PlayerActivity,
    private val player: () -> Player?,
    private val seekSeconds: () -> Int,
) {
    val supported = activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private var sourceRect: Rect? = null
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!activity.isInPictureInPictureMode) return
            val current = player()
            when (Action.entries.firstOrNull { broadcastAction(it) == intent.action }) {
                Action.CLOSE -> activity.finish()
                Action.PLAY -> current?.apply {
                    if (playbackState == Player.STATE_ENDED) seekToDefaultPosition()
                    play()
                }
                Action.PAUSE -> current?.pause()
                Action.PREVIOUS -> current?.takeIf { it.hasPreviousMediaItem() }?.seekToPreviousMediaItem()
                Action.NEXT -> current?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem()
                Action.BACK -> current?.seekRelative(-seekSeconds() * 1_000L)
                Action.FORWARD -> current?.seekRelative(seekSeconds() * 1_000L)
                null -> Unit
            }
        }
    }

    fun register() {
        if (!supported) return
        val filter = IntentFilter().apply { Action.entries.forEach { addAction(broadcastAction(it)) } }
        ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun unregister() {
        if (supported) activity.unregisterReceiver(receiver)
    }

    fun setSourceRect(rect: Rect?): Boolean {
        if (sourceRect == rect) return false
        sourceRect = rect
        return true
    }

    fun canEnter(current: Player): Boolean =
        supported && current.currentMediaItem != null && current.playerError == null &&
            current.videoSize.width > 0 && current.videoSize.height > 0

    fun canAutoEnter(current: Player) =
        canEnter(current) && current.playWhenReady && current.playbackState != Player.STATE_ENDED

    fun update(autoEnter: Boolean) {
        if (supported && !activity.isDestroyed) activity.setPictureInPictureParams(params(autoEnter))
    }

    fun enter(): Boolean {
        val current = player() ?: return false
        if (!canEnter(current)) return false
        return activity.enterPictureInPictureMode(params(autoEnter = false))
    }

    private fun params(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (Build.VERSION.SDK_INT >= 31) builder.setAutoEnterEnabled(autoEnter)
        if (Build.VERSION.SDK_INT >= 33) builder.setCloseAction(remoteAction(Action.CLOSE))
        sourceRect?.let(builder::setSourceRectHint)
        val current = player() ?: return builder.build()
        val size = current.videoSize
        if (size.width > 0 && size.height > 0) {
            val ratio = size.width * size.pixelWidthHeightRatio / size.height
            if (ratio.isFinite() && ratio > 0) {
                // Mantém a proporção dentro dos limites aceitos pelo Android.
                val aspect = when {
                    ratio < 100f / 238f -> Rational(100, 238)
                    ratio > 2.38f -> Rational(238, 100)
                    else -> Rational((ratio * 10_000).roundToInt(), 10_000)
                }
                builder.setAspectRatio(aspect)
            }
        }
        builder.setActions(actions(current))
        return builder.build()
    }

    private fun actions(current: Player): List<RemoteAction> {
        if (current.currentMediaItem == null) return emptyList()
        val transport = if (current.playWhenReady && current.playbackState != Player.STATE_ENDED) {
            Action.PAUSE
        } else {
            Action.PLAY
        }
        val left = buildList {
            if (current.hasPreviousMediaItem()) add(Action.PREVIOUS)
            if (current.isCurrentMediaItemSeekable) add(Action.BACK)
        }
        val right = buildList {
            if (current.hasNextMediaItem()) add(Action.NEXT)
            if (current.isCurrentMediaItemSeekable) add(Action.FORWARD)
        }
        val limit = activity.maxNumPictureInPictureActions
        val sides = listOfNotNull(left.getOrNull(0), right.getOrNull(0), left.getOrNull(1), right.getOrNull(1))
            .take((limit - 1).coerceAtLeast(0))
        return (left.asReversed().filter { it in sides } + transport + right.filter { it in sides })
            .take(limit)
            .map(::remoteAction)
    }

    private fun remoteAction(action: Action): RemoteAction {
        val name = if (action == Action.BACK || action == Action.FORWARD) {
            activity.getString(action.label, seekSeconds())
        } else {
            activity.getString(action.label)
        }
        val intent = Intent(broadcastAction(action)).setPackage(activity.packageName)
        val pending = PendingIntent.getBroadcast(activity, action.ordinal, intent, PendingIntent.FLAG_IMMUTABLE)
        return RemoteAction(Icon.createWithResource(activity, action.icon), name, name, pending)
    }

    private fun broadcastAction(action: Action) = "${activity.packageName}.pip.${action.name}"

    private enum class Action(@StringRes val label: Int, val icon: Int) {
        CLOSE(R.string.player_close_picture_in_picture, android.R.drawable.ic_menu_close_clear_cancel),
        PLAY(R.string.player_play, android.R.drawable.ic_media_play),
        PAUSE(R.string.player_pause, android.R.drawable.ic_media_pause),
        PREVIOUS(R.string.player_previous, android.R.drawable.ic_media_previous),
        NEXT(R.string.player_next, android.R.drawable.ic_media_next),
        BACK(R.string.player_skip_back, android.R.drawable.ic_media_rew),
        FORWARD(R.string.player_skip_forward, android.R.drawable.ic_media_ff),
    }
}
