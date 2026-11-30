package com.rcm.player.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformancePolicyTest {
    private val highCapacity = DeviceCapacity(false, 256, 8, 34)

    @Test
    fun autoChoosesEconomyForLowRamLowHeapOrTwoCores() {
        val devices = listOf(
            highCapacity.copy(lowRam = true),
            highCapacity.copy(memoryClassMb = 128),
            highCapacity.copy(cores = 2),
        )
        devices.forEach { device ->
            val limits = resolvePerformance(PerformanceProfile.AUTO, 0, false, device)
            assertEquals(PerformanceProfile.ECONOMY, limits.effectiveProfile)
            assertEquals(1, limits.thumbnailWorkers)
            assertEquals(1, limits.scannerWorkers)
            assertTrue(limits.reduceAnimations)
        }
    }

    @Test
    fun autoUsesMediaClassAndHeapToChooseHighOnlyWhenCapacityAllows() {
        val high = resolvePerformance(PerformanceProfile.AUTO, 0, false, highCapacity)
        val oldDevice = highCapacity.copy(mediaPerformanceClass = 0)
        val old = resolvePerformance(PerformanceProfile.AUTO, 0, false, oldDevice)
        val ampleHeap = resolvePerformance(PerformanceProfile.AUTO, 0, false, oldDevice.copy(memoryClassMb = 384))
        assertEquals(PerformanceProfile.HIGH, high.effectiveProfile)
        assertEquals(PerformanceProfile.BALANCED, old.effectiveProfile)
        assertEquals(PerformanceProfile.HIGH, ampleHeap.effectiveProfile)
        assertEquals(3, high.thumbnailWorkers)
        assertEquals(2, old.thumbnailWorkers)
        assertFalse(high.reduceAnimations)
    }

    @Test
    fun powerSaverKeepsRequestedProfileForWhenNormalModeResumes() {
        val profile = PerformanceProfile.HIGH
        val saving = resolvePerformance(profile, 0, true, highCapacity)
        val normal = resolvePerformance(profile, 0, false, highCapacity)
        assertEquals(PerformanceProfile.ECONOMY, saving.effectiveProfile)
        assertEquals(10_000, saving.maxVideoBufferMs)
        assertEquals(PerformanceProfile.HIGH, normal.effectiveProfile)
        assertEquals(15_000, normal.maxVideoBufferMs)
    }

    @Test
    fun cacheLimitBoundsManualValuesSeparatelyFromMemory() {
        val device = highCapacity.copy(memoryClassMb = 64)
        val manual = resolvePerformance(PerformanceProfile.HIGH, 4_000, true, device)
        val low = resolvePerformance(PerformanceProfile.HIGH, 3, false, device)
        assertEquals(512, manual.diskCacheLimitMb)
        assertEquals(16, low.diskCacheLimitMb)
        assertEquals(BytesPerMb, manual.memoryCacheBytes.toLong())
        assertTrue(low.memoryCacheBytes.toLong() < 3 * BytesPerMb)
    }
}
