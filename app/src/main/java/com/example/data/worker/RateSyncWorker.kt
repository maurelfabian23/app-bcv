package com.example.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.repository.RateRepository
import java.util.concurrent.TimeUnit

/**
 * Worker para sincronización periódica en segundo plano de las tasas de cambio
 * y evaluación de alertas de precio objetivo incluso con la app cerrada.
 */
class RateSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val database = AppDatabase.getDatabase(applicationContext)
            val notificationHelper = NotificationHelper(applicationContext)
            val notificationPreferences = NotificationPreferences(applicationContext)

            val repository = RateRepository(
                rateDao = database.rateDao(),
                alertDao = database.alertDao(),
                notificationHelper = notificationHelper,
                notificationPreferences = notificationPreferences
            )

            val refreshResult = repository.refreshRates(fromBackgroundSchedule = true)
            if (refreshResult.isSuccess) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "rate_sync_periodic_work"
        const val WORK_NAME_ONETIME = "rate_sync_onetime_work"

        /**
         * Programa la sincronización periódica con WorkManager.
         * Requiere conectividad a red.
         */
        fun schedulePeriodicSync(
            context: Context,
            intervalMinutes: Long = 30
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<RateSyncWorker>(
                intervalMinutes.coerceAtLeast(15),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicRequest
            )
        }

        /**
         * Cancela la sincronización periódica en segundo plano.
         */
        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_PERIODIC)
        }

        /**
         * Dispara una sincronización inmediata de una sola vez.
         */
        fun syncImmediately(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val oneTimeRequest = OneTimeWorkRequestBuilder<RateSyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_ONETIME,
                androidx.work.ExistingWorkPolicy.REPLACE,
                oneTimeRequest
            )
        }
    }
}
