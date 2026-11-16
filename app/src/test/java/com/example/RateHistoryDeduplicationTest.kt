package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DayBounds
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.RateDao
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RateHistoryDeduplicationTest {

    private lateinit var database: AppDatabase
    private lateinit var rateDao: RateDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        rateDao = database.rateDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val hour = 60L * 60 * 1000

    private fun point(price: Double, timestamp: Long, currencyId: String = "USD_BCV") =
        HistoricalRateEntity(
            currencyId = currencyId,
            priceVes = price,
            timestamp = timestamp,
            dateFormatted = "dd/MM"
        )

    @Test
    fun testDeduplicateHistoryKeepsOnlyLatestPerDay() = runBlocking {
        val today = DayBounds.startOfDay(1_700_000_000_000L)
        val yesterday = today - 12 * hour

        // Tres puntos el mismo día (se conserva el último insertado) y uno del día anterior
        rateDao.insertHistoryRate(point(65.80, today + 1 * hour))
        rateDao.insertHistoryRate(point(804.81, today + 2 * hour))
        rateDao.insertHistoryRate(point(805.10, today + 3 * hour))
        rateDao.insertHistoryRate(point(801.18, yesterday))

        assertEquals(4, rateDao.getHistoryCount("USD_BCV"))

        rateDao.deduplicateHistory()

        val remaining = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(2, remaining.size)
        assertEquals(801.18, remaining[0].priceVes, 0.001)
        assertEquals(805.10, remaining[1].priceVes, 0.001)
    }

    @Test
    fun testDeduplicateDoesNotMergeSameDayAndMonthOfDifferentYears() = runBlocking {
        val thisYear = DayBounds.startOfDay(1_700_000_000_000L)
        val lastYear = thisYear - 365L * 24 * hour

        rateDao.insertHistoryRate(point(500.0, lastYear + hour))
        rateDao.insertHistoryRate(point(800.0, thisYear + hour))

        rateDao.deduplicateHistory()

        assertEquals(2, rateDao.getHistoryCount("USD_BCV"))
    }

    @Test
    fun testDeduplicateKeepsOnePointPerCurrencyPerDay() = runBlocking {
        val today = DayBounds.startOfDay(1_700_000_000_000L)
        rateDao.insertHistoryRate(point(800.0, today + hour, "USD_BCV"))
        rateDao.insertHistoryRate(point(900.0, today + hour, "EUR_BCV"))

        rateDao.deduplicateHistory()

        assertEquals(1, rateDao.getHistoryCount("USD_BCV"))
        assertEquals(1, rateDao.getHistoryCount("EUR_BCV"))
    }

    @Test
    fun testDeleteInvalidHistoryRemovesNonPositivePrices() = runBlocking {
        val today = DayBounds.startOfDay(1_700_000_000_000L)
        rateDao.insertHistoryRate(point(0.0, today - 24 * hour))
        rateDao.insertHistoryRate(point(-5.0, today - 48 * hour))
        rateDao.insertHistoryRate(point(65.80, today - 72 * hour)) // un precio bajo pero positivo es válido
        rateDao.insertHistoryRate(point(804.81, today))

        rateDao.deleteInvalidHistory()

        val remaining = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(2, remaining.size)
        assertTrue(remaining.all { it.priceVes > 0.0 })
    }

    @Test
    fun testReplaceHistoryReplacesOnlyRequestedCurrencies() = runBlocking {
        val today = DayBounds.startOfDay(1_700_000_000_000L)
        rateDao.insertHistoryRate(point(1.0, today - 24 * hour, "USD_BCV"))
        rateDao.insertHistoryRate(point(2.0, today - 24 * hour, "EUR_BCV"))

        rateDao.replaceHistory(listOf("USD_BCV"), listOf(point(800.0, today), point(801.0, today + hour)))

        val usd = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(1, usd.size) // el reemplazo también deduplica por día
        assertEquals(801.0, usd[0].priceVes, 0.001)
        assertEquals(1, rateDao.getHistoryCount("EUR_BCV"))
    }

    @Test
    fun testSaveRatesWithTodayHistoryReplacesTodayPointAtomically() = runBlocking {
        val now = 1_700_000_000_000L
        val dayStart = DayBounds.startOfDay(now)
        val dayEnd = DayBounds.endOfDay(now)
        rateDao.insertHistoryRate(point(790.0, dayStart - hour))
        rateDao.insertHistoryRate(point(800.0, dayStart + hour))

        rateDao.saveRatesWithTodayHistory(emptyList(), listOf(point(805.0, now)), dayStart, dayEnd)

        val history = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(listOf(790.0, 805.0), history.map { it.priceVes })
        assertEquals(790.0, rateDao.getPreviousHistoricalPrice("USD_BCV", dayStart)!!, 0.001)
    }
}
