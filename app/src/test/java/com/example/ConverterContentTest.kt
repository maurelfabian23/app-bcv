package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.local.RateEntity
import com.example.ui.screens.converter.ConverterContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ConverterCalculator
import com.example.ui.viewmodel.ConverterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1500dp-xxhdpi", sdk = [36])
class ConverterContentTest {

    @get:Rule val rule = createComposeRule()

    private fun rate(id: String, name: String, symbol: String, price: Double) = RateEntity(
        currencyId = id, name = name, symbol = symbol, priceVes = price, changePercent = 0.0,
        changeAmount = 0.0, lastUpdated = 1_000L, source = "test", high24h = price,
        low24h = price, previousClose = price
    )

    private val rates = listOf(
        rate("USD_BCV", "Dólar BCV", "USD", 40.0),
        rate("EUR_BCV", "Euro BCV", "EUR", 50.0)
    )

    private fun show(
        state: ConverterState,
        rateList: List<RateEntity>,
        onAmount: (String) -> Unit = {},
        onTarget: (String) -> Unit = {},
        onPreset: (Double) -> Unit = {},
        onSwap: () -> Unit = {}
    ) {
        val calculated = ConverterCalculator.calculate(state, rateList)
        rule.setContent {
            MyApplicationTheme(dynamicColor = false) {
                ConverterContent(
                    converterState = calculated,
                    rates = rateList,
                    onAmountChange = onAmount,
                    onSourceChange = {},
                    onTargetChange = onTarget,
                    onSwap = onSwap,
                    onPreset = onPreset,
                    onClear = {}
                )
            }
        }
    }

    @Test
    fun tappingAComparisonRowSelectsItAsTarget() {
        var selected: String? = null
        show(ConverterState(amountInput = "10", sourceCurrencyId = "VES", targetCurrencyId = "USD_BCV"), rates, onTarget = { selected = it })

        rule.onNodeWithTag("comparison_eur_bcv").performClick()

        assertEquals("EUR_BCV", selected)
    }

    @Test
    fun sourceCurrencyIsNotListedInTheComparison() {
        show(ConverterState(amountInput = "10", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), rates)

        rule.onNodeWithTag("comparison_eur_bcv").assertIsDisplayed()
        rule.onNodeWithTag("comparison_usd_bcv").assertDoesNotExist()
    }

    @Test
    fun invalidCharactersAreNotForwardedToTheViewModel() {
        val received = mutableListOf<String>()
        show(ConverterState(amountInput = "100", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), rates, onAmount = { received.add(it) })

        rule.onNodeWithTag("converter_input_amount").performTextInput("abc")
        assertTrue(received.isEmpty())

        rule.onNodeWithTag("converter_input_amount").performTextInput("5")
        assertEquals(listOf("1000,05"), received)
    }

    @Test
    fun amountIsShownWithThousandsSeparatorsAndTwoDecimals() {
        show(ConverterState(amountInput = "1000000", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), rates)

        rule.onNodeWithTag("converter_input_amount").assertTextContains("1.000.000,00")
    }

    @Test
    fun presetsAndSwapEmitEvents() {
        var preset: Double? = null
        var swapped = false
        show(
            ConverterState(amountInput = "1", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), rates,
            onPreset = { preset = it }, onSwap = { swapped = true }
        )

        rule.onNodeWithTag("preset_50").performClick()
        rule.onNodeWithTag("btn_swap_converter").performClick()

        assertEquals(50.0, preset)
        assertTrue(swapped)
    }

    @Test
    fun copyIsEnabledOnlyWhenThereIsARate() {
        show(ConverterState(amountInput = "1", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), rates)
        rule.onNodeWithTag("btn_copy_result").assertIsEnabled()
    }

    @Test
    fun withoutRatesShowsWarningAndDisablesCopy() {
        show(ConverterState(amountInput = "100", sourceCurrencyId = "USD_BCV", targetCurrencyId = "VES"), emptyList())

        rule.onNodeWithTag("comparison_empty_state").assertIsDisplayed()
        rule.onNodeWithTag("btn_copy_result").assertIsNotEnabled()
        rule.onNodeWithTag("converter_freshness").assertIsDisplayed()
    }
}
