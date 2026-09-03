package com.example.ui.viewmodel

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Ejemplo de sanitización de entrada y cálculo seguro de conversión
 * previniendo desbordamientos y división por cero.
 */
object SafeFinancialCalculator {

    private const val MAX_INPUT_LENGTH = 14

    fun sanitizeInput(rawText: String): String {
        // Permitir solo dígitos y un único punto o coma
        val sanitized = rawText.replace(',', '.').filter { it.isDigit() || it == '.' }
        val parts = sanitized.split('.')
        val cleaned = if (parts.size > 2) {
            "${parts[0]}.${parts.subList(1, parts.size).joinToString("")}"
        } else {
            sanitized
        }
        return cleaned.take(MAX_INPUT_LENGTH)
    }

    fun calculateConversion(
        amountString: String,
        sourceRateVes: Double,
        targetRateVes: Double
    ): ConversionResult {
        val amount = amountString.toDoubleOrNull() ?: 0.0

        if (amount <= 0.0 || sourceRateVes <= 0.0 || targetRateVes <= 0.0) {
            return ConversionResult(
                resultAmount = 0.0,
                effectiveRate = if (targetRateVes > 0) sourceRateVes / targetRateVes else 1.0,
                isSafe = true
            )
        }

        return try {
            val amountBd = BigDecimal.valueOf(amount)
            val sourceRateBd = BigDecimal.valueOf(sourceRateVes)
            val targetRateBd = BigDecimal.valueOf(targetRateVes)

            // Convertir a base VES: amount * sourceRate
            val amountInVes = amountBd.multiply(sourceRateBd)

            // Convertir a divisa destino: amountInVes / targetRate con 4 decimales
            val finalAmount = amountInVes.divide(targetRateBd, 4, RoundingMode.HALF_EVEN)
            val effectiveRate = sourceRateBd.divide(targetRateBd, 4, RoundingMode.HALF_EVEN)

            ConversionResult(
                resultAmount = finalAmount.toDouble(),
                effectiveRate = effectiveRate.toDouble(),
                isSafe = true
            )
        } catch (e: ArithmeticException) {
            ConversionResult(0.0, 1.0, isSafe = false)
        }
    }
}

data class ConversionResult(
    val resultAmount: Double,
    val effectiveRate: Double,
    val isSafe: Boolean
)

