package com.example.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.AcRepository
import java.util.concurrent.TimeUnit

/**
 * Periodic 15-minute background worker that pulls GET /api/status from the ESP32
 * and pushes updated hardware telemetry (including Tapo wattage and physical-remote
 * changes) into shared DataStore and all active Glance widget instances.
 */
class AcWidgetRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = AcRepository.getInstance(applicationContext)
        repo.refreshStatus(syncWidget = true)
        // Always return success so periodic scheduling continues cleanly on LAN absence
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "croma_ac_widget_periodic_refresh"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<AcWidgetRefreshWorker>(
                15L, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
