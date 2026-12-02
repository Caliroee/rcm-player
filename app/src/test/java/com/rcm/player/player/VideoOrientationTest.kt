package com.rcm.player.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoOrientationTest {
    @Test fun aNewPlayerDefaultsToPortrait() {
        assertEquals(VideoOrientation.PORTRAIT, VideoOrientation.fromKey(null))
        assertEquals(VideoOrientation.PORTRAIT, VideoOrientation.fromKey("unknown"))
    }

    @Test fun restoresManualAndSystemChoicesForTheActivePlayer() {
        assertEquals(VideoOrientation.LANDSCAPE, VideoOrientation.fromKey("LANDSCAPE"))
        assertEquals(VideoOrientation.AUTO, VideoOrientation.fromKey("AUTO"))
    }
}
