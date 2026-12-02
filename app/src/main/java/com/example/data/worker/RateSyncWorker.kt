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
import androidx.work.workDataOf
import android.util.Log
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.notifications.ScheduledReports
import com.example.data.repository.RateRepository
import com.example.appContainer
import com.example.data.repository.RefreshStatus
import kotlinx.coroutines.CancellationException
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
            val container = applicationContext.appContainer
            val notificationHelper = container.notificationHelper
            val notificationPreferences = container.notificationPreferences
            val repository = container.repository
            val lowDataMode = container.appPreferences.isLowDataMode()

            // Reintento de un reporte programado cuya alarma sonó sin conexión.
            val reportAction = inputData.getString(KEY_REPORT_ACTION)
            if (reportAction != null) {
                return deliverPendingReport(reportAction, repository, notificationHelper, notificationPreferences, lowDataMode)
            }

            val refreshResult = repository.refreshRates(
                fromBackgroundSchedule = true,
                lowDataMode = lowDataMode
            )
            // Sin conexión o APIs caídas: reintentar con backoff exponencial.
            if (refreshResult.status == RefreshStatus.OFFLINE) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fallo inesperado en la sincronización en segundo plano: ${e.message}", e)
            Result.retry()
        }
    }

    private suspend fun deliverPendingReport(
        action: String,
        repository: RateRepository,
        notificationHelper: NotificationHelper,
        notificationPreferences: NotificationPreferences,
        lowDataMode: Boolean
    ): Result {
        val validUntil = inputData.getLong(KEY_REPORT_VALID_UNTIL, 0L)
        if (System.currentTimeMillis() > validUntil) {
            Log.d(TAG, "Reporte $action descartado: ya no está vigente.")
            return Result.success()
        }

        val refreshResult = repository.refreshRates(
            fromBackgroundSchedule = true,
            lowDataMode = lowDataMode,
            notifyRateChanges = false
        )
        if (refreshResult.status == RefreshStatus.OFFLINE) {
            return if (runAttemptCount >= MAX_REPORT_ATTEMPTS) Result.success() else Result.retry()
        }
        ScheduledReports.deliver(action, refreshResult.updatedRates, notificationHelper, notificationPreferences)
        return Result.success()
    }

    companion object {
        private const val TAG = "RateSyncWorker"
        const val WORK_NAME_PERIODIC ="rate_sync_periodic_work"
        const val WORK_NAME_ONETIME = "rate_sync_onetime_work"
        private const val WORK_NAME_REPORT_RETRY_PREFIX = "rate_report_retry_"

        /** Nombre del trabajo único de reintento para el reporte [action] (uno pendiente por tipo). */
        fun reportRetryWorkName(action: String): String = WORK_NAME_REPORT_RETRY_PREFIX + action

        private const val KEY_REPORT_ACTION = "report_action"
        private const val KEY_REPORT_VALID_UNTIL = "report_valid_until"

        /** Intentos máximos de un reporte pendiente antes de descartarlo. */
        const val MAX_REPORT_ATTEMPTS = 3

        /** Un reporte pendiente deja de tener sentido pasado este tiempo desde que debía sonar la alarma. */
        const val REPORT_VALIDITY_MS = 2L * 60 * 60 * 1000

        /**
         * Programa la entrega de un reporte (BCV o USDT) en cuanto haya conexión, cuando la alarma sonó
         * sin red. Si la red tarda más de [REPORT_VALIDITY_MS], el reporte se descarta.
         */
        fun scheduleReportRetry(context: Context, action: String, now: Long = System.currentTimeMillis()) {
            val request = OneTimeWorkRequestBuilder<RateSyncWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .setInputData(
                    workDataOf(
                        KEY_REPORT_ACTION to action,
                        KEY_REPORT_VALID_UNTIL to now + REPORT_VALIDITY_MS
                    )
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                reportRetryWorkName(action),
                androidx.work.ExistingWorkPolicy.REPLACE,
                request
            )
        }

        /**
         * Programa la sincronización periódica con WorkManager.
         * Requiere conectividad a red. Con `KEEP` no se reinicia el reloj del trabajo en cada arranque;
         * [replaceExisting] aplica un intervalo nuevo elegido en los ajustes (`UPDATE`).
         */
        fun schedulePeriodicSync(
            context: Context,
            intervalMinutes: Long = 30,
            replaceExisting: Boolean = false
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
                if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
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
