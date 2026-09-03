package com.example

import android.app.Application
import com.example.data.notifications.NotificationHelper
import com.example.data.worker.RateSyncWorker

/**
 * Clase Application principal que inicializa canales de notificación
 * y asegura la programación de sincronización periódica en segundo plano
 * mediante WorkManager incluso si la aplicación no está en primer plano.
 */
class BcvApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Crear canales de notificación en el arranque del proceso
        runCatching {
            NotificationHelper(this)
        }

        // Programar sincronización periódica en segundo plano
        runCatching {
            RateSyncWorker.schedulePeriodicSync(this, intervalMinutes = 30)
        }
    }
}
