package com.example.data.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.EnergyRepository
import java.util.concurrent.TimeUnit

class InverterSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = EnergyRepository.getInstance(applicationContext)
        val result = repository.syncFromBackgroundWorker()
        return if (result) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "my_home_dtu_periodic_sync"

        fun schedule(context: Context, enabled: Boolean, requireNetwork: Boolean = true) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(WORK_NAME)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (requireNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED
                )
                .build()

            val request = PeriodicWorkRequestBuilder<InverterSyncWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
