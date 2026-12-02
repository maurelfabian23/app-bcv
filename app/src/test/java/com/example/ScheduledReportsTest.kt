package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.RateEntity
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.NotificationPreferences
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.remote.DolarApiResponse
import com.example.data.remote.HistoricoRateDto
import com.example.data.remote.RateApiService
import com.example.data.remote.YadioRateResponse
import com.example.data.repository.RateRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** API falsa con precios editables para provocar cambios entre sincronizaciones. */
private class PriceApi(var usd: Double = 100.0) : RateApiService {
    override suspend fun getDolarOficial() = DolarApiResponse(promedio = usd)
    override suspend fun getEuroOficial() = DolarApiResponse(promedio = 110.0)
    override suspend fun getDolarParalelo() = DolarApiResponse(promedio = 150.0)
    override suspend fun getYadioRate() = YadioRateResponse(rate = 160.0)
    override suspend fun getHistoricoDolarOficial(): List<HistoricoRateDto> = emptyList()
    override suspend fun getHistoricoEuroOficial(): List<HistoricoRateDto> = emptyList()
    override suspend fun getHistoricoDolarParalelo(): List<HistoricoRateDto> = emptyList()
}

/**
 * Cubre el reparto de responsabilidades en segundo plano: los reportes programados no duplican los avisos
 * de subida/bajada, y solo se envían con precios frescos.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScheduledReportsTest {

    private lateinit var context: Application
    private lateinit var database: AppDatabase
    private lateinit var api: PriceApi
    private lateinit var helper: NotificationHelper
    private lateinit var preferences: NotificationPreferences
    private lateinit var repository: RateRepository
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        api = PriceApi()
        helper = NotificationHelper(context)
        preferences = NotificationPreferences.getInstance(context)
        // El DataStore es compartido entre tests del mismo proceso: se parte siempre de un estado conocido.
        listOf("USD_BCV", "EUR_BCV", "USDT_P2P").forEach { preferences.updateLastNotifiedPriceSuspend(it, 0.0) }
        repository = RateRepository(database.rateDao(), database.alertDao(), api, helper, preferences)
        manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancelAll()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun notificationCount() = shadowOf(manager).size()

    private suspend fun lastNotified(id: String) =
        preferences.getSettingsSuspend().first { it.currencyId == id }.lastNotifiedPrice

    @Test
    fun scheduledRefreshDoesNotSendRateChangeNotifications() = runBlocking {
        repository.refreshRates(fromBackgroundSchedule = true, notifyRateChanges = false)
        assertEquals(100.0, lastNotified("USD_BCV"), 0.0)

        api.usd = 120.0 // +20 %, muy por encima del umbral
        repository.refreshRates(fromBackgroundSchedule = true, notifyRateChanges = false)

        assertEquals(0, notificationCount())
        assertEquals(100.0, lastNotified("USD_BCV"), 0.0)
    }

    @Test
    fun backgroundRefreshStillSendsRateChangeNotifications() = runBlocking {
        repository.refreshRates(fromBackgroundSchedule = true)
        api.usd = 120.0

        repository.refreshRates(fromBackgroundSchedule = true)

        assertTrue(notificationCount() >= 1)
        assertEquals(120.0, lastNotified("USD_BCV"), 0.0)
    }

    @Test
    fun deliveringBcvReportUpdatesLastNotifiedPriceSoWorkerDoesNotRepeatIt() = runBlocking {
        api.usd = 120.0
        val result = repository.refreshRates(fromBackgroundSchedule = true, notifyRateChanges = false)

        val sent = com.example.data.notifications.ScheduledReports.deliver(
            RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM, result.updatedRates, helper, preferences
        )

        assertTrue(sent)
        assertEquals(1, notificationCount())
        assertEquals(120.0, lastNotified("USD_BCV"), 0.0)
        assertEquals(110.0, lastNotified("EUR_BCV"), 0.0)

        // El worker periódico ya no ve cambio respecto al reporte entregado.
        manager.cancelAll()
        repository.refreshRates(fromBackgroundSchedule = true)
        assertEquals(0, notificationCount())
    }

    @Test
    fun noReportIsSentWithoutFreshRates() = runBlocking {
        val sent = com.example.data.notifications.ScheduledReports.deliver(
            RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM, emptyList<RateEntity>(), helper, preferences
        )

        assertFalse(sent)
        assertEquals(0, notificationCount())
    }

    @Test
    fun exactAlarmPermissionStateIsReported() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(RateAlarmScheduler.canScheduleExactAlarms(context))
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertTrue(RateAlarmScheduler.canScheduleExactAlarms(context))
    }
}
