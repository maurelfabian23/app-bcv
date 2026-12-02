package com.example

import com.example.data.notifications.RateAlarmScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RateAlarmSchedulerTest {

    @Test
    fun bcv_alarm_same_day_before_8am_targets_today_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.OCTOBER)
            set(Calendar.DAY_OF_MONTH, 26) // Monday
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val targetMillis = RateAlarmScheduler.calculateNextBcvAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(26, targetCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MONDAY, targetCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun bcv_alarm_after_8am_on_weekday_targets_next_day_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.OCTOBER)
            set(Calendar.DAY_OF_MONTH, 26) // Monday
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val targetMillis = RateAlarmScheduler.calculateNextBcvAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(27, targetCal.get(Calendar.DAY_OF_MONTH)) // Tuesday
        assertEquals(Calendar.TUESDAY, targetCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun bcv_alarm_after_8am_on_friday_skips_weekend_targets_monday_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.OCTOBER)
            set(Calendar.DAY_OF_MONTH, 30) // Friday
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val targetMillis = RateAlarmScheduler.calculateNextBcvAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(Calendar.MONDAY, targetCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun bcv_alarm_on_saturday_targets_monday_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.OCTOBER)
            set(Calendar.DAY_OF_MONTH, 31) // Saturday
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val targetMillis = RateAlarmScheduler.calculateNextBcvAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(Calendar.MONDAY, targetCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun usdt_alarm_morning_before_8am_targets_today_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 6)
            set(Calendar.MINUTE, 45)
        }

        val targetMillis = RateAlarmScheduler.calculateNextUsdtAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun usdt_alarm_midday_advances_every_2_hours() {
        val testHours = listOf(8, 10, 12, 14, 16, 18, 20)
        for (h in testHours) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, 5)
            }
            val targetMillis = RateAlarmScheduler.calculateNextUsdtAlarmTime(cal.timeInMillis)
            val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

            assertEquals("Testing after $h:00", h + 2, targetCal.get(Calendar.HOUR_OF_DAY))
            assertEquals(0, targetCal.get(Calendar.MINUTE))
        }
    }

    @Test
    fun usdt_alarm_after_10pm_silences_night_and_targets_tomorrow_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 22)
            set(Calendar.MINUTE, 15) // 10:15 PM
        }

        val targetMillis = RateAlarmScheduler.calculateNextUsdtAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(16, targetCal.get(Calendar.DAY_OF_MONTH)) // Tomorrow
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY)) // 8:00 AM
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun usdt_alarm_at_2am_targets_same_day_8am() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 30) // 2:30 AM (madrugada)
        }

        val targetMillis = RateAlarmScheduler.calculateNextUsdtAlarmTime(cal.timeInMillis)
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }

        assertEquals(15, targetCal.get(Calendar.DAY_OF_MONTH)) // Today
        assertEquals(8, targetCal.get(Calendar.HOUR_OF_DAY)) // 8:00 AM
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun bcv_alarm_uses_the_configured_hour() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026); set(Calendar.MONTH, Calendar.JUNE); set(Calendar.DAY_OF_MONTH, 10) // miércoles
            set(Calendar.HOUR_OF_DAY, 7); set(Calendar.MINUTE, 0)
        }

        val targetCal = Calendar.getInstance().apply {
            timeInMillis = RateAlarmScheduler.calculateNextBcvAlarmTime(cal.timeInMillis, hour = 9)
        }

        assertEquals(10, targetCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, targetCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun usdt_alarm_respects_the_configured_window() {
        fun next(day: Int, hour: Int, minute: Int): Calendar {
            val from = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, day); set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
            }
            return Calendar.getInstance().apply {
                timeInMillis = RateAlarmScheduler.calculateNextUsdtAlarmTime(from.timeInMillis, startHour = 10, endHour = 18)
            }
        }

        // Antes de la ventana: arranca a la primera hora
        assertEquals(10, next(15, 7, 0).get(Calendar.HOUR_OF_DAY))
        // Dentro de la ventana: sigue de 2 en 2 horas
        assertEquals(14, next(15, 12, 5).get(Calendar.HOUR_OF_DAY))
        // Pasada la última hora (18:00): silencio nocturno hasta mañana a las 10:00
        val night = next(15, 18, 30)
        assertEquals(16, night.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, night.get(Calendar.HOUR_OF_DAY))
    }
}
