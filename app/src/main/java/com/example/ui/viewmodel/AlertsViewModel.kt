package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import com.example.data.local.RateEntity
import com.example.data.notifications.BatteryOptimizationHelper
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.notifications.RateNotificationSetting
import com.example.data.repository.RateRepository
import com.example.data.worker.RateSyncWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Alertas de precio objetivo, suscripciones de subida/bajada por moneda y estado de los permisos que
 * necesitan los avisos en segundo plano (notificaciones, batería y alarmas exactas).
 */
class AlertsViewModel(
    private val appContext: Context,
    private val repository: RateRepository,
    private val notificationHelper: NotificationHelper,
    private val notificationPreferences: NotificationPreferences
) : ViewModel() {

    val alertsState: StateFlow<List<AlertEntity>> = repository.alertsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /** Tasas guardadas: las pruebas de notificación usan datos reales, nunca precios de ejemplo. */
    private val latestRates: StateFlow<List<RateEntity>> = repository.ratesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val notificationSettings: StateFlow<List<RateNotificationSetting>> = notificationPreferences.settingsFlow

    // Alert actions
    fun createAlert(
        currencyId: String,
        currencyName: String,
        targetPrice: Double,
        direction: AlertDirection,
        note: String
    ) {
        viewModelScope.launch {
            repository.createAlert(currencyId, currencyName, targetPrice, direction, note)
        }
    }

    fun toggleAlert(alert: AlertEntity) {
        viewModelScope.launch {
            repository.toggleAlert(alert)
        }
    }

    fun resetAlert(alert: AlertEntity) {
        viewModelScope.launch {
            repository.resetAlert(alert)
        }
    }

    fun deleteAlert(alert: AlertEntity) {
        viewModelScope.launch {
            repository.deleteAlert(alert)
        }
    }

    // Rate Notification Settings actions
    private fun updateNotificationSetting(
        currencyId: String,
        transform: (RateNotificationSetting) -> RateNotificationSetting
    ) {
        viewModelScope.launch {
            val setting = notificationPreferences.getSettingsSuspend().find { it.currencyId == currencyId }
                ?: return@launch
            notificationPreferences.updateSetting(transform(setting))
        }
    }

    fun toggleCurrencyNotification(currencyId: String) {
        updateNotificationSetting(currencyId) { it.copy(isEnabled = !it.isEnabled) }
    }

    fun toggleNotifyOnRise(currencyId: String) {
        updateNotificationSetting(currencyId) { it.copy(notifyOnRise = !it.notifyOnRise) }
    }

    fun toggleNotifyOnFall(currencyId: String) {
        updateNotificationSetting(currencyId) { it.copy(notifyOnFall = !it.notifyOnFall) }
    }

    fun setNotificationThreshold(currencyId: String, threshold: Double) {
        updateNotificationSetting(currencyId) { it.copy(minPercentThreshold = threshold) }
    }

    fun sendTestNotification(currencyName: String) {
        notificationHelper.sendTestNotification(currencyName)
    }

    /** Prueba del reporte BCV con las tasas reales guardadas (nunca con precios de ejemplo). */
    fun sendTestBcvMorningNotification() {
        val byId = latestRates.value.associateBy { it.currencyId }
        notificationHelper.sendTestBcvMorningNotification(byId["USD_BCV"], byId["EUR_BCV"])
    }

    /** Prueba del reporte USDT P2P con la tasa real guardada. */
    fun sendTestUsdtScheduledNotification() {
        notificationHelper.sendTestUsdtScheduledNotification(latestRates.value.firstOrNull { it.currencyId == "USDT_P2P" })
    }

    fun hasNotificationPermission(): Boolean {
        return notificationHelper.hasNotificationPermission()
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        return BatteryOptimizationHelper.isIgnoringBatteryOptimizations(appContext)
    }

    fun requestIgnoreBatteryOptimizations() {
        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(appContext)
    }

    /** `false` si el sistema no deja programar alarmas exactas (Android 12+): los avisos pueden retrasarse. */
    fun canScheduleExactAlarms(): Boolean {
        return RateAlarmScheduler.canScheduleExactAlarms(appContext)
    }

    fun requestExactAlarmPermission() {
        RateAlarmScheduler.requestExactAlarmPermission(appContext)
    }

    fun rescheduleAllAlarms() {
        viewModelScope.launch { RateAlarmScheduler.scheduleAllAlarms(appContext) }
    }

    /** Reprograma las alarmas y lanza una sincronización inmediata en segundo plano. */
    fun rescheduleAndSyncNow() {
        viewModelScope.launch { RateAlarmScheduler.scheduleAllAlarms(appContext) }
        RateSyncWorker.syncImmediately(appContext)
    }
}
