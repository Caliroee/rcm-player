package com.rcm.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSearchTest {
    @Test
    fun normalizesMixedCaseAndPortugueseAccents() {
        val title = normalizeSearch("Gravação De Tela no SÃO PAULO.mp4")

        assertTrue(title.contains(normalizeSearch("gravacao de tela")))
        assertTrue(title.contains(normalizeSearch("são paulo")))
    }

    @Test
    fun keepsFilenamePunctuationAndEmoji() {
        assertEquals("100%_festa [🎬].mp4", normalizeSearch("100%_Féstà [🎬].MP4"))
    }
}
