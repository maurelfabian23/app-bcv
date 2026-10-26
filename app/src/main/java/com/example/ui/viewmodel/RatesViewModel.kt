package com.example.ui.viewmodel

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.RateEntity
import com.example.data.notifications.BatteryOptimizationHelper
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.notifications.RateNotificationSetting
import com.example.data.repository.RateRepository
import com.example.data.worker.RateSyncWorker
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round

enum class TimeframeOption(val label: String, val days: Int) {
    DAYS_7("7D", 7),
    DAYS_15("15D", 15),
    DAYS_30("30D", 30),
    DAYS_60("60D", 60)
}

data class ConverterState(
    val amountInput: String = "100",
    val sourceCurrencyId: String = "USD_BCV", // "VES" or rate currencyId
    val targetCurrencyId: String = "VES",
    val convertedAmount: Double = 6580.0,
    val exchangeRateUsed: Double = 65.80,
    val lastUpdatedTimestamp: Long = System.currentTimeMillis()
)

class RatesViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    val notificationHelper = NotificationHelper(application)
    val notificationPreferences = NotificationPreferences(application)

    private val repository = RateRepository(
        rateDao = database.rateDao(),
        alertDao = database.alertDao(),
        notificationHelper = notificationHelper,
        notificationPreferences = notificationPreferences
    )

    val ratesState: StateFlow<List<RateEntity>> = repository.ratesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val alertsState: StateFlow<List<AlertEntity>> = repository.alertsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val notificationSettings: StateFlow<List<RateNotificationSetting>> = notificationPreferences.settingsFlow

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastRefreshTimestamp = MutableStateFlow(System.currentTimeMillis())
    val lastRefreshTimestamp: StateFlow<Long> = _lastRefreshTimestamp.asStateFlow()

    // Chart Screen State
    private val _selectedChartCurrencyId = MutableStateFlow("USD_BCV")
    val selectedChartCurrencyId: StateFlow<String> = _selectedChartCurrencyId.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(TimeframeOption.DAYS_30)
    val selectedTimeframe: StateFlow<TimeframeOption> = _selectedTimeframe.asStateFlow()

    private val _chartHistoryData = MutableStateFlow<List<HistoricalRateEntity>>(emptyList())
    val chartHistoryData: StateFlow<List<HistoricalRateEntity>> = _chartHistoryData.asStateFlow()

    // Offline Converter State
    private val _converterState = MutableStateFlow(ConverterState())
    val converterState: StateFlow<ConverterState> = _converterState.asStateFlow()

    // Preferences
    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _lowDataMode = MutableStateFlow(true)
    val lowDataMode: StateFlow<Boolean> = _lowDataMode.asStateFlow()

    init {
        viewModelScope.launch {
            repository.initializeDefaultDataIfNeeded()
            loadHistoryForCurrentChart()
            refreshRates(silent = true)
            RateSyncWorker.schedulePeriodicSync(getApplication(), intervalMinutes = 30)
            RateAlarmScheduler.scheduleAllAlarms(getApplication())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
    }

    fun toggleLowDataMode() {
        _lowDataMode.value = !_lowDataMode.value
    }

    fun refreshRates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _isRefreshing.value = true
            _errorMessage.value = null

            val result = repository.refreshRates()
            if (result.isSuccess) {
                _lastRefreshTimestamp.value = System.currentTimeMillis()
                loadHistoryForCurrentChart()
                updateConverterCalculation()
            } else {
                if (!silent) {
                    _errorMessage.value = "Modo sin conexión: mostrando últimos datos guardados."
                }
            }
            _isRefreshing.value = false
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // Chart actions
    fun selectChartCurrency(currencyId: String) {
        _selectedChartCurrencyId.value = currencyId
        loadHistoryForCurrentChart()
    }

    fun selectTimeframe(timeframe: TimeframeOption) {
        _selectedTimeframe.value = timeframe
        loadHistoryForCurrentChart()
    }

    private fun loadHistoryForCurrentChart() {
        viewModelScope.launch {
            val days = _selectedTimeframe.value.days
            val sinceTimestamp = System.currentTimeMillis() - (days.toLong() * 24 * 60 * 60 * 1000)
            val history = repository.getHistorySince(_selectedChartCurrencyId.value, sinceTimestamp)
            _chartHistoryData.value = history
        }
    }

    // Converter actions
    fun setConverterInput(amount: String) {
        _converterState.value = _converterState.value.copy(amountInput = amount)
        updateConverterCalculation()
    }

    fun setConverterSourceCurrency(currencyId: String) {
        val currentTarget = _converterState.value.targetCurrencyId
        val newTarget = if (currencyId == currentTarget) {
            if (currencyId == "VES") "USD_BCV" else "VES"
        } else {
            currentTarget
        }
        _converterState.value = _converterState.value.copy(
            sourceCurrencyId = currencyId,
            targetCurrencyId = newTarget
        )
        updateConverterCalculation()
    }

    fun setConverterTargetCurrency(currencyId: String) {
        val currentSource = _converterState.value.sourceCurrencyId
        val newSource = if (currencyId == currentSource) {
            if (currencyId == "VES") "USD_BCV" else "VES"
        } else {
            currentSource
        }
        _converterState.value = _converterState.value.copy(
            sourceCurrencyId = newSource,
            targetCurrencyId = currencyId
        )
        updateConverterCalculation()
    }

    fun swapConverterCurrencies() {
        val current = _converterState.value
        _converterState.value = current.copy(
            sourceCurrencyId = current.targetCurrencyId,
            targetCurrencyId = current.sourceCurrencyId
        )
        updateConverterCalculation()
    }

    fun addPresetToConverter(increment: Double) {
        val currentVal = _converterState.value.amountInput.toDoubleOrNull() ?: 0.0
        val newVal = currentVal + increment
        _converterState.value = _converterState.value.copy(
            amountInput = if (newVal % 1.0 == 0.0) newVal.toLong().toString() else String.format(Locale.US, "%.2f", newVal)
        )
        updateConverterCalculation()
    }

    fun clearConverterInput() {
        _converterState.value = _converterState.value.copy(amountInput = "0")
        updateConverterCalculation()
    }

    private fun updateConverterCalculation() {
        val current = _converterState.value
        val amount = current.amountInput.toDoubleOrNull() ?: 0.0
        val rates = ratesState.value.associateBy { it.currencyId }

        val rateSource = if (current.sourceCurrencyId == "VES") 1.0 else (rates[current.sourceCurrencyId]?.priceVes ?: 1.0)
        val rateTarget = if (current.targetCurrencyId == "VES") 1.0 else (rates[current.targetCurrencyId]?.priceVes ?: 1.0)

        // Convert source -> VES -> Target
        val amountInVes = amount * rateSource
        val finalTargetAmount = if (rateTarget > 0) amountInVes / rateTarget else 0.0

        val effectiveRate = if (rateTarget > 0) rateSource / rateTarget else 1.0
        val latestUpdate = rates[current.sourceCurrencyId]?.lastUpdated
            ?: rates[current.targetCurrencyId]?.lastUpdated
            ?: System.currentTimeMillis()

        _converterState.value = current.copy(
            convertedAmount = round(finalTargetAmount * 10000.0) / 10000.0,
            exchangeRateUsed = round(effectiveRate * 10000.0) / 10000.0,
            lastUpdatedTimestamp = latestUpdate
        )
    }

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
    fun toggleCurrencyNotification(currencyId: String) {
        val currentSettings = notificationPreferences.loadSettings()
        val setting = currentSettings.find { it.currencyId == currencyId } ?: return
        notificationPreferences.updateSetting(setting.copy(isEnabled = !setting.isEnabled))
    }

    fun toggleNotifyOnRise(currencyId: String) {
        val currentSettings = notificationPreferences.loadSettings()
        val setting = currentSettings.find { it.currencyId == currencyId } ?: return
        notificationPreferences.updateSetting(setting.copy(notifyOnRise = !setting.notifyOnRise))
    }

    fun toggleNotifyOnFall(currencyId: String) {
        val currentSettings = notificationPreferences.loadSettings()
        val setting = currentSettings.find { it.currencyId == currencyId } ?: return
        notificationPreferences.updateSetting(setting.copy(notifyOnFall = !setting.notifyOnFall))
    }

    fun setNotificationThreshold(currencyId: String, threshold: Double) {
        val currentSettings = notificationPreferences.loadSettings()
        val setting = currentSettings.find { it.currencyId == currencyId } ?: return
        notificationPreferences.updateSetting(setting.copy(minPercentThreshold = threshold))
    }

    fun sendTestNotification(currencyName: String) {
        notificationHelper.sendTestNotification(currencyName)
    }

    fun hasNotificationPermission(): Boolean {
        return notificationHelper.hasNotificationPermission()
    }

    fun scheduleBackgroundSync(intervalMinutes: Long = 30) {
        RateSyncWorker.schedulePeriodicSync(getApplication(), intervalMinutes)
    }

    fun cancelBackgroundSync() {
        RateSyncWorker.cancelPeriodicSync(getApplication())
    }

    fun syncNowInBackground() {
        RateSyncWorker.syncImmediately(getApplication())
    }

    fun sendTestBcvMorningNotification() {
        notificationHelper.sendTestBcvMorningNotification()
    }

    fun sendTestUsdtScheduledNotification() {
        notificationHelper.sendTestUsdtScheduledNotification()
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        return BatteryOptimizationHelper.isIgnoringBatteryOptimizations(getApplication())
    }

    fun requestIgnoreBatteryOptimizations() {
        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(getApplication())
    }

    fun rescheduleAllAlarms() {
        RateAlarmScheduler.scheduleAllAlarms(getApplication())
    }
}

