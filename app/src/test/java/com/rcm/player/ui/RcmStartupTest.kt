package com.rcm.player.ui

import androidx.compose.ui.graphics.Color
import com.rcm.player.R
import com.rcm.player.settings.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class RcmStartupTest {
    private val light = StartupPalette(Color(0xFFF8F7F5), RcmObsidian, RcmCrimson)
    private val dark = StartupPalette(RcmObsidian, RcmWhite, RcmCrimson)

    @Test
    fun explicitLightKeepsDarkLettersOnLightCanvasEvenAtNight() {
        for (theme in listOf(AppTheme.RCM_LIGHT, AppTheme.LIGHT)) {
            assertEquals(R.style.Theme_RcmPlayer_Launch_Light, startupWindowTheme(theme))
            assertEquals(light, startupPalette(theme, darkSystem = true))
            assertEquals(light, startupPalette(theme, darkSystem = false))
        }
    }

    @Test
    fun automaticThemesFollowSystemAppearance() {
        for (theme in listOf(AppTheme.SYSTEM, AppTheme.DYNAMIC)) {
            assertEquals(R.style.Theme_RcmPlayer_Launch_System, startupWindowTheme(theme))
            assertEquals(light, startupPalette(theme, darkSystem = false))
            assertEquals(dark, startupPalette(theme, darkSystem = true))
        }
    }

    @Test
    fun switchingAwayFromLightRestoresDefaultLaunchWindow() {
        for (theme in listOf(AppTheme.RCM_DARK, AppTheme.DARK, AppTheme.AMOLED)) {
            assertEquals(0, startupWindowTheme(theme))
            assertEquals(dark, startupPalette(theme, darkSystem = false))
        }
    }

    @Test
    fun brandImpactKeepsTheNativeDarkBackgroundInBothSystemModes() {
        val theme = AppTheme.RCM_BRAND_IMPACT
        assertEquals(0, startupWindowTheme(theme))
        val impact = StartupPalette(RcmObsidian, RcmCrimson, RcmNeon)
        assertEquals(impact, startupPalette(theme, darkSystem = true))
        assertEquals(impact, startupPalette(theme, darkSystem = false))
    }
}
