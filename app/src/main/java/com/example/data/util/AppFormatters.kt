package com.example.data.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Formato único de números y fechas de la app, con las convenciones venezolanas (es-VE):
 * coma decimal y punto como separador de miles (`1.234,56`).
 *
 * Los símbolos se fijan explícitamente para no depender de los datos de localización del dispositivo.
 * Los redondeos usan HALF_EVEN, igual que el resto del cálculo financiero ([MoneyMath]).
 *
 * Es seguro usarlo desde cualquier hilo (UI, workers y receptores): los formateadores de JDK no son
 * thread-safe, por eso cada hilo mantiene los suyos.
 */
object AppFormatters {

    /** Texto que se muestra cuando el valor no es un número finito. */
    const val NO_VALUE = "—"

    private val symbols: DecimalFormatSymbols = DecimalFormatSymbols(Locale.US).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }

    private val plainSymbols: DecimalFormatSymbols = DecimalFormatSymbols(Locale.US)

    private class Cache {
        val numbers = HashMap<String, DecimalFormat>()
        val dates = HashMap<String, SimpleDateFormat>()
    }

    private val cache = object : ThreadLocal<Cache>() {
        override fun initialValue() = Cache()
    }

    private fun numberFormat(decimals: Int, grouping: Boolean, signed: Boolean, plain: Boolean): DecimalFormat {
        val key = "$decimals|$grouping|$signed|$plain"
        return cache.get()!!.numbers.getOrPut(key) {
            val integerPattern = if (grouping) "#,##0" else "0"
            val decimalPattern = if (decimals > 0) "." + "0".repeat(decimals) else ""
            val pattern = integerPattern + decimalPattern
            DecimalFormat(
                if (signed) "+$pattern;-$pattern" else pattern,
                if (plain) plainSymbols else symbols
            ).apply { roundingMode = java.math.RoundingMode.HALF_EVEN }
        }
    }

    /** Número con [decimals] decimales: `1.234,56`. Con [signed] antepone `+` o `-` (`+0,45`). */
    fun decimal(
        value: Double,
        decimals: Int = 2,
        grouping: Boolean = true,
        signed: Boolean = false
    ): String {
        if (!value.isFinite()) return NO_VALUE
        // Evita "-0,00" y "+0,00" ambiguos: un valor que redondea a cero se muestra sin signo negativo.
        val rounded = MoneyMath.round(value, decimals)
        val effective = if (rounded == 0.0) 0.0 else value
        return numberFormat(decimals, grouping, signed && rounded != 0.0, plain = false).format(effective)
    }

    /** Precio o importe en bolívares/divisas: `1.234,56`. */
    fun price(value: Double): String = decimal(value, 2)

    /** Variación porcentual con signo y símbolo: `+0,45%`, `-1,20%`, `0,00%`. */
    fun percent(value: Double): String {
        if (!value.isFinite()) return NO_VALUE
        return decimal(value, 2, grouping = false, signed = true) + "%"
    }

    /** Diferencia absoluta con signo: `+3,64`. */
    fun signedPrice(value: Double): String = decimal(value, 2, signed = true)

    /** Número para editar en un campo de texto (sin separador de miles): `804,81`. */
    fun input(value: Double, decimals: Int = 2): String = decimal(value, decimals, grouping = false)

    /** Monto del convertidor con miles y 2 decimales (`1.000.000,00`); vacío si no hay número. */
    fun amount(raw: String): String {
        val value = MoneyMath.parseDecimal(raw) ?: return ""
        return numberFormat(MoneyMath.AMOUNT_DECIMAL_DIGITS, grouping = true, signed = false, plain = false)
            .format(value)
    }

    /** Número plano independiente del idioma (`804.81`), pensado para el portapapeles. */
    fun plain(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return NO_VALUE
        return numberFormat(decimals, grouping = false, signed = false, plain = true).format(value)
    }

    /** Descripción hablada de una variación para lectores de pantalla (no depende del color). */
    fun trendDescription(changePercent: Double): String = when {
        !changePercent.isFinite() || MoneyMath.round(changePercent) == 0.0 -> "Sin variación"
        changePercent > 0 -> "Sube ${decimal(abs(changePercent), 2, grouping = false)} por ciento"
        else -> "Baja ${decimal(abs(changePercent), 2, grouping = false)} por ciento"
    }

    /** Fecha y hora con el [pattern] indicado, en el idioma del dispositivo. */
    fun dateTime(timestamp: Long, pattern: String = "dd/MM hh:mm a"): String {
        val format = cache.get()!!.dates.getOrPut(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
        return format.format(Date(timestamp))
    }
}
