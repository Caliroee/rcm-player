package com.rcm.player.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.filters.SdkSuppress
import org.junit.Assume.assumeNotNull
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
class BaselineProfileGenerator {
    @get:Rule val profile = BaselineProfileRule()

    @Test
    fun startup() = profile.collect(
        packageName = TargetPackage,
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun scrollLibrary() {
        val size = fixtureLibrarySize()
        assumeNotNull(size)
        profile.collect(packageName = TargetPackage, includeInStartupProfile = false) {
            pressHome()
            startActivityAndWait()
            openFixtureLibrary(checkNotNull(size))
            scrollFixtureLibrary()
        }
    }

    @Test
    fun openPlayer() {
        val intent = fixturePlaybackIntent(TargetPackage)
        profile.collect(packageName = TargetPackage, includeInStartupProfile = false) {
            pressHome()
            startActivityAndWait(intent)
            Thread.sleep(2_000)
        }
    }
}
