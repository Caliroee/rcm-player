package com.rcm.player

import android.app.Application
import android.os.StrictMode
import com.rcm.player.data.VideoRepository
import com.rcm.player.settings.SettingsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RcmApplication : Application() {
    val settingsRepository by lazy { SettingsRepository(this) }
    val videoRepository by lazy {
        val preferences = settingsRepository.settings
        VideoRepository(
            this,
            preferences.map { it.filterConfig }.distinctUntilChanged(),
            preferences.map { it.useAllFiles }.distinctUntilChanged(),
        )
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedSqlLiteObjects()
                    .penaltyLog()
                    .build(),
            )
        }
    }
}
