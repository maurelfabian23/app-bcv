package com.example.ui.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.AppContainer
import com.example.BcvApplication

/** Fábrica de ViewModels: los construye con las dependencias del [AppContainer]. */
object AppViewModelProvider {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val container = container()
            RatesViewModel(container.repository, container.appPreferences)
        }
        initializer {
            val container = container()
            SettingsViewModel(container.appContext, container.appPreferences)
        }
        initializer {
            ConverterViewModel(container().repository)
        }
        initializer {
            val container = container()
            AlertsViewModel(
                appContext = container.appContext,
                repository = container.repository,
                notificationHelper = container.notificationHelper,
                notificationPreferences = container.notificationPreferences
            )
        }
    }

    private fun CreationExtras.container(): AppContainer =
        (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BcvApplication).container
}
