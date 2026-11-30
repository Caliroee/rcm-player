package com.rcm.player.performance

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.rcm.player.settings.AppSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal class PerformanceController(context: Context, preferences: Flow<AppSettings>) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val capacity = DeviceCapacity(
        lowRam = activityManager?.isLowRamDevice == true,
        memoryClassMb = activityManager?.memoryClass ?: 64,
        cores = Runtime.getRuntime().availableProcessors(),
        mediaPerformanceClass = if (Build.VERSION.SDK_INT >= 31) Build.VERSION.MEDIA_PERFORMANCE_CLASS else 0,
    )
    private val powerSave = MutableStateFlow(powerManager?.isPowerSaveMode == true)
    private val thumbnails = WorkDispatchers()
    private val metadata = WorkDispatchers()

    val state: StateFlow<PerformancePolicy> = combine(
        preferences.map { it.performanceProfile to it.thumbnailCacheLimitMb }.distinctUntilChanged(),
        powerSave,
    ) { (profile, limit), saving ->
        resolvePerformance(profile, limit, saving, capacity)
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        resolvePerformance(PerformanceProfile.AUTO, 0, powerSave.value, capacity),
    )

    init {
        ContextCompat.registerReceiver(
            context.applicationContext,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    powerSave.value = powerManager?.isPowerSaveMode == true
                }
            },
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        powerSave.value = powerManager?.isPowerSaveMode == true
    }

    fun thumbnailDispatcher(): CoroutineDispatcher = thumbnails.forWorkers(state.value.thumbnailWorkers)

    fun scannerDispatcher(): CoroutineDispatcher = metadata.forWorkers(state.value.scannerWorkers)
}

// Os limites menores compartilham a fila de nível superior durante a troca de perfil.
private class WorkDispatchers {
    private val high = Dispatchers.IO.limitedParallelism(3)
    private val balanced = high.limitedParallelism(2)
    private val economy = balanced.limitedParallelism(1)

    fun forWorkers(workers: Int): CoroutineDispatcher = when (workers) {
        1 -> economy
        2 -> balanced
        else -> high
    }
}
