package com.example.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import java.util.Calendar

/**
 * Gestor de programación exacta de alarmas del sistema para el envío
 * garantizado de notificaciones en segundo plano:
 * 1. Dólar y Euro BCV: Lunes a Viernes a las 8:00 AM.
 * 2. USDT P2P (referencia): Todos los días cada 2 horas (de 8:00 AM a 10:00 PM).
 */
object RateAlarmScheduler {

    private const val TAG = "RateAlarmScheduler"

    const val ACTION_TRIGGER_BCV_ALARM = "com.example.bcv.ACTION_TRIGGER_BCV_ALARM"
    const val ACTION_TRIGGER_USDT_ALARM = "com.example.bcv.ACTION_TRIGGER_USDT_ALARM"

    const val REQUEST_CODE_BCV = 8001
    const val REQUEST_CODE_USDT = 8002

    /**
     * `true` si el sistema permite alarmas exactas. Desde Android 12 el permiso `SCHEDULE_EXACT_ALARM`
     * puede estar denegado (por defecto lo está desde Android 14); entonces las alarmas se programan
     * como inexactas y pueden retrasarse.
     */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    /** Abre la pantalla del sistema donde el usuario concede las alarmas exactas a la app. */
    fun requestExactAlarmPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Programa o reprograma todas las alarmas periódicas exactas del sistema.
     */
    fun scheduleAllAlarms(context: Context) {
        scheduleBcvAlarm(context)
        scheduleUsdtAlarm(context)
    }

    /**
     * Programa la próxima alarma matutina de BCV (Lunes a Viernes a las 8:00 AM).
     */
    fun scheduleBcvAlarm(context: Context) {
        val nextTriggerTime = calculateNextBcvAlarmTime(System.currentTimeMillis())
        scheduleAlarm(context, ACTION_TRIGGER_BCV_ALARM, REQUEST_CODE_BCV, nextTriggerTime)
        Log.d(TAG, "Próxima alarma BCV programada para: $nextTriggerTime")
    }

    /**
     * Programa la próxima alarma de USDT P2P (cada 2 horas entre las 8:00 AM y las 10:00 PM).
     */
    fun scheduleUsdtAlarm(context: Context) {
        val nextTriggerTime = calculateNextUsdtAlarmTime(System.currentTimeMillis())
        scheduleAlarm(context, ACTION_TRIGGER_USDT_ALARM, REQUEST_CODE_USDT, nextTriggerTime)
        Log.d(TAG, "Próxima alarma USDT programada para: $nextTriggerTime")
    }

    /**
     * Cancela todas las alarmas programadas.
     */
    fun cancelAllAlarms(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAlarm(context, alarmManager, ACTION_TRIGGER_BCV_ALARM, REQUEST_CODE_BCV)
        cancelAlarm(context, alarmManager, ACTION_TRIGGER_USDT_ALARM, REQUEST_CODE_USDT)
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, action: String, requestCode: Int) {
        val intent = Intent(context, RateAlarmReceiver::class.java).apply {
            this.action = action
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
        alarmManager.cancel(pendingIntent)
    }

    private fun scheduleAlarm(
        context: Context,
        action: String,
        requestCode: Int,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, RateAlarmReceiver::class.java).apply {
            this.action = action
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fallo al programar alarma ($action): ${e.message}", e)
        }
    }

    /**
     * Calcula la marca de tiempo (epoch millis) para la próxima alarma de BCV:
     * - Días: Lunes a Viernes exclusivamente.
     * - Hora: 8:00 AM (08:00:00).
     * - Si hoy es fin de semana o ya pasaron las 8:00 AM de un viernes, salta al próximo Lunes a las 8:00 AM.
     */
    fun calculateNextBcvAlarmTime(fromMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Si ya pasaron las 8:00 AM de hoy (o faltan menos de 10 segundos), avanzamos al día siguiente
        if (cal.timeInMillis <= fromMillis + 10_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Si el día objetivo cae en Sábado o Domingo, avanzamos hasta el Lunes
        while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
            cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        ) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return cal.timeInMillis
    }

    /**
     * Calcula la marca de tiempo para la próxima alarma de USDT P2P:
     * - Días: Todos los días (Lunes a Domingo).
     * - Horas válidas: cada 2 horas entre 8:00 AM y 10:00 PM (8, 10, 12, 14, 16, 18, 20, 22).
     * - Período silencioso nocturno: no notificar en la madrugada (después de las 22:00 salta a las 8:00 AM de mañana).
     */
    fun calculateNextUsdtAlarmTime(fromMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
        }

        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val currentMinute = cal.get(Calendar.MINUTE)
        val validHours = intArrayOf(8, 10, 12, 14, 16, 18, 20, 22)

        // Buscar el próximo bloque de hoy
        val nextSlotHour = validHours.firstOrNull { h ->
            h > currentHour || (h == currentHour && currentMinute < 1)
        }

        val target = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (nextSlotHour != null) {
            target.set(Calendar.HOUR_OF_DAY, nextSlotHour)
        } else {
            // Ya pasaron las 10:00 PM (22:00) de hoy: programar para mañana a las 8:00 AM
            target.add(Calendar.DAY_OF_YEAR, 1)
            target.set(Calendar.HOUR_OF_DAY, 8)
        }

        return target.timeInMillis
    }
}
