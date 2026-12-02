package com.rcm.player.player

internal enum class SegmentAction { MARK_START, MARK_END, CLEAR }

internal data class PlaybackSegment(val mediaId: String, val startMs: Long, val endMs: Long? = null) {
    fun withEnd(positionMs: Long, durationMs: Long): PlaybackSegment? {
        if (durationMs <= 0 || startMs !in 0 until durationMs) return null
        val end = positionMs.coerceAtMost(durationMs - 1)
        return if (end >= startMs && end - startMs >= MinimumLengthMs) copy(endMs = end) else null
    }

    fun excludes(positionMs: Long): Boolean = endMs?.let { positionMs < startMs || positionMs >= it } ?: false

    companion object {
        const val MinimumLengthMs = 250L
    }
}
