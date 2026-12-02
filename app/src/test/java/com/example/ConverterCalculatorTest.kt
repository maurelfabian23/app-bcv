package com.example

import com.example.data.local.RateEntity
import com.example.ui.viewmodel.ConverterCalculator
import com.example.ui.viewmodel.ConverterState
import org.junit.Assert.assertEquals
import org.junit.Test

class ConverterCalculatorTest {

    private fun rate(id: String, price: Double, updated: Long = 1_000L) = RateEntity(
        currencyId = id, name = id, symbol = id, priceVes = price, changePercent = 0.0,
        changeAmount = 0.0, lastUpdated = updated, source = "test", high24h = price,
        low24h = price, previousClose = price
    )

    private val rates = listOf(rate("USD_BCV", 40.0, 2_000L), rate("EUR_BCV", 50.0, 1_000L))

    @Test
    fun convertsUsdToVes() {
        val state = ConverterState(amountInput = "100", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES")
        val result = ConverterCalculator.calculate(state, rates)
        assertEquals(4000.0, result.convertedAmount, 0.0)
        assertEquals(40.0, result.exchangeRateUsed, 0.0)
    }

    @Test
    fun convertsVesToEurWithRepeatingDecimalsRoundedHalfEven() {
        val state = ConverterState(amountInput = "100", sourceCurrencyId = "VES", targetCurrencyId = "EUR_BCV")
        val result = ConverterCalculator.calculate(state, rates)
        assertEquals(2.0, result.convertedAmount, 0.0)
        assertEquals(0.02, result.exchangeRateUsed, 0.0)
    }

    @Test
    fun acceptsDecimalCommaInput() {
        val state = ConverterState(amountInput = "1,5", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES")
        assertEquals(60.0, ConverterCalculator.calculate(state, rates).convertedAmount, 0.0)
    }

    @Test
    fun usesOldestTimestampOfTheRatesInvolved() {
        val state = ConverterState(amountInput = "1", sourceCurrencyId = "USD_BCV", targetCurrencyId = "EUR_BCV")
        assertEquals(1_000L, ConverterCalculator.calculate(state, rates).lastUpdatedTimestamp)
    }

    @Test
    fun missingRateYieldsZeroInsteadOfAssumingOne() {
        val state = ConverterState(amountInput = "100", sourceCurrencyId = "USDT_P2P", targetCurrencyId = "VES")
        val result = ConverterCalculator.calculate(state, rates)
        assertEquals(0.0, result.convertedAmount, 0.0)
        assertEquals(0.0, result.exchangeRateUsed, 0.0)
        assertEquals(0L, result.lastUpdatedTimestamp)
    }

    @Test
    fun emptyOrInvalidInputIsZero() {
        val base = ConverterState(sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES")
        assertEquals(0.0, ConverterCalculator.calculate(base.copy(amountInput = ""), rates).convertedAmount, 0.0)
        assertEquals(0.0, ConverterCalculator.calculate(base.copy(amountInput = "abc"), rates).convertedAmount, 0.0)
    }
}
