package com.rcm.player.scan

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rcm.player.RcmApplication
import com.rcm.player.settings.currentMediaAccess
import java.util.concurrent.TimeUnit

class CatalogRescanWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as RcmApplication).videoRepository
        repository.setMediaAccess(applicationContext.currentMediaAccess())
        repository.refresh()
        return if (repository.scanState.value.failed) Result.retry() else Result.success()
    }

    companion object {
        internal fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CatalogRescanWorker>(12, TimeUnit.HOURS)
                .setInitialDelay(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "video-catalog-rescan", ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }
    }
}
