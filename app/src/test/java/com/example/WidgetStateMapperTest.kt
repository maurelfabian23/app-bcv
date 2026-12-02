package com.example

import com.example.data.local.RateEntity
import com.example.ui.widget.Trend
import com.example.ui.widget.WidgetState
import com.example.ui.widget.WidgetStateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mapeo de las tasas guardadas en Room al estado del widget (sin red y sin Android). */
class WidgetStateMapperTest {

    private fun rate(id: String, price: Double, change: Double, updated: Long) = RateEntity(
        currencyId = id, name = id, symbol = "Bs", priceVes = price, changePercent = change,
        changeAmount = 0.0, lastUpdated = updated, source = "test", high24h = price, low24h = price, previousClose = price
    )

    @Test
    fun emptyDatabaseShowsTheEmptyState() {
        assertEquals(WidgetState.Empty, WidgetStateMapper.map(emptyList()))
    }

    @Test
    fun rowsFollowFixedOrderWithSpanishFormattingAndTrend() {
        val state = WidgetStateMapper.map(
            listOf(
                rate("USDT_P2P", 1234.5, -1.25, 3_000),
                rate("USD_BCV", 100.0, 0.45, 2_000),
                rate("EUR_BCV", 110.0, 0.0, 1_000)
            )
        ) as WidgetState.Data

        assertEquals(listOf("USD_BCV", "EUR_BCV", "USDT_P2P"), state.rows.map { it.currencyId })
        assertEquals("100,00", state.rows[0].price)
        assertEquals("1.234,50", state.rows[2].price)
        assertEquals("+0,45%", state.rows[0].change)
        assertEquals(listOf(Trend.UP, Trend.FLAT, Trend.DOWN), state.rows.map { it.trend })
    }

    @Test
    fun updatedTimeIsTheOldestRateSoItNeverLooksFresherThanItIs() {
        val state = WidgetStateMapper.map(
            listOf(rate("USD_BCV", 100.0, 0.0, 5_000), rate("EUR_BCV", 110.0, 0.0, 1_000))
        ) as WidgetState.Data

        assertEquals(1_000L, state.updatedAt)
        assertTrue(state.updatedLabel.isNotBlank())
    }

    @Test
    fun unknownCurrenciesAreIgnored() {
        assertEquals(WidgetState.Empty, WidgetStateMapper.map(listOf(rate("XYZ", 1.0, 0.0, 1))))
    }
}
