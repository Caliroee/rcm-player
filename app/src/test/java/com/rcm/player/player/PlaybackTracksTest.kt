package com.rcm.player.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackTracksTest {
    @Test
    fun removesOnlyTheControllerPrefixBeforeSaving() {
        assertEquals("a0-group:0:srt:pt", playerTrackKey("z4-a0-group:0:srt:pt"))
        assertEquals("text:1::", playerTrackKey("0-text:1::"))
    }

    @Test
    fun preservesNonTrackChoices() {
        assertNull(playerTrackKey(null))
        assertEquals("off", playerTrackKey("off"))
        assertEquals("external:srt:content", playerTrackKey("external:srt:content"))
    }

    @Test
    fun restoresStableAndLegacyKeysAndPreservesExactMatches() {
        val tracks = listOf("text:0:srt:pt", "2-text:0:srt:pt", "text:1:srt:en")
        assertEquals("text:0:srt:pt", tracks.findSavedTrack("text:0:srt:pt") { it })
        assertEquals("text:1:srt:en", tracks.findSavedTrack("z-text:1:srt:en") { it })
        assertEquals("2-text:0:srt:pt", tracks.findSavedTrack("2-text:0:srt:pt") { it })
        assertNull(tracks.findSavedTrack("z-text:2:srt:en") { it })
    }
}
