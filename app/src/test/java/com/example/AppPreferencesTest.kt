package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppPreferences
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppPreferencesTest {

    @Test
    fun settingsArePersistedAndReadBackFromANewInstance() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)

        assertTrue(prefs.isLowDataMode()) // valor por defecto

        prefs.setThemeMode(ThemeMode.DARK)
        prefs.setDynamicColor(false)
        prefs.setLowDataMode(false)

        // Una instancia nueva (p. ej. un worker en segundo plano) ve los mismos valores
        val reread = AppPreferences(context).getSettings()
        assertEquals(ThemeMode.DARK, reread.themeMode)
        assertFalse(reread.dynamicColor)
        assertFalse(AppPreferences(context).isLowDataMode())
    }

    @Test
    fun backgroundScheduleSettingsArePersistedAndClamped() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)

        // El DataStore es un singleton del proceso: se parte de los valores por defecto
        prefs.setOnboardingDone(false)
        prefs.setSyncIntervalMinutes(30)
        prefs.setBcvReportHour(8)
        prefs.setUsdtStartHour(8)
        prefs.setUsdtEndHour(22)
        val defaults = prefs.getSettings()
        assertEquals(30, defaults.syncIntervalMinutes)
        assertEquals(8, defaults.bcvReportHour)
        assertEquals(8, defaults.usdtStartHour)
        assertEquals(22, defaults.usdtEndHour)
        assertFalse(defaults.onboardingDone)

        prefs.setSyncIntervalMinutes(60)
        prefs.setBcvReportHour(9)
        prefs.setUsdtStartHour(10)
        prefs.setUsdtEndHour(20)
        prefs.setOnboardingDone(true)

        val saved = AppPreferences(context).getSettings()
        assertEquals(60, saved.syncIntervalMinutes)
        assertEquals(9, saved.bcvReportHour)
        assertEquals(10, saved.usdtStartHour)
        assertEquals(20, saved.usdtEndHour)
        assertTrue(saved.onboardingDone)

        // Valores fuera de rango se corrigen en lugar de guardarse tal cual
        prefs.setSyncIntervalMinutes(7)
        prefs.setBcvReportHour(23)
        prefs.setUsdtEndHour(3)
        val clamped = prefs.getSettings()
        assertEquals(30, clamped.syncIntervalMinutes)
        assertEquals(12, clamped.bcvReportHour)
        assertEquals(14, clamped.usdtEndHour)
    }
}
