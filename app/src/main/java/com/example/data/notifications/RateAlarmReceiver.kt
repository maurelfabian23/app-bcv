package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.example.appContainer
import com.example.data.repository.RefreshStatus
import com.example.data.worker.RateSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receptor de alarmas del sistema (BroadcastReceiver) para ejecutar
 * la sincronización y entrega garantizada de notificaciones en segundo plano,
 * incluso si la aplicación está cerrada o el teléfono en modo Doze.
 */
class RateAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Alarma recibida con acción: $action")

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "appbcv:rate_alarm_receiver_wakelock"
        )?.apply {
            runCatching { acquire(45_000L) }
        }

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                // 2. Conectar con base de datos y preferencias
                val container = context.appContainer
                val settings = container.appPreferences.getSettings()

                // 1. Reprogramar inmediatamente la siguiente alarma para no romper la cadena
                when (action) {
                    RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM -> {
                        RateAlarmScheduler.scheduleBcvAlarm(context, settings)
                    }
                    RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM -> {
                        RateAlarmScheduler.scheduleUsdtAlarm(context, settings)
                    }
                    else -> {
                        RateAlarmScheduler.scheduleAllAlarms(context, settings)
                    }
                }

                val notificationHelper = container.notificationHelper
                val notificationPreferences = container.notificationPreferences
                val repository = container.repository
                val lowDataMode = settings.lowDataMode

                // 3. Sincronizar cotizaciones desde las APIs oficiales. Las suscripciones de subida/bajada
                // las atiende el worker periódico: aquí solo se entrega el reporte programado.
                val refreshResult = repository.refreshRates(
                    fromBackgroundSchedule = true,
                    lowDataMode = lowDataMode,
                    notifyRateChanges = false
                )

                if (refreshResult.status == RefreshStatus.OFFLINE) {
                    // Sin conexión: el reporte se entrega en cuanto vuelva la red (mientras siga vigente).
                    RateSyncWorker.scheduleReportRetry(context, action)
                } else {
                    // 4. Emitir la notificación programada correspondiente (solo con precios frescos)
                    ScheduledReports.deliver(
                        action = action,
                        freshRates = refreshResult.updatedRates,
                        notificationHelper = notificationHelper,
                        notificationPreferences = notificationPreferences
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error procesando alarma en segundo plano: ${e.message}", e)
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "RateAlarmReceiver"
    }
}
