package com.rcm.player.data.diagnostics

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalPlaybackDiagnosticsTest {
    @Test
    fun exportIncludesOnlyTheEventTimeAndTechnicalErrorCode() {
        val output = JSONObject(encodeFailures(listOf(PlaybackFailure(1_234L, 4_003))).toString(Charsets.UTF_8))
        assertEquals(setOf("format", "version", "playbackErrors"), output.keys().asSequence().toSet())
        assertEquals("com.rcm.player.playback-diagnostics", output.getString("format"))
        assertEquals(1, output.getInt("version"))

        val entry = output.getJSONArray("playbackErrors").getJSONObject(0)
        assertEquals(setOf("recordedAt", "errorCode"), entry.keys().asSequence().toSet())
        assertEquals("1970-01-01T00:00:01.234Z", entry.getString("recordedAt"))
        assertEquals(4_003, entry.getInt("errorCode"))
    }
}
