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
}
