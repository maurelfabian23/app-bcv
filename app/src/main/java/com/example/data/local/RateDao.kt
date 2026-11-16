package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RateDao {
    @Query("SELECT * FROM rates ORDER BY CASE currencyId WHEN 'USD_BCV' THEN 1 WHEN 'EUR_BCV' THEN 2 WHEN 'USDT_BINANCE' THEN 3 WHEN 'USDT_OKX' THEN 4 ELSE 5 END")
    abstract fun getAllRatesFlow(): Flow<List<RateEntity>>

    @Query("SELECT * FROM rates")
    abstract suspend fun getAllRatesList(): List<RateEntity>

    @Query("SELECT * FROM rates WHERE currencyId = :currencyId LIMIT 1")
    abstract suspend fun getRateById(currencyId: String): RateEntity?

    @Query("SELECT * FROM rates WHERE currencyId = :currencyId LIMIT 1")
    abstract fun getRateByIdFlow(currencyId: String): Flow<RateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertOrUpdateRates(rates: List<RateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertOrUpdateRate(rate: RateEntity)

    // Historical queries
    @Query("SELECT * FROM historical_rates WHERE currencyId = :currencyId AND timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    abstract suspend fun getHistorySince(currencyId: String, sinceTimestamp: Long): List<HistoricalRateEntity>

    @Query("SELECT * FROM historical_rates WHERE currencyId = :currencyId ORDER BY timestamp ASC")
    abstract fun getHistoryFlow(currencyId: String): Flow<List<HistoricalRateEntity>>

    @Query("SELECT * FROM historical_rates ORDER BY timestamp ASC, id ASC")
    abstract suspend fun getAllHistory(): List<HistoricalRateEntity>

    @Query("SELECT COUNT(*) FROM historical_rates WHERE currencyId = :currencyId")
    abstract suspend fun getHistoryCount(currencyId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertHistoryRates(history: List<HistoricalRateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertHistoryRate(history: HistoricalRateEntity)

    /** Borra los puntos históricos de una moneda cuyo timestamp está en `[dayStart, dayEnd)`. */
    @Query("DELETE FROM historical_rates WHERE currencyId = :currencyId AND timestamp >= :dayStart AND timestamp < :dayEnd")
    abstract suspend fun deleteHistoryInRange(currencyId: String, dayStart: Long, dayEnd: Long)

    /** Elimina registros corruptos: un precio histórico nunca puede ser cero ni negativo. */
    @Query("DELETE FROM historical_rates WHERE priceVes <= 0.0")
    abstract suspend fun deleteInvalidHistory()

    @Query("DELETE FROM historical_rates WHERE timestamp < :beforeTimestamp")
    abstract suspend fun deleteHistoryBefore(beforeTimestamp: Long)

    @Query("DELETE FROM historical_rates WHERE id IN (:ids)")
    abstract suspend fun deleteHistoryByIds(ids: List<Long>)

    /** Último precio histórico anterior al inicio del día indicado (para calcular la variación diaria). */
    @Query("SELECT priceVes FROM historical_rates WHERE currencyId = :currencyId AND timestamp < :todayStart ORDER BY timestamp DESC LIMIT 1")
    abstract suspend fun getPreviousHistoricalPrice(currencyId: String, todayStart: Long): Double?

    @Query("DELETE FROM historical_rates WHERE currencyId = :currencyId")
    abstract suspend fun clearHistoryForCurrency(currencyId: String)

    /**
     * Conserva un único punto por moneda y día calendario (el de mayor id).
     * El día se calcula con [DayBounds], por lo que incluye el año.
     */
    @Transaction
    open suspend fun deduplicateHistory() {
        val duplicates = getAllHistory()
            .groupBy { it.currencyId to DayBounds.startOfDay(it.timestamp) }
            .values
            .flatMap { sameDay -> sameDay.sortedBy { it.id }.dropLast(1) }
            .map { it.id }
        duplicates.chunked(500).forEach { deleteHistoryByIds(it) }
    }

    /**
     * Guarda tasas frescas y su punto histórico del día de forma atómica: si el proceso
     * muere a mitad, no se pierde el punto de hoy.
     */
    @Transaction
    open suspend fun saveRatesWithTodayHistory(
        rates: List<RateEntity>,
        historyPoints: List<HistoricalRateEntity>,
        dayStart: Long,
        dayEnd: Long
    ) {
        insertOrUpdateRates(rates)
        for (point in historyPoints) {
            deleteHistoryInRange(point.currencyId, dayStart, dayEnd)
            insertHistoryRate(point)
        }
    }

    /** Reemplaza atómicamente el historial de las monedas indicadas por [entities]. */
    @Transaction
    open suspend fun replaceHistory(currencyIds: Collection<String>, entities: List<HistoricalRateEntity>) {
        currencyIds.forEach { clearHistoryForCurrency(it) }
        insertHistoryRates(entities)
        deduplicateHistory()
    }
}
