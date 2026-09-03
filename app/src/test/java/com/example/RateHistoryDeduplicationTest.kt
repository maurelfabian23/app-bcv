package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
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

    @Test
    fun testDeduplicateHistoryKeepsOnlyLatestPerDay() = runBlocking {
        // Insert multiple entries for the same date "03/09"
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 65.80,
                timestamp = 1000L,
                dateFormatted = "03/09"
            )
        )
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 804.81,
                timestamp = 2000L,
                dateFormatted = "03/09"
            )
        )
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 804.81,
                timestamp = 3000L,
                dateFormatted = "03/09"
            )
        )

        // Also insert previous day "02/09"
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 801.18,
                timestamp = 500L,
                dateFormatted = "02/09"
            )
        )

        val beforeCount = rateDao.getHistoryCount("USD_BCV")
        assertEquals(4, beforeCount)

        // Run deduplication
        rateDao.deduplicateHistory()

        val afterCount = rateDao.getHistoryCount("USD_BCV")
        assertEquals(2, afterCount)

        val remaining = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(2, remaining.size)
        assertEquals("02/09", remaining[0].dateFormatted)
        assertEquals("03/09", remaining[1].dateFormatted)
        assertEquals(804.81, remaining[1].priceVes, 0.001)
    }

    @Test
    fun testDeleteOutdatedHistoryCleansLowHistoricalValues() = runBlocking {
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 65.80,
                timestamp = 1000L,
                dateFormatted = "01/09"
            )
        )
        rateDao.insertHistoryRate(
            HistoricalRateEntity(
                currencyId = "USD_BCV",
                priceVes = 804.81,
                timestamp = 2000L,
                dateFormatted = "03/09"
            )
        )

        rateDao.deleteOutdatedHistory()

        val remaining = rateDao.getHistorySince("USD_BCV", 0L)
        assertEquals(1, remaining.size)
        assertEquals(804.81, remaining[0].priceVes, 0.001)
    }
}
