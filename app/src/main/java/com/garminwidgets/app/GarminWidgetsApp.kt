package com.garminwidgets.app

import android.app.Application
import com.garminwidgets.app.data.SecureStore
import com.garminwidgets.app.sync.SyncScheduler

class GarminWidgetsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val store = SecureStore(this)
        if (store.hasApiKey()) {
            SyncScheduler.schedulePeriodic(this, store.getSyncIntervalMinutes())
        }
    }
}
