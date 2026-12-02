package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.RateEntity
import com.example.data.notifications.BatteryOptimizationHelper
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.notifications.RateNotificationSetting
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettings
import com.example.data.repository.RateRepository
import com.example.data.repository.RefreshStatus
import com.example.data.util.MoneyMath
import com.example.data.worker.RateSyncWorker
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val convertedAmount: Double = 0.0,
    val exchangeRateUsed: Double = 0.0,
    /** Fecha de la tasa más antigua usada en la conversión; 0 si aún no hay tasas guardadas. */
    val lastUpdatedTimestamp: Long = 0L
)

/**
 * Cálculo puro del conversor (origen → VES → destino) con [BigDecimal] y redondeo HALF_EVEN.
 * Si falta alguna tasa no se asume 1.0: el resultado queda en 0 hasta que haya datos reales.
 */
object ConverterCalculator {
    fun calculate(state: ConverterState, rates: List<RateEntity>): ConverterState {
        val byId = rates.associateBy { it.currencyId }
        val sourceRate = rateInVes(state.sourceCurrencyId, byId)
        val targetRate = rateInVes(state.targetCurrencyId, byId)

        val amount = MoneyMath.parseDecimal(state.amountInput) ?: BigDecimal.ZERO
        val converted = MoneyMath.convert(amount, sourceRate, targetRate)
        val effective = MoneyMath.effectiveRate(sourceRate, targetRate)
        val latestUpdate = listOfNotNull(
            byId[state.sourceCurrencyId]?.lastUpdated,
            byId[state.targetCurrencyId]?.lastUpdated
        ).minOrNull() ?: 0L

        return state.copy(
            convertedAmount = converted?.toDouble() ?: 0.0,
            exchangeRateUsed = effective?.toDouble() ?: 0.0,
            lastUpdatedTimestamp = latestUpdate
        )
    }

    private fun rateInVes(currencyId: String, byId: Map<String, RateEntity>): Double? =
        if (currencyId == "VES") 1.0 else byId[currencyId]?.priceVes
}

class RatesViewModel(application: Application) : AndroidViewModel(application) {
    val notificationHelper = NotificationHelper(application)
    val notificationPreferences = NotificationPreferences.getInstance(application)
    private val appPreferences = AppPreferences(application)

    private val repository = RateRepository.create(
        context = application,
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

    /** Fecha de la tasa guardada más antigua; 0 mientras no haya datos reales. */
    private val _lastRefreshTimestamp = MutableStateFlow(0L)
    val lastRefreshTimestamp: StateFlow<Long> = _lastRefreshTimestamp.asStateFlow()

    /** Última lista de tasas emitida por Room; base del cálculo del conversor. */
    private var latestRates: List<RateEntity> = emptyList()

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

    // Preferences (persistidas con DataStore). Se publican juntas desde una única lectura para que
    // `settingsLoaded` nunca se adelante a los valores.
    private val _themeMode = MutableStateFlow(AppSettings().themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(AppSettings().dynamicColor)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _lowDataMode = MutableStateFlow(AppSettings().lowDataMode)
    val lowDataMode: StateFlow<Boolean> = _lowDataMode.asStateFlow()

    /**
     * `true` cuando ya se leyeron las preferencias guardadas. La actividad mantiene el splash hasta entonces
     * para no mostrar un parpadeo de tema, sin bloquear el hilo principal.
     */
    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    init {
        viewModelScope.launch {
            appPreferences.settingsFlow.collect { settings ->
                _themeMode.value = settings.themeMode
                _dynamicColor.value = settings.dynamicColor
                _lowDataMode.value = settings.lowDataMode
                _settingsLoaded.value = true
            }
        }
        // Mantiene el conversor y la fecha de última actualización alineados con lo guardado en Room.
        viewModelScope.launch {
            repository.ratesFlow.collect { rates ->
                latestRates = rates
                _lastRefreshTimestamp.value = rates.minOfOrNull { it.lastUpdated } ?: 0L
                updateConverterCalculation()
            }
        }
        viewModelScope.launch {
            // Espera a las preferencias reales: el modo ahorro decide cuánto historial se descarga.
            settingsLoaded.first { it }
            repository.initializeData(lowDataMode = lowDataMode.value)
            loadHistoryForCurrentChart()
            refreshRates(silent = true)
            // La sincronización periódica y las alarmas se programan solo en BcvApplication.
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { appPreferences.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setDynamicColor(enabled) }
    }

    fun toggleLowDataMode() {
        val newValue = !lowDataMode.value
        viewModelScope.launch { appPreferences.setLowDataMode(newValue) }
    }

    /**
     * @param silent `true` para refrescos automáticos (sin spinner ni mensajes, salvo que no haya
     * ningún dato guardado). Un refresco manual (`silent = false`) ignora el intervalo mínimo
     * del modo ahorro de datos.
     */
    fun refreshRates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _isRefreshing.value = true
            _errorMessage.value = null

            val result = repository.refreshRates(lowDataMode = lowDataMode.value, force = !silent)
            if (result.status != RefreshStatus.OFFLINE) {
                loadHistoryForCurrentChart()
            }
            if (!silent || result.rates.isEmpty()) {
                _errorMessage.value = when {
                    result.status == RefreshStatus.OFFLINE && result.rates.isEmpty() ->
                        "Sin conexión y sin datos guardados. Conéctate a internet para obtener las tasas."
                    result.status == RefreshStatus.OFFLINE ->
                        "Sin conexión: mostrando los últimos datos guardados (${formatTimestamp(result.rates.minOf { it.lastUpdated })})."
                    result.status == RefreshStatus.PARTIAL ->
                        "No se pudo actualizar: ${result.failedSources.joinToString(", ")}. Se muestran los últimos valores guardados."
                    else -> null
                }
            }
            _isRefreshing.value = false
        }
    }

    private fun formatTimestamp(timestamp: Long): String =
        SimpleDateFormat("dd/MM hh:mm a", Locale.getDefault()).format(Date(timestamp))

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
        _converterState.value = _converterState.value.copy(amountInput = MoneyMath.sanitizeDecimalInput(amount))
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
        val currentVal = MoneyMath.parseDecimal(_converterState.value.amountInput) ?: BigDecimal.ZERO
        val newVal = currentVal.add(BigDecimal.valueOf(increment))
            .setScale(2, RoundingMode.HALF_EVEN)
            .stripTrailingZeros()
        val text = if (newVal.scale() <= 0) newVal.toBigInteger().toString() else newVal.toPlainString()
        _converterState.value = _converterState.value.copy(amountInput = MoneyMath.sanitizeDecimalInput(text))
        updateConverterCalculation()
    }

    fun clearConverterInput() {
        _converterState.value = _converterState.value.copy(amountInput = "0")
        updateConverterCalculation()
    }

    private fun updateConverterCalculation() {
        _converterState.value = ConverterCalculator.calculate(_converterState.value, latestRates)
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

    /** Prueba del reporte BCV con las tasas reales guardadas (nunca con precios de ejemplo). */
    fun sendTestBcvMorningNotification() {
        val byId = latestRates.associateBy { it.currencyId }
        notificationHelper.sendTestBcvMorningNotification(byId["USD_BCV"], byId["EUR_BCV"])
    }

    /** Prueba del reporte USDT P2P con la tasa real guardada. */
    fun sendTestUsdtScheduledNotification() {
        notificationHelper.sendTestUsdtScheduledNotification(latestRates.firstOrNull { it.currencyId == "USDT_P2P" })
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        return BatteryOptimizationHelper.isIgnoringBatteryOptimizations(getApplication())
    }

    fun requestIgnoreBatteryOptimizations() {
        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(getApplication())
    }

    /** `false` si el sistema no deja programar alarmas exactas (Android 12+): los avisos pueden retrasarse. */
    fun canScheduleExactAlarms(): Boolean {
        return RateAlarmScheduler.canScheduleExactAlarms(getApplication())
    }

    fun requestExactAlarmPermission() {
        RateAlarmScheduler.requestExactAlarmPermission(getApplication())
    }

    fun rescheduleAllAlarms() {
        RateAlarmScheduler.scheduleAllAlarms(getApplication())
    }
}

