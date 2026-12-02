package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlertDirection
import com.example.data.local.AppDatabase
import com.example.data.remote.DolarApiResponse
import com.example.data.remote.HistoricoRateDto
import com.example.data.remote.RateApiService
import com.example.data.remote.YadioRateResponse
import com.example.data.repository.RateRepository
import com.example.data.repository.RefreshStatus
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** API falsa: un valor `null` simula un fallo de red (IOException). */
private class FakeRateApi : RateApiService {
    var usd: DolarApiResponse? = DolarApiResponse(promedio = 100.0)
    var eur: DolarApiResponse? = DolarApiResponse(promedio = 110.0)
    var paralelo: DolarApiResponse? = DolarApiResponse(promedio = 150.0)
    var yadio: YadioRateResponse? = YadioRateResponse(rate = 160.0)
    val calls = CopyOnWriteArrayList<String>()

    fun failAll() {
        usd = null; eur = null; paralelo = null; yadio = null
    }

    private fun <T> respond(name: String, value: T?): T {
        calls.add(name)
        return value ?: throw IOException("sin red ($name)")
    }

    override suspend fun getDolarOficial() = respond("usd", usd)
    override suspend fun getEuroOficial() = respond("eur", eur)
    override suspend fun getDolarParalelo() = respond("paralelo", paralelo)
    override suspend fun getYadioRate() = respond("yadio", yadio)
    override suspend fun getHistoricoDolarOficial(): List<HistoricoRateDto> = respond("h_usd", null)
    override suspend fun getHistoricoEuroOficial(): List<HistoricoRateDto> = respond("h_eur", null)
    override suspend fun getHistoricoDolarParalelo(): List<HistoricoRateDto> = respond("h_par", null)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RateRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var api: FakeRateApi
    private lateinit var repository: RateRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        api = FakeRateApi()
        repository = RateRepository(database.rateDao(), database.alertDao(), api)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun offlineWithEmptyDatabaseInventsNothing() = runBlocking {
        api.failAll()

        val result = repository.refreshRates()

        assertEquals(RefreshStatus.OFFLINE, result.status)
        assertTrue(result.rates.isEmpty())
        assertTrue(database.rateDao().getAllRatesList().isEmpty())
        assertEquals(0, database.rateDao().getHistoryCount("USD_BCV"))
    }

    @Test
    fun initializeDataDoesNotSeedFakeRatesOrHistory() = runBlocking {
        api.failAll()

        repository.initializeData(lowDataMode = false)

        assertTrue(database.rateDao().getAllRatesList().isEmpty())
        assertEquals(0, database.rateDao().getHistoryCount("USD_BCV"))
    }

    @Test
    fun successStoresAllThreeRatesFromRealResponses() = runBlocking {
        val result = repository.refreshRates()

        assertEquals(RefreshStatus.SUCCESS, result.status)
        val byId = result.rates.associateBy { it.currencyId }
        assertEquals(100.0, byId.getValue("USD_BCV").priceVes, 0.0)
        assertEquals(110.0, byId.getValue("EUR_BCV").priceVes, 0.0)
        // Yadio (160) tiene prioridad en modo estándar y se guarda tal cual, sin diferenciales inventados.
        assertEquals(160.0, byId.getValue("USDT_P2P").priceVes, 0.0)
        assertEquals(setOf("USD_BCV", "EUR_BCV", "USDT_P2P"), byId.keys)
        assertEquals(1, database.rateDao().getHistoryCount("USD_BCV"))
    }

    @Test
    fun widgetCallbackRunsOnlyWhenNewRatesAreSaved() = runBlocking {
        var saved = 0
        val withCallback = RateRepository(database.rateDao(), database.alertDao(), api, onRatesSaved = { saved++ })

        api.failAll()
        withCallback.refreshRates()
        assertEquals("sin red no hay datos nuevos que mostrar", 0, saved)

        api.usd = DolarApiResponse(promedio = 100.0)
        api.eur = DolarApiResponse(promedio = 110.0)
        api.yadio = YadioRateResponse(rate = 160.0)
        withCallback.refreshRates()
        assertEquals(1, saved)
    }

    @Test
    fun firstRefreshHasNoInventedChange() = runBlocking {
        val usd = repository.refreshRates().rates.first { it.currencyId == "USD_BCV" }

        assertEquals(0.0, usd.changeAmount, 0.0)
        assertEquals(0.0, usd.changePercent, 0.0)
        assertEquals(usd.priceVes, usd.high24h, 0.0)
        assertEquals(usd.priceVes, usd.low24h, 0.0)
    }

    @Test
    fun failedSourceKeepsLastStoredValueAndReportsPartial() = runBlocking {
        repository.refreshRates()
        api.usd = null
        api.eur = DolarApiResponse(promedio = 120.0)

        val result = repository.refreshRates()

        assertEquals(RefreshStatus.PARTIAL, result.status)
        assertEquals(listOf("Dólar BCV"), result.failedSources)
        assertFalse(result.updatedRates.any { it.currencyId == "USD_BCV" })
        val byId = result.rates.associateBy { it.currencyId }
        assertEquals(100.0, byId.getValue("USD_BCV").priceVes, 0.0)
        assertEquals(120.0, byId.getValue("EUR_BCV").priceVes, 0.0)
    }

    @Test
    fun invalidPricesAreTreatedAsFailures() = runBlocking {
        api.usd = DolarApiResponse(promedio = 0.0, precio = -1.0)

        val result = repository.refreshRates()

        assertEquals(RefreshStatus.PARTIAL, result.status)
        assertTrue(result.failedSources.contains("Dólar BCV"))
        assertTrue(result.rates.none { it.currencyId == "USD_BCV" })
    }

    @Test
    fun p2pFallsBackToParaleloWhenYadioFails() = runBlocking {
        api.yadio = null

        val usdt = repository.refreshRates().rates.first { it.currencyId == "USDT_P2P" }

        assertEquals(150.0, usdt.priceVes, 0.0)
    }

    @Test
    fun p2pIsMissingWhenNoSourceAnswers() = runBlocking {
        api.yadio = null
        api.paralelo = null

        val result = repository.refreshRates()

        assertEquals(RefreshStatus.PARTIAL, result.status)
        assertTrue(result.failedSources.contains("USDT P2P"))
        assertEquals(setOf("USD_BCV", "EUR_BCV"), result.rates.map { it.currencyId }.toSet())
    }

    @Test
    fun alertsAreNotEvaluatedWithCachedPricesWhenOffline() = runBlocking {
        repository.refreshRates() // USD = 100
        repository.createAlert("USD_BCV", "Dólar BCV", 110.0, AlertDirection.BELOW)
        api.failAll()

        repository.refreshRates()
        assertFalse(database.alertDao().getActiveAlerts().single().isTriggered)

        api.usd = DolarApiResponse(promedio = 105.0)
        api.eur = DolarApiResponse(promedio = 110.0)
        repository.refreshRates()
        assertTrue(database.alertDao().getActiveAlerts().single().isTriggered)
    }

    @Test
    fun lowDataModeSkipsYadioWhenParaleloAnswers() = runBlocking {
        repository.refreshRates(lowDataMode = true)

        assertFalse(api.calls.contains("yadio"))
        assertTrue(api.calls.containsAll(listOf("usd", "eur", "paralelo")))
    }

    @Test
    fun lowDataModeUsesYadioOnlyAsFallback() = runBlocking {
        api.paralelo = null

        val usdt = repository.refreshRates(lowDataMode = true).rates.first { it.currencyId == "USDT_P2P" }

        assertTrue(api.calls.contains("yadio"))
        assertEquals(160.0, usdt.priceVes, 0.0)
    }

    @Test
    fun lowDataModeSkipsNetworkWhenCacheIsFreshUnlessForced() = runBlocking {
        repository.refreshRates(lowDataMode = true)
        api.calls.clear()

        val skipped = repository.refreshRates(lowDataMode = true)
        assertEquals(RefreshStatus.SUCCESS, skipped.status)
        assertTrue(api.calls.isEmpty())

        repository.refreshRates(lowDataMode = true, force = true)
        assertTrue(api.calls.isNotEmpty())
    }

    @Test
    fun standardModeAlwaysHitsTheNetwork() = runBlocking {
        repository.refreshRates(lowDataMode = false)
        api.calls.clear()

        repository.refreshRates(lowDataMode = false)

        assertTrue(api.calls.containsAll(listOf("usd", "eur", "paralelo", "yadio")))
    }

    @Test
    fun highAndLowTrackTheDayAndChangeUsesPreviousDay() = runBlocking {
        repository.refreshRates()
        api.usd = DolarApiResponse(promedio = 90.0)
        repository.refreshRates()
        api.usd = DolarApiResponse(promedio = 95.0)
        val usd = repository.refreshRates().rates.first { it.currencyId == "USD_BCV" }

        assertEquals(100.0, usd.high24h, 0.0)
        assertEquals(90.0, usd.low24h, 0.0)
        assertEquals(95.0, repository.ratesFlow.first().first { it.currencyId == "USD_BCV" }.priceVes, 0.0)
    }
}
