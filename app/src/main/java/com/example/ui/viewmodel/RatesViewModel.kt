package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.RateEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettings
import com.example.data.repository.RateRepository
import com.example.data.repository.RefreshStatus
import com.example.data.util.AppFormatters
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TimeframeOption(val label: String, val days: Int) {
    DAYS_7("7D", 7),
    DAYS_15("15D", 15),
    DAYS_30("30D", 30),
    DAYS_60("60D", 60)
}

/**
 * Tasas, refresco, historial del gráfico y las preferencias que la actividad necesita leer al arrancar
 * (tema, color dinámico, ahorro de datos y guía inicial). Se editan desde [SettingsViewModel].
 * El convertidor y las alertas viven en [ConverterViewModel] y [AlertsViewModel].
 */
class RatesViewModel(
    private val repository: RateRepository,
    private val appPreferences: AppPreferences
) : ViewModel() {

    val ratesState: StateFlow<List<RateEntity>> = repository.ratesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /** Fecha de la tasa guardada más antigua; 0 mientras no haya datos reales. */
    private val _lastRefreshTimestamp = MutableStateFlow(0L)
    val lastRefreshTimestamp: StateFlow<Long> = _lastRefreshTimestamp.asStateFlow()

    // Chart Screen State
    private val _selectedChartCurrencyId = MutableStateFlow("USD_BCV")
    val selectedChartCurrencyId: StateFlow<String> = _selectedChartCurrencyId.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(TimeframeOption.DAYS_30)
    val selectedTimeframe: StateFlow<TimeframeOption> = _selectedTimeframe.asStateFlow()

    /**
     * Historial de la moneda y el rango seleccionados. Es reactivo: se actualiza solo cuando Room guarda
     * datos nuevos (sincronización o descarga de historial), sin recargas manuales.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val chartHistoryData: StateFlow<List<HistoricalRateEntity>> =
        combine(_selectedChartCurrencyId, _selectedTimeframe) { currencyId, timeframe -> currencyId to timeframe }
            .flatMapLatest { (currencyId, timeframe) ->
                val since = System.currentTimeMillis() - timeframe.days.toLong() * 24 * 60 * 60 * 1000
                repository.getHistoryFlowSince(currencyId, since)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Preferences (persistidas con DataStore). Se publican juntas desde una única lectura para que
    // `settingsLoaded` nunca se adelante a los valores.
    private val _themeMode = MutableStateFlow(AppSettings().themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(AppSettings().dynamicColor)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _lowDataMode = MutableStateFlow(AppSettings().lowDataMode)
    val lowDataMode: StateFlow<Boolean> = _lowDataMode.asStateFlow()

    /** `true` cuando el usuario ya completó o saltó la guía inicial de permisos. */
    private val _onboardingDone = MutableStateFlow(AppSettings().onboardingDone)
    val onboardingDone: StateFlow<Boolean> = _onboardingDone.asStateFlow()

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
                _onboardingDone.value = settings.onboardingDone
                _settingsLoaded.value = true
            }
        }
        // Mantiene la fecha de última actualización alineada con lo guardado en Room.
        viewModelScope.launch {
            repository.ratesFlow.collect { rates ->
                _lastRefreshTimestamp.value = rates.minOfOrNull { it.lastUpdated } ?: 0L
            }
        }
        viewModelScope.launch {
            // Espera a las preferencias reales: el modo ahorro decide cuánto historial se descarga.
            settingsLoaded.first { it }
            repository.initializeData(lowDataMode = lowDataMode.value)
            refreshRates(silent = true)
            // La sincronización periódica y las alarmas se programan solo en BcvApplication.
        }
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
        AppFormatters.dateTime(timestamp, "dd/MM hh:mm a")

    fun clearError() {
        _errorMessage.value = null
    }

    // Chart actions
    fun selectChartCurrency(currencyId: String) {
        _selectedChartCurrencyId.value = currencyId
    }

    fun selectTimeframe(timeframe: TimeframeOption) {
        _selectedTimeframe.value = timeframe
    }
}
