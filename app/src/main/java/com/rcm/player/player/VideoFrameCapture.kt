package com.rcm.player.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import kotlinx.coroutines.suspendCancellableCoroutine

private const val MaxFrameSide = 1_920
private val CopyCallback = Handler(Looper.getMainLooper())

internal suspend fun captureVideoFrame(view: SurfaceView): Bitmap? {
    val bounds = view.holder.surfaceFrame
    if (!view.isAttachedToWindow || !view.holder.surface.isValid || bounds.isEmpty) return null
    val scale = minOf(1f, MaxFrameSide.toFloat() / maxOf(bounds.width(), bounds.height()))
    val width = (bounds.width() * scale).toInt().coerceAtLeast(1)
    val height = (bounds.height() * scale).toInt().coerceAtLeast(1)
    return suspendCancellableCoroutine { continuation ->
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(view, bitmap, { result ->
                if (result == PixelCopy.SUCCESS) {
                    continuation.resume(bitmap) { _, unused, _ -> unused?.recycle() }
                } else {
                    bitmap.recycle()
                    continuation.resume(null) { _, _, _ -> }
                }
            }, CopyCallback)
        } catch (_: IllegalArgumentException) {
            bitmap.recycle()
            continuation.resume(null) { _, _, _ -> }
        }
    }
}
