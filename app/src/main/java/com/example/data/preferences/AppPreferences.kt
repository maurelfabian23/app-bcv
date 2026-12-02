package com.example.data.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_preferences"
)

/** Valores de las preferencias generales de la app. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    val lowDataMode: Boolean = true,
    /** Cada cuántos minutos el worker periódico sincroniza (ver [SYNC_INTERVAL_OPTIONS]). */
    val syncIntervalMinutes: Int = DEFAULT_SYNC_INTERVAL_MINUTES,
    /** Hora (0-23) del reporte matutino del dólar y el euro BCV, de lunes a viernes. */
    val bcvReportHour: Int = DEFAULT_BCV_REPORT_HOUR,
    /** Primera hora del día en que se envía el reporte USDT P2P (cada 2 h). Antes de ella hay silencio. */
    val usdtStartHour: Int = DEFAULT_USDT_START_HOUR,
    /** Última hora del día en que se envía el reporte USDT P2P. Después de ella hay silencio nocturno. */
    val usdtEndHour: Int = DEFAULT_USDT_END_HOUR,
    /** `true` cuando el usuario ya vio (o saltó) la guía inicial de permisos. */
    val onboardingDone: Boolean = false
) {
    companion object {
        const val DEFAULT_SYNC_INTERVAL_MINUTES = 30
        /** Mínimo que permite WorkManager para trabajos periódicos es 15 min. */
        val SYNC_INTERVAL_OPTIONS = listOf(15, 30, 60)
        const val DEFAULT_BCV_REPORT_HOUR = 8
        val BCV_REPORT_HOUR_RANGE = 6..12
        const val DEFAULT_USDT_START_HOUR = 8
        const val DEFAULT_USDT_END_HOUR = 22
        val USDT_START_HOUR_RANGE = 5..12
        val USDT_END_HOUR_RANGE = 14..23
    }
}

/**
 * Preferencias generales (tema, color dinámico y modo de ahorro de datos) persistidas
 * con DataStore para que sobrevivan al cierre de la app y sean legibles desde los
 * workers y receivers de segundo plano.
 */
class AppPreferences(private val context: Context) {

    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamicColor = booleanPreferencesKey("dynamic_color")
    private val keyLowDataMode = booleanPreferencesKey("low_data_mode")
    private val keySyncInterval = intPreferencesKey("sync_interval_minutes")
    private val keyBcvHour = intPreferencesKey("bcv_report_hour")
    private val keyUsdtStartHour = intPreferencesKey("usdt_start_hour")
    private val keyUsdtEndHour = intPreferencesKey("usdt_end_hour")
    private val keyOnboardingDone = booleanPreferencesKey("onboarding_done")

    val settingsFlow: Flow<AppSettings> = context.appDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs.toSettings() }

    suspend fun getSettings(): AppSettings = try {
        context.appDataStore.data.first().toSettings()
    } catch (_: IOException) {
        AppSettings()
    }

    suspend fun isLowDataMode(): Boolean = getSettings().lowDataMode

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.appDataStore.edit { it[keyDynamicColor] = enabled }
    }

    suspend fun setLowDataMode(enabled: Boolean) {
        context.appDataStore.edit { it[keyLowDataMode] = enabled }
    }

    suspend fun setSyncIntervalMinutes(minutes: Int) {
        val valid = if (minutes in AppSettings.SYNC_INTERVAL_OPTIONS) minutes else AppSettings.DEFAULT_SYNC_INTERVAL_MINUTES
        context.appDataStore.edit { it[keySyncInterval] = valid }
    }

    suspend fun setBcvReportHour(hour: Int) {
        context.appDataStore.edit { it[keyBcvHour] = hour.coerceIn(AppSettings.BCV_REPORT_HOUR_RANGE) }
    }

    suspend fun setUsdtStartHour(hour: Int) {
        context.appDataStore.edit { it[keyUsdtStartHour] = hour.coerceIn(AppSettings.USDT_START_HOUR_RANGE) }
    }

    suspend fun setUsdtEndHour(hour: Int) {
        context.appDataStore.edit { it[keyUsdtEndHour] = hour.coerceIn(AppSettings.USDT_END_HOUR_RANGE) }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.appDataStore.edit { it[keyOnboardingDone] = done }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = this[keyTheme]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: defaults.themeMode,
            dynamicColor = this[keyDynamicColor] ?: defaults.dynamicColor,
            lowDataMode = this[keyLowDataMode] ?: defaults.lowDataMode,
            syncIntervalMinutes = this[keySyncInterval]?.takeIf { it in AppSettings.SYNC_INTERVAL_OPTIONS }
                ?: defaults.syncIntervalMinutes,
            bcvReportHour = this[keyBcvHour]?.coerceIn(AppSettings.BCV_REPORT_HOUR_RANGE) ?: defaults.bcvReportHour,
            usdtStartHour = this[keyUsdtStartHour]?.coerceIn(AppSettings.USDT_START_HOUR_RANGE) ?: defaults.usdtStartHour,
            usdtEndHour = this[keyUsdtEndHour]?.coerceIn(AppSettings.USDT_END_HOUR_RANGE) ?: defaults.usdtEndHour,
            onboardingDone = this[keyOnboardingDone] ?: defaults.onboardingDone
        )
    }
}
