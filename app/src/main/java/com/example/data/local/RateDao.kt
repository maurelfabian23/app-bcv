package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RateDao {
    @Query("SELECT * FROM rates ORDER BY CASE currencyId WHEN 'USD_BCV' THEN 1 WHEN 'EUR_BCV' THEN 2 WHEN 'USDT_BINANCE' THEN 3 WHEN 'USDT_OKX' THEN 4 ELSE 5 END")
    fun getAllRatesFlow(): Flow<List<RateEntity>>

    @Query("SELECT * FROM rates")
    suspend fun getAllRatesList(): List<RateEntity>

    @Query("SELECT * FROM rates WHERE currencyId = :currencyId LIMIT 1")
    suspend fun getRateById(currencyId: String): RateEntity?

    @Query("SELECT * FROM rates WHERE currencyId = :currencyId LIMIT 1")
    fun getRateByIdFlow(currencyId: String): Flow<RateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateRates(rates: List<RateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateRate(rate: RateEntity)

    // Historical queries
    @Query("SELECT * FROM historical_rates WHERE currencyId = :currencyId AND timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    suspend fun getHistorySince(currencyId: String, sinceTimestamp: Long): List<HistoricalRateEntity>

    @Query("SELECT * FROM historical_rates WHERE currencyId = :currencyId ORDER BY timestamp ASC")
    fun getHistoryFlow(currencyId: String): Flow<List<HistoricalRateEntity>>

    @Query("SELECT COUNT(*) FROM historical_rates WHERE currencyId = :currencyId")
    suspend fun getHistoryCount(currencyId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHistoryRates(history: List<HistoricalRateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryRate(history: HistoricalRateEntity)

    @Query("DELETE FROM historical_rates WHERE currencyId = :currencyId AND dateFormatted = :dateFormatted")
    suspend fun deleteHistoryByDate(currencyId: String, dateFormatted: String)

    @Query("DELETE FROM historical_rates WHERE currencyId IN ('USD_BCV', 'EUR_BCV') AND priceVes < 200.0")
    suspend fun deleteOutdatedHistory()

    @Query("DELETE FROM historical_rates WHERE id NOT IN (SELECT MAX(id) FROM historical_rates GROUP BY currencyId, dateFormatted)")
    suspend fun deduplicateHistory()

    @Query("SELECT priceVes FROM historical_rates WHERE currencyId = :currencyId AND dateFormatted != :todayDateFormatted ORDER BY timestamp DESC LIMIT 1")
    suspend fun getPreviousHistoricalPrice(currencyId: String, todayDateFormatted: String): Double?

    @Query("DELETE FROM historical_rates WHERE currencyId = :currencyId")
    suspend fun clearHistoryForCurrency(currencyId: String)
}

