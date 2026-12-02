package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettings
import com.example.data.worker.RateSyncWorker
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Pantalla de ajustes: apariencia, ahorro de datos y horarios del segundo plano. Al cambiar un horario
 * reprograma enseguida las alarmas o el trabajo periódico para que el cambio surta efecto sin reiniciar la app.
 */
class SettingsViewModel(
    private val appContext: Context,
    private val appPreferences: AppPreferences
) : ViewModel() {

    val settings: StateFlow<AppSettings> = appPreferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { appPreferences.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setDynamicColor(enabled) }
    }

    fun setLowDataMode(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setLowDataMode(enabled) }
    }

    fun setSyncInterval(minutes: Int) {
        viewModelScope.launch {
            appPreferences.setSyncIntervalMinutes(minutes)
            val applied = appPreferences.getSettings().syncIntervalMinutes
            RateSyncWorker.schedulePeriodicSync(appContext, applied.toLong(), replaceExisting = true)
        }
    }

    fun setBcvReportHour(hour: Int) {
        viewModelScope.launch {
            appPreferences.setBcvReportHour(hour)
            RateAlarmScheduler.scheduleAllAlarms(appContext)
        }
    }

    fun setUsdtStartHour(hour: Int) {
        viewModelScope.launch {
            appPreferences.setUsdtStartHour(hour)
            RateAlarmScheduler.scheduleAllAlarms(appContext)
        }
    }

    fun setUsdtEndHour(hour: Int) {
        viewModelScope.launch {
            appPreferences.setUsdtEndHour(hour)
            RateAlarmScheduler.scheduleAllAlarms(appContext)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { appPreferences.setOnboardingDone(true) }
    }
}
