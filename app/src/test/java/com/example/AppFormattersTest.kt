package com.example

import com.example.data.util.AppFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFormattersTest {

    @Test
    fun usesVenezuelanSeparators() {
        assertEquals("1.234,56", AppFormatters.price(1234.56))
        assertEquals("804,81", AppFormatters.price(804.81))
        assertEquals("1.234.567,00", AppFormatters.price(1234567.0))
        assertEquals("0,50", AppFormatters.price(0.5))
    }

    @Test
    fun roundsHalfEven() {
        assertEquals("0,12", AppFormatters.decimal(0.125)) // 0,125 → 0,12 (par)
        assertEquals("0,14", AppFormatters.decimal(0.135)) // 0,135 → 0,14 (par)
        assertEquals("2", AppFormatters.decimal(2.5, decimals = 0))
        assertEquals("4", AppFormatters.decimal(3.5, decimals = 0))
    }

    @Test
    fun percentIsSignedAndNeverShowsNegativeZero() {
        assertEquals("+0,45%", AppFormatters.percent(0.45))
        assertEquals("-1,20%", AppFormatters.percent(-1.2))
        assertEquals("0,00%", AppFormatters.percent(0.0))
        assertEquals("0,00%", AppFormatters.percent(-0.001))
    }

    @Test
    fun inputHasNoGroupingAndRoundTripsWithParser() {
        assertEquals("1234,56", AppFormatters.input(1234.56))
        val parsed = com.example.data.util.MoneyMath.parseDecimal(AppFormatters.input(804.81))
        assertEquals(java.math.BigDecimal("804.81"), parsed)
    }

    @Test
    fun plainIsLocaleIndependentForClipboard() {
        assertEquals("1234.56", AppFormatters.plain(1234.56))
        assertEquals("0.5000", AppFormatters.plain(0.5, decimals = 4))
    }

    @Test
    fun nonFiniteValuesShowPlaceholder() {
        assertEquals("—", AppFormatters.price(Double.NaN))
        assertEquals("—", AppFormatters.percent(Double.POSITIVE_INFINITY))
        assertEquals("—", AppFormatters.plain(Double.NaN))
    }

    @Test
    fun trendDescriptionDoesNotDependOnColor() {
        assertEquals("Sube 0,45 por ciento", AppFormatters.trendDescription(0.45))
        assertEquals("Baja 1,20 por ciento", AppFormatters.trendDescription(-1.2))
        assertEquals("Sin variación", AppFormatters.trendDescription(0.0))
    }
}
