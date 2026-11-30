package com.rcm.player.performance

enum class PerformanceProfile { AUTO, ECONOMY, BALANCED, HIGH }

internal data class DeviceCapacity(
    val lowRam: Boolean,
    val memoryClassMb: Int,
    val cores: Int,
    val mediaPerformanceClass: Int,
)

internal data class PerformancePolicy(
    val effectiveProfile: PerformanceProfile,
    val powerSaveMode: Boolean,
    val reduceAnimations: Boolean,
    val thumbnailSizePx: Int,
    val memoryCacheBytes: Int,
    val diskCacheLimitMb: Int,
    val thumbnailWorkers: Int,
    val scannerWorkers: Int,
    val maxVideoBufferMs: Int,
)

internal fun resolvePerformance(
    requested: PerformanceProfile,
    cacheLimitMb: Int,
    powerSaveMode: Boolean,
    capacity: DeviceCapacity,
): PerformancePolicy {
    val effective = when {
        powerSaveMode -> PerformanceProfile.ECONOMY
        requested != PerformanceProfile.AUTO -> requested
        capacity.lowRam || capacity.memoryClassMb < 192 || capacity.cores <= 2 -> PerformanceProfile.ECONOMY
        capacity.cores >= 6 && capacity.memoryClassMb >= 256 &&
            (capacity.mediaPerformanceClass >= 31 || capacity.memoryClassMb >= 384) -> PerformanceProfile.HIGH
        else -> PerformanceProfile.BALANCED
    }
    val limits = when (effective) {
        PerformanceProfile.ECONOMY -> Limits(192, 64, 4, 16, 1, 1, 10_000)
        PerformanceProfile.BALANCED -> Limits(256, 32, 12, 48, 2, 2, 12_000)
        PerformanceProfile.HIGH -> Limits(320, 24, 24, 96, 3, 3, 15_000)
        PerformanceProfile.AUTO -> error("Expected an effective performance profile")
    }
    return PerformancePolicy(
        effectiveProfile = effective,
        powerSaveMode = powerSaveMode,
        reduceAnimations = effective == PerformanceProfile.ECONOMY,
        thumbnailSizePx = limits.thumbnailSizePx,
        memoryCacheBytes = (capacity.memoryClassMb.toLong() * BytesPerMb / limits.memoryDivisor)
            .coerceIn(BytesPerMb, limits.maxMemoryMb * BytesPerMb).toInt(),
        diskCacheLimitMb = if (cacheLimitMb == 0) limits.diskCacheLimitMb else cacheLimitMb.coerceIn(16, 512),
        thumbnailWorkers = limits.thumbnailWorkers,
        scannerWorkers = limits.scannerWorkers,
        maxVideoBufferMs = limits.maxBufferMs,
    )
}

private data class Limits(
    val thumbnailSizePx: Int,
    val memoryDivisor: Int,
    val maxMemoryMb: Int,
    val diskCacheLimitMb: Int,
    val thumbnailWorkers: Int,
    val scannerWorkers: Int,
    val maxBufferMs: Int,
)

internal const val BytesPerMb = 1_048_576L
