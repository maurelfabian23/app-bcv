package com.example

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.preferences.AppPreferences
import com.example.data.remote.RateApiService
import com.example.data.repository.RateRepository
import com.example.ui.widget.RatesWidget

/**
 * Contenedor de dependencias de la app: una única instancia por proceso de la base de datos, el cliente HTTP,
 * las preferencias, el helper de notificaciones y el repositorio.
 *
 * Lo comparten los ViewModels, el worker de sincronización y los receptores de alarmas, de modo que ya no se
 * crea un cliente OkHttp/Retrofit nuevo en cada sincronización en segundo plano. Todo se crea de forma perezosa.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext ?: context

    val database: AppDatabase by lazy { AppDatabase.getDatabase(appContext) }

    val apiService: RateApiService by lazy { RateApiService.create() }

    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }

    val notificationPreferences: NotificationPreferences by lazy { NotificationPreferences.getInstance(appContext) }

    val appPreferences: AppPreferences by lazy { AppPreferences(appContext) }

    val repository: RateRepository by lazy {
        RateRepository(
            rateDao = database.rateDao(),
            alertDao = database.alertDao(),
            apiService = apiService,
            notificationHelper = notificationHelper,
            notificationPreferences = notificationPreferences,
            // El widget solo lee de Room: se actualiza cuando hay datos nuevos guardados
            onRatesSaved = { RatesWidget.refresh(appContext) }
        )
    }
}

/** Acceso al [AppContainer] desde cualquier contexto (actividad, worker, receptor). */
val Context.appContainer: AppContainer
    get() = (applicationContext as BcvApplication).container
