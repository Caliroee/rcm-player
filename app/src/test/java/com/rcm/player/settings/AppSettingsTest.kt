package com.rcm.player.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test
    fun keepsSupportedPreferences() {
        val settings = AppSettings(seekSeconds = 20, subtitleScale = 1.5f, preferredAudioLanguage = "en")
        assertEquals(settings, settings.validated())
    }

    @Test
    fun clampsNumbersAndRecoversMissingLanguages() {
        val settings = AppSettings(
            seekSeconds = -3,
            subtitleScale = Float.POSITIVE_INFINITY,
            subtitleBottomPadding = 0.9f,
            preferredAudioLanguage = " ",
            preferredSubtitleLanguage = " en ",
        ).validated()

        assertEquals(1, settings.seekSeconds)
        assertEquals(1f, settings.subtitleScale, 0f)
        assertEquals(0.45f, settings.subtitleBottomPadding, 0f)
        assertEquals("pt-BR", settings.preferredAudioLanguage)
        assertEquals("en", settings.preferredSubtitleLanguage)
    }
}
