package com.rcm.player.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSegmentTest {
    private val start = PlaybackSegment("sample", 1_000)

    @Test fun rejectsMissingDurationReversedAndShortEnds() {
        assertNull(start.withEnd(2_000, 0))
        assertNull(start.withEnd(500, 3_000))
        assertNull(start.withEnd(1_249, 3_000))
        assertEquals(1_250L, start.withEnd(1_250, 3_000)?.endMs)
    }

    @Test fun endAtDurationRemainsInsideTheVideo() {
        assertEquals(2_999L, start.withEnd(3_000, 3_000)?.endMs)
        assertNull(start.withEnd(1_250, 1_250))
    }

    @Test fun seekingOutsideClearsOnlyACompletedSegment() {
        assertFalse(start.excludes(0))
        val loop = requireNotNull(start.withEnd(2_000, 3_000))
        assertTrue(loop.excludes(999))
        assertFalse(loop.excludes(1_000))
        assertFalse(loop.excludes(1_999))
        assertTrue(loop.excludes(2_000))
    }
}
