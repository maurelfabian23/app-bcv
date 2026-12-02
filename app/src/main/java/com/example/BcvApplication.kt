package com.example

import android.app.Application
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.worker.RateSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

        // Programar con los horarios guardados: alarmas exactas del sistema (BCV y USDT P2P) y la
        // sincronización periódica de respaldo con WorkManager. La lectura de DataStore va fuera del hilo principal.
        CoroutineScope(Dispatchers.Default + SupervisorJob()).launch {
            runCatching {
                val settings = container.appPreferences.getSettings()
                RateAlarmScheduler.scheduleAllAlarms(this@BcvApplication, settings)
                RateSyncWorker.schedulePeriodicSync(this@BcvApplication, settings.syncIntervalMinutes.toLong())
            }
        }
    }
}
