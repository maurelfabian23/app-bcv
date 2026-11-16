package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AlertDao
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.DayBounds
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.RateDao
import com.example.data.local.RateEntity
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.remote.DolarApiResponse
import com.example.data.remote.HistoricoRateDto
import com.example.data.remote.RateApiService
import com.example.data.util.MoneyMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Resultado de una sincronización de tasas. */
enum class RefreshStatus {
    /** Se actualizaron todas las tasas con datos frescos. */
    SUCCESS,

    /** Solo algunas tasas se actualizaron; las demás conservan su último valor guardado. */
    PARTIAL,

    /** Ninguna tasa pudo actualizarse (sin conexión o APIs caídas); se conservan los datos guardados. */
    OFFLINE
}

/**
 * @property rates todas las tasas guardadas tras la sincronización (frescas o de caché).
 * @property updatedRates solo las tasas que se actualizaron con datos reales en esta sincronización.
 * @property failedSources nombres de las tasas que no pudieron actualizarse.
 */
data class RefreshResult(
    val status: RefreshStatus,
    val rates: List<RateEntity>,
    val updatedRates: List<RateEntity> = emptyList(),
    val failedSources: List<String> = emptyList()
)

class RateRepository(
    private val rateDao: RateDao,
    private val alertDao: AlertDao,
    private val apiService: RateApiService = RateApiService.create(),
    private val notificationHelper: NotificationHelper? = null,
    private val notificationPreferences: NotificationPreferences? = null
) {
    val ratesFlow: Flow<List<RateEntity>> = rateDao.getAllRatesFlow()
    val alertsFlow: Flow<List<AlertEntity>> = alertDao.getAllAlertsFlow()

    fun getHistoryFlow(currencyId: String): Flow<List<HistoricalRateEntity>> {
        return rateDao.getHistoryFlow(currencyId)
    }

    suspend fun getHistorySince(currencyId: String, sinceTimestamp: Long): List<HistoricalRateEntity> {
        return withContext(Dispatchers.IO) {
            rateDao.getHistorySince(currencyId, sinceTimestamp)
        }
    }

    /**
     * Prepara el historial local: limpia registros corruptos, antiguos y duplicados, y descarga
     * el historial oficial si hace falta. Ya NO inserta tasas ni historial inventados: si no hay
     * datos reales todavía, la base queda vacía y la UI lo indica.
     *
     * En modo ahorro de datos solo se descarga el historial cuando está prácticamente vacío.
     */
    suspend fun initializeData(lowDataMode: Boolean) = withContext(Dispatchers.IO) {
        rateDao.deleteInvalidHistory()
        rateDao.deleteHistoryBefore(System.currentTimeMillis() - HISTORY_RETENTION_MS)
        rateDao.deduplicateHistory()

        if (!lowDataMode || rateDao.getHistoryCount("USD_BCV") < MIN_HISTORY_POINTS) {
            syncHistoricalRates()
        }
    }

    /**
     * Sincroniza el historial real oficial desde ve.dolarapi.com para Dólar BCV y Euro BCV,
     * y deriva el histórico del USDT estimado a partir del dólar paralelo.
     * Solo reemplaza el historial de las monedas cuya API respondió con datos.
     */
    suspend fun syncHistoricalRates(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            coroutineScope {
                val usdDeferred = async { attempt("historial USD") { apiService.getHistoricoDolarOficial() } }
                val eurDeferred = async { attempt("historial EUR") { apiService.getHistoricoEuroOficial() } }
                val parDeferred = async { attempt("historial paralelo") { apiService.getHistoricoDolarParalelo() } }

                val usdHistory = usdDeferred.await().getOrNull()
                val eurHistory = eurDeferred.await().getOrNull()
                val parHistory = parDeferred.await().getOrNull()

                val usdPoints = usdHistory.toEntities("USD_BCV", BigDecimal.ONE)
                val eurPoints = eurHistory.toEntities("EUR_BCV", BigDecimal.ONE)
                val binancePoints = parHistory.toEntities("USDT_BINANCE", BINANCE_FACTOR)
                val okxPoints = parHistory.toEntities("USDT_OKX", OKX_FACTOR)

                if (usdPoints.isNotEmpty()) rateDao.replaceHistory(listOf("USD_BCV"), usdPoints)
                if (eurPoints.isNotEmpty()) rateDao.replaceHistory(listOf("EUR_BCV"), eurPoints)
                if (binancePoints.isNotEmpty()) {
                    rateDao.replaceHistory(listOf("USDT_BINANCE", "USDT_OKX"), binancePoints + okxPoints)
                }

                if (usdPoints.isEmpty() && eurPoints.isEmpty() && binancePoints.isEmpty()) {
                    Result.failure(IllegalStateException("Ninguna API de historial respondió con datos"))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo sincronizar el historial: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Refresca las tasas desde la API remota y actualiza Room.
     *
     * Solo se guardan tasas con datos reales de esta sincronización: si una fuente falla, esa tasa
     * conserva su último valor guardado (con su fecha original) y no se inventa ningún precio.
     * Las alertas solo se evalúan con precios frescos.
     *
     * @param lowDataMode usa el mínimo de peticiones (la fuente alternativa de P2P solo se consulta
     * si la primera falla) y omite la sincronización si los datos tienen menos de 10 minutos,
     * salvo que [force] sea `true`.
     * @param force ignora el intervalo mínimo del modo ahorro (p. ej. pull-to-refresh manual).
     */
    suspend fun refreshRates(
        fromBackgroundSchedule: Boolean = false,
        lowDataMode: Boolean = false,
        force: Boolean = false
    ): RefreshResult = withContext(Dispatchers.IO) {
        val cached = rateDao.getAllRatesList()
        try {
            val now = System.currentTimeMillis()

            if (lowDataMode && !force && isCacheFresh(cached, now)) {
                return@withContext RefreshResult(RefreshStatus.SUCCESS, cached, updatedRates = cached)
            }

            val prices = fetchPrices(lowDataMode)
            val currentById = cached.associateBy { it.currencyId }
            val todayStart = DayBounds.startOfDay(now)

            val updated = mutableListOf<RateEntity>()
            val failed = mutableListOf<String>()
            for (definition in DEFINITIONS) {
                val basePrice = prices.baseFor(definition.feed)
                if (basePrice == null) {
                    failed.add(definition.name)
                    continue
                }
                val price = MoneyMath.applyFactor(basePrice, definition.factor)
                updated.add(buildRate(definition, price, currentById[definition.id], now, todayStart))
            }

            if (updated.isEmpty()) {
                return@withContext RefreshResult(RefreshStatus.OFFLINE, cached, failedSources = failed)
            }

            val dateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())
            val todayLabel = dateFormat.format(Date(now))
            val todayPoints = updated.map {
                HistoricalRateEntity(
                    currencyId = it.currencyId,
                    priceVes = it.priceVes,
                    timestamp = now,
                    dateFormatted = todayLabel
                )
            }
            rateDao.saveRatesWithTodayHistory(updated, todayPoints, todayStart, DayBounds.endOfDay(now))

            if (rateDao.getHistoryCount("USD_BCV") < MIN_HISTORY_POINTS) {
                syncHistoricalRates()
            }

            // Suscripciones de subida/bajada: solo en segundo plano; en primer plano solo se fija la base.
            if (fromBackgroundSchedule) {
                checkRateChangeSubscriptions(updated)
            } else {
                initializeLastNotifiedPricesSilently(updated)
            }

            checkAlerts(updated)

            val status = if (failed.isEmpty()) RefreshStatus.SUCCESS else RefreshStatus.PARTIAL
            RefreshResult(status, rateDao.getAllRatesList(), updated, failed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error al refrescar tasas, se usan los datos guardados: ${e.message}", e)
            RefreshResult(RefreshStatus.OFFLINE, cached)
        }
    }

    private fun isCacheFresh(cached: List<RateEntity>, now: Long): Boolean {
        if (DEFINITIONS.any { def -> cached.none { it.currencyId == def.id } }) return false
        val oldest = cached.minOf { it.lastUpdated }
        return now - oldest in 0 until LOW_DATA_MIN_INTERVAL_MS
    }

    /** Precios base obtenidos de la red en una sincronización. `null` = fuente sin dato válido. */
    private data class FetchedPrices(val usd: Double?, val eur: Double?, val p2p: Double?) {
        fun baseFor(feed: Feed): Double? = when (feed) {
            Feed.USD -> usd
            Feed.EUR -> eur
            Feed.P2P -> p2p
        }
    }

    private suspend fun fetchPrices(lowDataMode: Boolean): FetchedPrices = coroutineScope {
        val usdDeferred = async { attempt("dólar oficial") { apiService.getDolarOficial() }.getOrNull().bestPrice() }
        val eurDeferred = async { attempt("euro oficial") { apiService.getEuroOficial() }.getOrNull().bestPrice() }
        val paraleloDeferred = async { attempt("dólar paralelo") { apiService.getDolarParalelo() }.getOrNull().bestPrice() }

        val usd = usdDeferred.await()
        val eur = eurDeferred.await()
        val paralelo = paraleloDeferred.await()

        val p2p = if (lowDataMode) {
            // Modo ahorro: Yadio solo se consulta si el dólar paralelo no respondió.
            paralelo ?: fetchYadio()
        } else {
            fetchYadio() ?: paralelo
        }
        FetchedPrices(usd = usd, eur = eur, p2p = p2p)
    }

    private suspend fun fetchYadio(): Double? {
        val response = attempt("Yadio") { apiService.getYadioRate() }.getOrNull() ?: return null
        return listOf(response.rate, response.usd, response.price).firstOrNull { MoneyMath.isValidPrice(it) }
    }

    private fun DolarApiResponse?.bestPrice(): Double? =
        this?.let { listOf(it.promedio, it.precio).firstOrNull { p -> MoneyMath.isValidPrice(p) } }

    private suspend fun buildRate(
        definition: RateDefinition,
        newPrice: Double,
        current: RateEntity?,
        now: Long,
        todayStart: Long
    ): RateEntity {
        val previousHistorical = rateDao.getPreviousHistoricalPrice(definition.id, todayStart)
        val previousClose = when {
            MoneyMath.isValidPrice(previousHistorical) -> previousHistorical!!
            current != null && MoneyMath.isValidPrice(current.priceVes) && current.priceVes != newPrice -> current.priceVes
            current != null && MoneyMath.isValidPrice(current.previousClose) -> current.previousClose
            else -> newPrice // sin referencia real: variación 0, nunca una variación inventada
        }

        // Máximo/mínimo del día en curso: se reinician al cambiar de día calendario.
        val today = current?.takeIf { DayBounds.isSameDay(it.lastUpdated, now) }
        val high = today?.high24h?.takeIf { MoneyMath.isValidPrice(it) }?.let { maxOf(newPrice, it) } ?: newPrice
        val low = today?.low24h?.takeIf { MoneyMath.isValidPrice(it) }?.let { minOf(newPrice, it) } ?: newPrice

        return RateEntity(
            currencyId = definition.id,
            name = definition.name,
            symbol = definition.symbol,
            priceVes = newPrice,
            changePercent = MoneyMath.changePercent(newPrice, previousClose),
            changeAmount = MoneyMath.changeAmount(newPrice, previousClose),
            lastUpdated = now,
            source = definition.source,
            high24h = high,
            low24h = low,
            previousClose = previousClose
        )
    }

    /** Ejecuta una llamada de red registrando el fallo (sin tragarlo en silencio). */
    private suspend fun <T> attempt(source: String, block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fallo al consultar $source: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    private fun List<HistoricoRateDto>?.toEntities(currencyId: String, factor: BigDecimal): List<HistoricalRateEntity> {
        if (this == null) return emptyList()
        val apiDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayDateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())
        return takeLast(HISTORY_DAYS).mapNotNull { item ->
            val price = item.promedio?.takeIf { MoneyMath.isValidPrice(it) } ?: return@mapNotNull null
            val date = item.fecha?.let { runCatching { apiDateFormat.parse(it) }.getOrNull() } ?: return@mapNotNull null
            HistoricalRateEntity(
                currencyId = currencyId,
                priceVes = MoneyMath.applyFactor(price, factor),
                timestamp = date.time,
                dateFormatted = displayDateFormat.format(date)
            )
        }
    }

    private suspend fun initializeLastNotifiedPricesSilently(rates: List<RateEntity>) {
        if (notificationPreferences == null) return
        val settingsMap = notificationPreferences.getSettingsSuspend().associateBy { it.currencyId }
        for (rate in rates) {
            val setting = settingsMap[rate.currencyId] ?: continue
            if (setting.lastNotifiedPrice <= 0.0) {
                notificationPreferences.updateLastNotifiedPriceSuspend(rate.currencyId, rate.priceVes)
            }
        }
    }

    private suspend fun checkRateChangeSubscriptions(newRates: List<RateEntity>) {
        if (notificationPreferences == null || notificationHelper == null) return

        val settingsMap = notificationPreferences.getSettingsSuspend().associateBy { it.currencyId }

        for (newRate in newRates) {
            val setting = settingsMap[newRate.currencyId] ?: continue
            if (!setting.isEnabled) continue

            // Si es la primera vez que se evalúa la tasa, guardamos la base y continuamos
            // para no disparar notificaciones masivas de golpe
            if (setting.lastNotifiedPrice <= 0.0) {
                notificationPreferences.updateLastNotifiedPriceSuspend(newRate.currencyId, newRate.priceVes)
                continue
            }

            val previousPrice = setting.lastNotifiedPrice
            if (previousPrice == newRate.priceVes) continue

            val delta = newRate.priceVes - previousPrice
            val percentChange = abs((delta / previousPrice) * 100.0)

            if (percentChange >= setting.minPercentThreshold) {
                val isRise = delta > 0
                val shouldNotify = if (isRise) setting.notifyOnRise else setting.notifyOnFall
                if (shouldNotify) {
                    notificationHelper.sendRateChangeNotification(
                        currencyId = newRate.currencyId,
                        currencyName = newRate.name,
                        oldPrice = previousPrice,
                        newPrice = newRate.priceVes,
                        isRise = isRise
                    )
                    notificationPreferences.updateLastNotifiedPriceSuspend(newRate.currencyId, newRate.priceVes)
                }
            }
        }
    }

    /** Evalúa las alertas de precio objetivo. Recibe solo precios frescos de la red. */
    private suspend fun checkAlerts(freshRates: List<RateEntity>) {
        val activeAlerts = alertDao.getActiveAlerts()
        val ratesMap = freshRates.associateBy { it.currencyId }
        val now = System.currentTimeMillis()

        for (alert in activeAlerts) {
            val rate = ratesMap[alert.currencyId] ?: continue
            val isTriggered = when (alert.direction) {
                AlertDirection.ABOVE -> rate.priceVes >= alert.targetPrice
                AlertDirection.BELOW -> rate.priceVes <= alert.targetPrice
            }

            if (isTriggered && !alert.isTriggered) {
                alertDao.setAlertTriggered(
                    alertId = alert.id,
                    isTriggered = true,
                    triggeredAt = now,
                    triggeredPrice = rate.priceVes
                )
                // Fire system notification for target alert
                notificationHelper?.sendTargetAlertNotification(alert, rate.priceVes)
            }
        }
    }

    suspend fun createAlert(
        currencyId: String,
        currencyName: String,
        targetPrice: Double,
        direction: AlertDirection,
        note: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val alert = AlertEntity(
            currencyId = currencyId,
            currencyName = currencyName,
            targetPrice = targetPrice,
            direction = direction,
            isActive = true,
            isTriggered = false,
            createdAt = System.currentTimeMillis(),
            note = note
        )
        alertDao.insertAlert(alert)
    }

    suspend fun toggleAlert(alert: AlertEntity) = withContext(Dispatchers.IO) {
        alertDao.updateAlert(alert.copy(isActive = !alert.isActive))
    }

    suspend fun resetAlert(alert: AlertEntity) = withContext(Dispatchers.IO) {
        alertDao.setAlertTriggered(alert.id, isTriggered = false, triggeredAt = null, triggeredPrice = null)
    }

    suspend fun deleteAlert(alert: AlertEntity) = withContext(Dispatchers.IO) {
        alertDao.deleteAlert(alert)
    }

    suspend fun deleteAlertById(id: Long) = withContext(Dispatchers.IO) {
        alertDao.deleteAlertById(id)
    }

    private enum class Feed { USD, EUR, P2P }

    private data class RateDefinition(
        val id: String,
        val name: String,
        val symbol: String,
        val source: String,
        val feed: Feed,
        val factor: BigDecimal = BigDecimal.ONE
    )

    companion object {
        private const val TAG = "RateRepository"

        private const val HISTORY_DAYS = 60
        private const val MIN_HISTORY_POINTS = 10
        private const val HISTORY_RETENTION_MS = 400L * 24 * 60 * 60 * 1000
        private const val LOW_DATA_MIN_INTERVAL_MS = 10L * 60 * 1000

        /** Binance/OKX no se consultan directamente: se estiman desde la referencia P2P (±0.2%). */
        private val BINANCE_FACTOR = BigDecimal("1.002")
        private val OKX_FACTOR = BigDecimal("0.998")

        private val DEFINITIONS = listOf(
            RateDefinition("USD_BCV", "Dólar BCV", "USD", "Banco Central de Venezuela", Feed.USD),
            RateDefinition("EUR_BCV", "Euro BCV", "EUR", "Banco Central de Venezuela", Feed.EUR),
            RateDefinition("USDT_BINANCE", "USDT Binance (P2P)", "USDT", "Binance P2P · estimado", Feed.P2P, BINANCE_FACTOR),
            RateDefinition("USDT_OKX", "USDT OKX (P2P)", "USDT", "OKX P2P · estimado", Feed.P2P, OKX_FACTOR)
        )

        /** Construye el repositorio con la base de datos real de la app. */
        fun create(
            context: Context,
            notificationHelper: NotificationHelper? = null,
            notificationPreferences: NotificationPreferences? = null
        ): RateRepository {
            val database = AppDatabase.getDatabase(context)
            return RateRepository(
                rateDao = database.rateDao(),
                alertDao = database.alertDao(),
                notificationHelper = notificationHelper,
                notificationPreferences = notificationPreferences
            )
        }
    }
}
