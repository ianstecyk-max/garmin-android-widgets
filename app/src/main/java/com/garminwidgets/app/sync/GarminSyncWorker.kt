package com.garminwidgets.app.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.garminwidgets.app.data.GarminApiException
import com.garminwidgets.app.data.GarminPersonalApiClient
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SecureStore
import com.garminwidgets.app.widget.DashboardWidget
import com.garminwidgets.app.widget.SleepWidget
import com.garminwidgets.app.widget.VitalsWidget
import java.util.concurrent.TimeUnit

class GarminSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SecureStore(applicationContext)
        if (!store.hasApiKey()) {
            updateAllWidgets(applicationContext)
            return Result.success()
        }

        val client = GarminPersonalApiClient(store)
        return try {
            client.fetchLatestSnapshot()
            updateAllWidgets(applicationContext)
            Result.success()
        } catch (e: GarminApiException) {
            val previous = store.getSnapshot() ?: GarminSnapshot()
            store.saveSnapshot(previous.copy(lastError = e.message))
            updateAllWidgets(applicationContext)
            if (e.statusCode == 401 || e.statusCode == 403) {
                Result.failure()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            val previous = store.getSnapshot() ?: GarminSnapshot()
            store.saveSnapshot(previous.copy(lastError = e.message ?: "Sync failed"))
            updateAllWidgets(applicationContext)
            Result.retry()
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            runCatching { DashboardWidget().updateAll(context) }
            runCatching { SleepWidget().updateAll(context) }
            runCatching { VitalsWidget().updateAll(context) }
        }
    }
}

object SyncScheduler {
    private const val PERIODIC_WORK_NAME = "garmin_widgets_periodic_sync"
    private const val IMMEDIATE_WORK_NAME = "garmin_widgets_immediate_sync"

    fun schedulePeriodic(context: Context, intervalMinutes: Long) {
        val safeMinutes = intervalMinutes.coerceAtLeast(15L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<GarminSyncWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun triggerImmediateSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<GarminSyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
