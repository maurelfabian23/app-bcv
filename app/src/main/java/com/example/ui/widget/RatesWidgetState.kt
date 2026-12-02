package com.example.ui.widget

import com.example.data.local.RateEntity
import com.example.data.util.AppFormatters

/** Una fila del widget: moneda, precio y variación ya formateados. */
data class WidgetRateRow(
    val currencyId: String,
    val label: String,
    val price: String,
    val change: String,
    val trend: Trend
)

enum class Trend { UP, DOWN, FLAT }

/** Lo que dibuja el widget: sin datos guardados todavía, o las filas con la hora de la tasa más antigua. */
sealed interface WidgetState {
    data object Empty : WidgetState
    data class Data(val rows: List<WidgetRateRow>, val updatedAt: Long, val updatedLabel: String) : WidgetState
}

/**
 * Convierte las tasas guardadas en Room al estado del widget. Es una función pura (sin red, sin Android)
 * para poder probarla; el widget nunca consulta la red.
 */
object WidgetStateMapper {

    /** Orden y etiquetas cortas de las monedas mostradas. */
    private val DISPLAY = listOf(
        "USD_BCV" to "USD BCV",
        "EUR_BCV" to "EUR BCV",
        "USDT_P2P" to "USDT P2P"
    )

    /** Por debajo de este cambio (en %) la variación se considera nula. */
    private const val FLAT_THRESHOLD = 0.005

    fun map(rates: List<RateEntity>): WidgetState {
        val byId = rates.associateBy { it.currencyId }
        val rows = DISPLAY.mapNotNull { (id, label) ->
            val rate = byId[id] ?: return@mapNotNull null
            WidgetRateRow(
                currencyId = id,
                label = label,
                price = AppFormatters.price(rate.priceVes),
                change = AppFormatters.percent(rate.changePercent),
                trend = when {
                    rate.changePercent > FLAT_THRESHOLD -> Trend.UP
                    rate.changePercent < -FLAT_THRESHOLD -> Trend.DOWN
                    else -> Trend.FLAT
                }
            )
        }
        if (rows.isEmpty()) return WidgetState.Empty

        // La hora mostrada es la de la tasa más antigua: nunca aparenta ser más fresca de lo que es.
        val oldest = DISPLAY.mapNotNull { byId[it.first]?.lastUpdated }.min()
        return WidgetState.Data(rows, oldest, AppFormatters.dateTime(oldest, "dd/MM hh:mm a"))
    }
}
