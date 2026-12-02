package com.example.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettings
import java.util.Calendar

/**
 * Gestor de programación exacta de alarmas del sistema para el envío
 * garantizado de notificaciones en segundo plano:
 * 1. Dólar y Euro BCV: Lunes a Viernes a la hora elegida (8:00 AM por defecto).
 * 2. USDT P2P (referencia): Todos los días cada 2 horas dentro de la ventana elegida (8:00 AM a 10:00 PM por defecto).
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
     * Programa o reprograma todas las alarmas periódicas exactas del sistema con los horarios guardados
     * por el usuario en los ajustes.
     */
    suspend fun scheduleAllAlarms(context: Context) {
        scheduleAllAlarms(context, AppPreferences(context).getSettings())
    }

    /** Igual que [scheduleAllAlarms] pero con unos ajustes ya leídos. */
    fun scheduleAllAlarms(context: Context, settings: AppSettings) {
        scheduleBcvAlarm(context, settings)
        scheduleUsdtAlarm(context, settings)
    }

    /**
     * Programa la próxima alarma matutina de BCV (Lunes a Viernes a la hora configurada, 8:00 AM por defecto).
     */
    fun scheduleBcvAlarm(context: Context, settings: AppSettings) {
        val nextTriggerTime = calculateNextBcvAlarmTime(System.currentTimeMillis(), settings.bcvReportHour)
        scheduleAlarm(context, ACTION_TRIGGER_BCV_ALARM, REQUEST_CODE_BCV, nextTriggerTime)
        Log.d(TAG, "Próxima alarma BCV programada para: $nextTriggerTime")
    }

    /**
     * Programa la próxima alarma de USDT P2P (cada 2 horas dentro de la ventana configurada,
     * de 8:00 AM a 10:00 PM por defecto).
     */
    fun scheduleUsdtAlarm(context: Context, settings: AppSettings) {
        val nextTriggerTime = calculateNextUsdtAlarmTime(
            System.currentTimeMillis(),
            settings.usdtStartHour,
            settings.usdtEndHour
        )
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
     * - Hora: [hour] (8:00 AM por defecto).
     * - Si hoy es fin de semana o ya pasó esa hora de un viernes, salta al próximo Lunes a la misma hora.
     */
    fun calculateNextBcvAlarmTime(fromMillis: Long, hour: Int = AppSettings.DEFAULT_BCV_REPORT_HOUR): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Si ya pasó la hora de hoy de hoy (o faltan menos de 10 segundos), avanzamos al día siguiente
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
     * - Horas válidas: cada 2 horas desde [startHour] hasta [endHour] (8, 10, ... 22 por defecto).
     * - Período silencioso nocturno: no notificar fuera de esa ventana (pasada la última hora salta a [startHour] de mañana).
     */
    fun calculateNextUsdtAlarmTime(
        fromMillis: Long,
        startHour: Int = AppSettings.DEFAULT_USDT_START_HOUR,
        endHour: Int = AppSettings.DEFAULT_USDT_END_HOUR
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
        }

        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val currentMinute = cal.get(Calendar.MINUTE)
        val validHours = generateSequence(startHour) { it + 2 }.takeWhile { it <= endHour }.toList()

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
            // Ya pasó la última hora de la ventana de hoy: programar para mañana a la primera hora
            target.add(Calendar.DAY_OF_YEAR, 1)
            target.set(Calendar.HOUR_OF_DAY, startHour)
        }

        return target.timeInMillis
    }
}
