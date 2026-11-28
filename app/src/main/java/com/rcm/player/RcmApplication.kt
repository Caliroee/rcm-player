package com.rcm.player

import android.app.Application
import android.os.StrictMode
import com.rcm.player.data.VideoRepository
import com.rcm.player.settings.SettingsRepository

class RcmApplication : Application() {
    val videoRepository by lazy { VideoRepository(this) }
    val settingsRepository by lazy { SettingsRepository(this) }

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
