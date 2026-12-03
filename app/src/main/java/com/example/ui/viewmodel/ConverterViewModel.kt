package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.RateEntity
import com.example.data.repository.RateRepository
import com.example.data.util.MoneyMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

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

/** Estado y acciones del convertidor (origen → VES → destino) sobre las tasas guardadas en Room. */
class ConverterViewModel(repository: RateRepository) : ViewModel() {

    /** Última lista de tasas emitida por Room; base del cálculo del conversor. */
    private var latestRates: List<RateEntity> = emptyList()

    // Offline Converter State
    private val _converterState = MutableStateFlow(ConverterState())
    val converterState: StateFlow<ConverterState> = _converterState.asStateFlow()

    init {
        // Mantiene el conversor alineado con lo guardado en Room.
        viewModelScope.launch {
            repository.ratesFlow.collect { rates ->
                latestRates = rates
                updateConverterCalculation()
            }
        }
    }

    fun setInput(amount: String) {
        val sanitized = MoneyMath.sanitizeDecimalInput(amount, maxDecimalDigits = MoneyMath.AMOUNT_DECIMAL_DIGITS)
        _converterState.value = _converterState.value.copy(amountInput = sanitized)
        updateConverterCalculation()
    }

    fun setSourceCurrency(currencyId: String) {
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

    fun setTargetCurrency(currencyId: String) {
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

    fun swapCurrencies() {
        val current = _converterState.value
        _converterState.value = current.copy(
            sourceCurrencyId = current.targetCurrencyId,
            targetCurrencyId = current.sourceCurrencyId
        )
        updateConverterCalculation()
    }

    fun addPreset(increment: Double) {
        val currentVal = MoneyMath.parseDecimal(_converterState.value.amountInput) ?: BigDecimal.ZERO
        val newVal = currentVal.add(BigDecimal.valueOf(increment))
            .setScale(2, RoundingMode.HALF_EVEN)
            .stripTrailingZeros()
        val text = if (newVal.scale() <= 0) newVal.toBigInteger().toString() else newVal.toPlainString()
        _converterState.value = _converterState.value.copy(amountInput = MoneyMath.sanitizeDecimalInput(text))
        updateConverterCalculation()
    }

    fun clearInput() {
        _converterState.value = _converterState.value.copy(amountInput = "0")
        updateConverterCalculation()
    }

    private fun updateConverterCalculation() {
        _converterState.value = ConverterCalculator.calculate(_converterState.value, latestRates)
    }
}
