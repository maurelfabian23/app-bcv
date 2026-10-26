package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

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
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            runCatching {
                NotificationHelper(context) // Asegurar canales creados
                RateAlarmScheduler.scheduleAllAlarms(context)
                Log.d(TAG, "Alarmas reprogramadas exitosamente tras arranque del sistema.")
            }.onFailure { e ->
                Log.e(TAG, "Error reprogramando alarmas tras arranque: ${e.message}", e)
            }
        }
    }

    companion object {
        private const val TAG = "BootCompletedReceiver"
    }
}
