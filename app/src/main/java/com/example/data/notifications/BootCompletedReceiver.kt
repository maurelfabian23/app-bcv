package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receptor que restablece la programación de alarmas tras reiniciar el teléfono
 * o actualizar la aplicación.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d(TAG, "Reinicio o actualización detectada: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON" ||
            action == ACTION_EXACT_ALARM_PERMISSION_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching {
                    NotificationHelper(context) // Asegurar canales creados
                    RateAlarmScheduler.scheduleAllAlarms(context)
                    Log.d(TAG, "Alarmas reprogramadas exitosamente tras arranque del sistema.")
                }.onFailure { e ->
                    Log.e(TAG, "Error reprogramando alarmas tras arranque: ${e.message}", e)
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootCompletedReceiver"

        /** El usuario concedió o revocó el permiso de alarmas exactas (Android 12+): hay que reprogramar. */
        private const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}
