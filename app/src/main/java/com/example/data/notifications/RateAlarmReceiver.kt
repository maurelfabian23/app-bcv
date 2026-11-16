package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.example.data.preferences.AppPreferences
import com.example.data.repository.RateRepository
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
                // 1. Reprogramar inmediatamente la siguiente alarma para no romper la cadena
                when (action) {
                    RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM -> {
                        RateAlarmScheduler.scheduleBcvAlarm(context)
                    }
                    RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM -> {
                        RateAlarmScheduler.scheduleUsdtAlarm(context)
                    }
                    else -> {
                        RateAlarmScheduler.scheduleAllAlarms(context)
                    }
                }

                // 2. Conectar con base de datos y preferencias
                val notificationHelper = NotificationHelper(context)
                val notificationPreferences = NotificationPreferences(context)
                val repository = RateRepository.create(context, notificationHelper, notificationPreferences)
                val lowDataMode = AppPreferences(context).isLowDataMode()

                // 3. Sincronizar cotizaciones desde las APIs oficiales
                val refreshResult = repository.refreshRates(
                    fromBackgroundSchedule = true,
                    lowDataMode = lowDataMode
                )
                // Solo se notifican precios frescos: sin conexión no se envía un valor desactualizado
                // presentado como si fuera actual.
                val updatedRates = refreshResult.updatedRates

                // 4. Emitir la notificación programada correspondiente
                if (notificationHelper.hasNotificationPermission()) {
                    val settings = notificationPreferences.getSettingsSuspend().associateBy { it.currencyId }
                    val ratesMap = updatedRates.associateBy { it.currencyId }

                    when (action) {
                        RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM -> {
                            val usd = ratesMap["USD_BCV"]
                            val eur = ratesMap["EUR_BCV"]
                            val usdEnabled = settings["USD_BCV"]?.isEnabled ?: true
                            val eurEnabled = settings["EUR_BCV"]?.isEnabled ?: true

                            if (usdEnabled || eurEnabled) {
                                notificationHelper.sendBcvMorningNotification(
                                    usdRate = if (usdEnabled) usd else null,
                                    eurRate = if (eurEnabled) eur else null
                                )
                            }
                        }

                        RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM -> {
                            val binance = ratesMap["USDT_BINANCE"]
                            val okx = ratesMap["USDT_OKX"]
                            val binanceEnabled = settings["USDT_BINANCE"]?.isEnabled ?: true
                            val okxEnabled = settings["USDT_OKX"]?.isEnabled ?: true

                            if (binanceEnabled || okxEnabled) {
                                notificationHelper.sendUsdtScheduledNotification(
                                    binanceRate = if (binanceEnabled) binance else null,
                                    okxRate = if (okxEnabled) okx else null
                                )
                            }
                        }
                    }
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
