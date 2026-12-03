package com.example

import com.example.data.util.MoneyMath
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyMathTest {

    @Test
    fun roundUsesHalfEvenNotHalfUp() {
        // 0.125 y 0.135 son exactos en decimal: HALF_EVEN redondea al par más cercano
        assertEquals(0.12, MoneyMath.round(0.125), 0.0)
        assertEquals(0.14, MoneyMath.round(0.135), 0.0)
        assertEquals(2.0, MoneyMath.round(2.005, 0), 0.0)
        assertEquals(0.0, MoneyMath.round(Double.NaN), 0.0)
    }

    @Test
    fun parseAcceptsCommaAndDotDecimals() {
        assertEquals(BigDecimal("1.5"), MoneyMath.parseDecimal("1,5"))
        assertEquals(BigDecimal("1.5"), MoneyMath.parseDecimal("1.5"))
        assertEquals(BigDecimal("0.5"), MoneyMath.parseDecimal(",5"))
        assertEquals(BigDecimal("12"), MoneyMath.parseDecimal("12,"))
        assertEquals(BigDecimal("100"), MoneyMath.parseDecimal("100"))
    }

    @Test
    fun parseRejectsEmptyAndGarbage() {
        assertNull(MoneyMath.parseDecimal(""))
        assertNull(MoneyMath.parseDecimal("abc"))
        assertNull(MoneyMath.parseDecimal("-"))
        assertNull(MoneyMath.parseDecimal(","))
    }

    @Test
    fun sanitizeStripsInvalidCharactersAndExtraSeparators() {
        assertEquals("12,34", MoneyMath.sanitizeDecimalInput("1a2,3-4"))
        assertEquals("1,234", MoneyMath.sanitizeDecimalInput("1,2,3.4")) // solo el primer separador cuenta
        assertEquals("100", MoneyMath.sanitizeDecimalInput("-100"))
        assertEquals("", MoneyMath.sanitizeDecimalInput("abc"))
    }

    @Test
    fun sanitizeLimitsLengthToAvoidOverflow() {
        val huge = "9".repeat(40) + "." + "9".repeat(40)
        val cleaned = MoneyMath.sanitizeDecimalInput(huge)
        assertEquals(MoneyMath.MAX_INTEGER_DIGITS + 1 + MoneyMath.MAX_DECIMAL_DIGITS, cleaned.length)
        assertNotNull(MoneyMath.parseDecimal(huge))
    }

    @Test
    fun typedDigitsFillCentsFirst() {
        assertEquals("0,01", MoneyMath.amountFromTypedDigits("1"))
        assertEquals("123,45", MoneyMath.amountFromTypedDigits("12345"))
        assertEquals("1234,56", MoneyMath.amountFromTypedDigits("1.234,56"))
        assertEquals("", MoneyMath.amountFromTypedDigits("0,0"))
        assertEquals("999999999999,99", MoneyMath.amountFromTypedDigits("9".repeat(20)))
    }

    @Test
    fun convertIsExactWhereDoubleIsNot() {
        // 0.1 + 0.2 != 0.3 en Double; en BigDecimal la conversión es exacta
        val result = MoneyMath.convert(BigDecimal("3"), sourceRate = 0.1, targetRate = 1.0)
        assertEquals(BigDecimal("0.3000"), result)
    }

    @Test
    fun convertGoesThroughVes() {
        // 100 USD a 40 VES/USD y EUR a 50 VES/EUR => 80 EUR
        val result = MoneyMath.convert(BigDecimal("100"), sourceRate = 40.0, targetRate = 50.0)
        assertEquals(0, BigDecimal("80").compareTo(result))
    }

    @Test
    fun convertReturnsNullWithoutValidRates() {
        assertNull(MoneyMath.convert(BigDecimal.TEN, null, 1.0))
        assertNull(MoneyMath.convert(BigDecimal.TEN, 1.0, 0.0))
        assertNull(MoneyMath.convert(BigDecimal.TEN, 1.0, Double.NaN))
        assertNull(MoneyMath.effectiveRate(-1.0, 1.0))
    }

    @Test
    fun applyFactorMatchesExpectedP2PEstimate() {
        assertEquals(1001.0, MoneyMath.applyFactor(999.0, BigDecimal("1.002")), 0.0) // 1000.998 -> 1001.00
        assertEquals(997.0, MoneyMath.applyFactor(999.0, BigDecimal("0.998")), 0.0) // 997.002 -> 997.00
    }

    @Test
    fun changeCalculations() {
        assertEquals(5.0, MoneyMath.changeAmount(105.0, 100.0), 0.0)
        assertEquals(5.0, MoneyMath.changePercent(105.0, 100.0), 0.0)
        assertEquals(-2.5, MoneyMath.changePercent(97.5, 100.0), 0.0)
        assertEquals(0.0, MoneyMath.changePercent(105.0, 0.0), 0.0)
    }

    @Test
    fun priceValidity() {
        assertTrue(MoneyMath.isValidPrice(0.01))
        assertFalse(MoneyMath.isValidPrice(0.0))
        assertFalse(MoneyMath.isValidPrice(-3.0))
        assertFalse(MoneyMath.isValidPrice(null))
        assertFalse(MoneyMath.isValidPrice(Double.POSITIVE_INFINITY))
    }
}
