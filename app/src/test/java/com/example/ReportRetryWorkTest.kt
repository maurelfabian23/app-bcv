package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.notifications.RateAlarmScheduler
import com.example.data.worker.RateSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Si la alarma suena sin conexión, el reporte queda en cola (un solo pendiente por tipo) hasta que haya red. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReportRetryWorkTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runCatching { WorkManager.initialize(context, Configuration.Builder().build()) }
    }

    private fun workInfos(action: String) =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(RateSyncWorker.reportRetryWorkName(action)).get()

    @Test
    fun offlineAlarmEnqueuesOneWaitingRetryPerReportType() {
        RateSyncWorker.scheduleReportRetry(context, RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM)
        RateSyncWorker.scheduleReportRetry(context, RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM)
        RateSyncWorker.scheduleReportRetry(context, RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM)

        val bcv = workInfos(RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM)
        val usdt = workInfos(RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM)

        // El segundo encolado del mismo tipo reemplaza al primero (el anterior queda cancelado).
        assertEquals(1, bcv.count { it.state == WorkInfo.State.ENQUEUED })
        assertEquals(1, usdt.count { it.state == WorkInfo.State.ENQUEUED })
        assertTrue(RateSyncWorker.REPORT_VALIDITY_MS > 0 && RateSyncWorker.MAX_REPORT_ATTEMPTS >= 1)
    }
}
