package com.example.data.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
    val lowDataMode: Boolean = true
)

/**
 * Preferencias generales (tema, color dinámico y modo de ahorro de datos) persistidas
 * con DataStore para que sobrevivan al cierre de la app y sean legibles desde los
 * workers y receivers de segundo plano.
 */
class AppPreferences(private val context: Context) {

    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamicColor = booleanPreferencesKey("dynamic_color")
    private val keyLowDataMode = booleanPreferencesKey("low_data_mode")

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

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = this[keyTheme]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: defaults.themeMode,
            dynamicColor = this[keyDynamicColor] ?: defaults.dynamicColor,
            lowDataMode = this[keyLowDataMode] ?: defaults.lowDataMode
        )
    }
}
