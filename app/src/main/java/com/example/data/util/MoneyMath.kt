package com.example.data.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Utilidades de precisión aritmética y sanitización de entradas numéricas.
 *
 * Todo redondeo financiero usa [RoundingMode.HALF_EVEN] (redondeo bancario) y los
 * cálculos de conversión se hacen en [BigDecimal] para evitar errores de coma flotante.
 */
object MoneyMath {

    /** Máximo de dígitos enteros aceptados en una entrada de usuario. */
    const val MAX_INTEGER_DIGITS = 12

    /** Máximo de decimales aceptados en una entrada de usuario. */
    const val MAX_DECIMAL_DIGITS = 4

    /** Decimales del monto del convertidor. */
    const val AMOUNT_DECIMAL_DIGITS = 2

    /** Escala (decimales) con la que se guardan y muestran las tasas. */
    const val RATE_SCALE = 2

    /** Escala interna de las conversiones. */
    const val CONVERSION_SCALE = 4

    /** Un precio de API es válido solo si es finito y estrictamente positivo. */
    fun isValidPrice(value: Double?): Boolean = value != null && value.isFinite() && value > 0.0

    /** Convierte un [Double] a [BigDecimal] usando su representación decimal más corta. */
    fun toBigDecimal(value: Double): BigDecimal = BigDecimal.valueOf(value)

    /** Redondea a [scale] decimales con HALF_EVEN. */
    fun round(value: Double, scale: Int = RATE_SCALE): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_EVEN).toDouble()
    }

    /** Multiplica un precio por un factor decimal exacto y redondea con HALF_EVEN. */
    fun applyFactor(value: Double, factor: BigDecimal, scale: Int = RATE_SCALE): Double =
        toBigDecimal(value).multiply(factor).setScale(scale, RoundingMode.HALF_EVEN).toDouble()

    /** Diferencia absoluta `current - previous` redondeada a [RATE_SCALE] decimales. */
    fun changeAmount(current: Double, previous: Double): Double =
        toBigDecimal(current).subtract(toBigDecimal(previous))
            .setScale(RATE_SCALE, RoundingMode.HALF_EVEN).toDouble()

    /** Variación porcentual respecto a [previous]; 0 si [previous] no es positivo. */
    fun changePercent(current: Double, previous: Double): Double {
        if (!isValidPrice(previous)) return 0.0
        val prev = toBigDecimal(previous)
        return toBigDecimal(current).subtract(prev)
            .divide(prev, 8, RoundingMode.HALF_EVEN)
            .multiply(BigDecimal(100))
            .setScale(RATE_SCALE, RoundingMode.HALF_EVEN).toDouble()
    }

    /**
     * Limpia el texto escrito por el usuario en un campo numérico: conserva solo dígitos y
     * un único separador decimal (`.` o `,`), limita enteros y decimales. No lanza excepciones.
     */
    fun sanitizeDecimalInput(
        raw: String,
        maxIntegerDigits: Int = MAX_INTEGER_DIGITS,
        maxDecimalDigits: Int = MAX_DECIMAL_DIGITS
    ): String {
        val integerPart = StringBuilder()
        val decimalPart = StringBuilder()
        var separator: Char? = null
        for (ch in raw) {
            when {
                ch.isAsciiDigit() -> {
                    if (separator == null) {
                        if (integerPart.length < maxIntegerDigits) integerPart.append(ch)
                    } else if (decimalPart.length < maxDecimalDigits) {
                        decimalPart.append(ch)
                    }
                }
                (ch == '.' || ch == ',') && separator == null -> separator = ch
            }
        }
        return if (separator == null) integerPart.toString()
        else "$integerPart$separator$decimalPart"
    }

    /**
     * Interpreta una entrada de usuario como número decimal no negativo.
     * Acepta coma o punto como separador decimal (es-VE usa coma). Devuelve `null` si el
     * texto está vacío o no es un número válido.
     */
    fun parseDecimal(input: String): BigDecimal? {
        val cleaned = sanitizeDecimalInput(input)
        if (cleaned.none { it.isAsciiDigit() }) return null
        val normalized = cleaned.replace(',', '.')
        val withIntegerPart = if (normalized.startsWith(".")) "0$normalized" else normalized
        val withoutTrailingDot = withIntegerPart.removeSuffix(".")
        return withoutTrailingDot.toBigDecimalOrNull()
    }

    /**
     * Entrada tipo caja registradora: los dígitos entran por los céntimos, así que no hace falta
     * escribir la coma (`1` → `0,01`, `12345` → `123,45`). Ignora todo lo que no sea dígito y
     * devuelve el monto sin separador de miles, o vacío si no queda ningún dígito distinto de cero.
     */
    fun amountFromTypedDigits(typed: String): String {
        val digits = typed.filter { it.isAsciiDigit() }
            .trimStart('0')
            .take(MAX_INTEGER_DIGITS + AMOUNT_DECIMAL_DIGITS)
        if (digits.isEmpty()) return ""
        return BigDecimal(digits).movePointLeft(AMOUNT_DECIMAL_DIGITS).toPlainString().replace('.', ',')
    }

    /**
     * Convierte [amount] de una moneda a otra pasando por VES.
     * [sourceRate] y [targetRate] son el precio en VES de cada moneda (1 para VES).
     * Devuelve `null` si alguna tasa no es válida.
     */
    fun convert(amount: BigDecimal, sourceRate: Double?, targetRate: Double?): BigDecimal? {
        if (!isValidPrice(sourceRate) || !isValidPrice(targetRate)) return null
        val amountInVes = amount.multiply(toBigDecimal(sourceRate!!))
        return amountInVes.divide(toBigDecimal(targetRate!!), CONVERSION_SCALE, RoundingMode.HALF_EVEN)
    }

    /** Tasa efectiva source→target. `null` si alguna tasa no es válida. */
    fun effectiveRate(sourceRate: Double?, targetRate: Double?): BigDecimal? {
        if (!isValidPrice(sourceRate) || !isValidPrice(targetRate)) return null
        return toBigDecimal(sourceRate!!).divide(toBigDecimal(targetRate!!), CONVERSION_SCALE, RoundingMode.HALF_EVEN)
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'
}
