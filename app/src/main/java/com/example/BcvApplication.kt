package com.example

import android.app.Application
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.worker.RateSyncWorker

/**
 * Clase Application principal que inicializa canales de notificación
 * y asegura la programación de sincronización periódica en segundo plano
 * mediante AlarmManager (notificaciones exactas a las 8 AM y cada 2 horas)
 * y WorkManager incluso si la aplicación no está en primer plano.
 */
class BcvApplication : Application() {

    /** Dependencias compartidas de toda la app (ver [AppContainer]). */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()

        // Crear canales de notificación en el arranque del proceso
        runCatching {
            container.notificationHelper
        }

        // Programar alarmas exactas del sistema (BCV 8:00 AM y USDT cada 2 horas de 8 AM a 10 PM)
        runCatching {
            RateAlarmScheduler.scheduleAllAlarms(this)
        }

        // Programar sincronización periódica de respaldo con WorkManager
        runCatching {
            RateSyncWorker.schedulePeriodicSync(this, intervalMinutes = 30)
        }
    }
}
