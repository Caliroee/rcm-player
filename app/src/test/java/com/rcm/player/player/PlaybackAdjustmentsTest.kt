package com.rcm.player.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAdjustmentsTest {
    @Test fun subtitleDelayChangesOnlyTheTextClock() {
        assertEquals(2_500_000L, subtitlePositionUs(3_000_000L, 500, 10_000_000L))
        assertEquals(3_500_000L, subtitlePositionUs(3_000_000L, -500, 10_000_000L))
        assertEquals(3_000_000L, subtitlePositionUs(3_000_000L, 0, 10_000_000L))
    }

    @Test fun subtitleDelayDoesNotExtendPlaybackPastTheEnd() {
        assertEquals(10_000_000L, subtitlePositionUs(10_000_000L, 5_000, 10_000_000L))
        assertEquals(-500_000L, subtitlePositionUs(0, 500, Long.MAX_VALUE))
    }

    @Test fun acceptsOnlySubtitleStepValuesWithinTheRange() {
        assertTrue(supportsSubtitleDelay(-5_000))
        assertTrue(supportsSubtitleDelay(0))
        assertTrue(supportsSubtitleDelay(5_000))
        assertFalse(supportsSubtitleDelay(249))
        assertFalse(supportsSubtitleDelay(5_250))
    }

    @Test fun mapsNormalAndDoubleAmplitudeToMillibels() {
        assertEquals(0, targetGainMb(100))
        assertEquals(352, targetGainMb(150))
        assertEquals(602, targetGainMb(200))
    }
}
