package com.example.data.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rate_notification_datastore"
)

/**
 * Gestor de preferencias de notificación utilizando Jetpack DataStore Preferences
 * con tipos seguros, reactividad y migración transparente de SharedPreferences.
 */
class NotificationPreferences(context: Context) {

    private val context: Context = context.applicationContext ?: context

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val defaultSettings = listOf(
        RateNotificationSetting(
            currencyId = "USD_BCV",
            currencyName = "Dólar BCV",
            symbol = "USD",
            isEnabled = true,
            notifyOnRise = true,
            notifyOnFall = true,
            minPercentThreshold = 0.1,
            lastNotifiedPrice = 0.0
        ),
        RateNotificationSetting(
            currencyId = "EUR_BCV",
            currencyName = "Euro BCV",
            symbol = "EUR",
            isEnabled = true,
            notifyOnRise = true,
            notifyOnFall = true,
            minPercentThreshold = 0.1,
            lastNotifiedPrice = 0.0
        ),
        RateNotificationSetting(
            currencyId = "USDT_P2P",
            currencyName = "USDT P2P",
            symbol = "USDT",
            isEnabled = true,
            notifyOnRise = true,
            notifyOnFall = true,
            minPercentThreshold = 0.1,
            lastNotifiedPrice = 0.0
        )
    )

    private fun keyEnabled(currencyId: String) = booleanPreferencesKey("pref_${currencyId}_enabled")
    private fun keyNotifyRise(currencyId: String) = booleanPreferencesKey("pref_${currencyId}_rise")
    private fun keyNotifyFall(currencyId: String) = booleanPreferencesKey("pref_${currencyId}_fall")
    private fun keyThreshold(currencyId: String) = doublePreferencesKey("pref_${currencyId}_threshold")
    private fun keyLastPrice(currencyId: String) = doublePreferencesKey("pref_${currencyId}_last_price")

    init {
        migrateFromLegacyPrefsIfNeeded()
    }

    private fun migrateFromLegacyPrefsIfNeeded() {
        val legacyPrefs = context.getSharedPreferences("rate_notification_prefs", Context.MODE_PRIVATE)
        val allLegacy = legacyPrefs.all
        if (allLegacy.isNotEmpty()) {
            scope.launch {
                context.dataStore.edit { prefs ->
                    for (default in defaultSettings) {
                        val rawJson = legacyPrefs.getString("setting_${default.currencyId}", null)
                        if (rawJson != null) {
                            try {
                                val obj = JSONObject(rawJson)
                                prefs[keyEnabled(default.currencyId)] = obj.optBoolean("isEnabled", default.isEnabled)
                                prefs[keyNotifyRise(default.currencyId)] = obj.optBoolean("notifyOnRise", default.notifyOnRise)
                                prefs[keyNotifyFall(default.currencyId)] = obj.optBoolean("notifyOnFall", default.notifyOnFall)
                                prefs[keyThreshold(default.currencyId)] = obj.optDouble("minPercentThreshold", default.minPercentThreshold)
                                prefs[keyLastPrice(default.currencyId)] = obj.optDouble("lastNotifiedPrice", default.lastNotifiedPrice)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
                legacyPrefs.edit().clear().apply()
            }
        }
    }

    val settingsFlow: StateFlow<List<RateNotificationSetting>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            defaultSettings.map { default ->
                RateNotificationSetting(
                    currencyId = default.currencyId,
                    currencyName = default.currencyName,
                    symbol = default.symbol,
                    isEnabled = prefs[keyEnabled(default.currencyId)] ?: default.isEnabled,
                    notifyOnRise = prefs[keyNotifyRise(default.currencyId)] ?: default.notifyOnRise,
                    notifyOnFall = prefs[keyNotifyFall(default.currencyId)] ?: default.notifyOnFall,
                    minPercentThreshold = prefs[keyThreshold(default.currencyId)] ?: default.minPercentThreshold,
                    lastNotifiedPrice = prefs[keyLastPrice(default.currencyId)] ?: default.lastNotifiedPrice
                )
            }
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = defaultSettings
        )

    suspend fun getSettingsSuspend(): List<RateNotificationSetting> {
        return try {
            val prefs = context.dataStore.data.first()
            defaultSettings.map { default ->
                RateNotificationSetting(
                    currencyId = default.currencyId,
                    currencyName = default.currencyName,
                    symbol = default.symbol,
                    isEnabled = prefs[keyEnabled(default.currencyId)] ?: default.isEnabled,
                    notifyOnRise = prefs[keyNotifyRise(default.currencyId)] ?: default.notifyOnRise,
                    notifyOnFall = prefs[keyNotifyFall(default.currencyId)] ?: default.notifyOnFall,
                    minPercentThreshold = prefs[keyThreshold(default.currencyId)] ?: default.minPercentThreshold,
                    lastNotifiedPrice = prefs[keyLastPrice(default.currencyId)] ?: default.lastNotifiedPrice
                )
            }
        } catch (_: Exception) {
            defaultSettings
        }
    }

    fun loadSettings(): List<RateNotificationSetting> {
        return runBlocking(Dispatchers.IO) {
            getSettingsSuspend()
        }
    }

    fun updateSetting(setting: RateNotificationSetting) {
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[keyEnabled(setting.currencyId)] = setting.isEnabled
                prefs[keyNotifyRise(setting.currencyId)] = setting.notifyOnRise
                prefs[keyNotifyFall(setting.currencyId)] = setting.notifyOnFall
                prefs[keyThreshold(setting.currencyId)] = setting.minPercentThreshold
                prefs[keyLastPrice(setting.currencyId)] = setting.lastNotifiedPrice
            }
        }
    }

    suspend fun updateLastNotifiedPriceSuspend(currencyId: String, price: Double) {
        context.dataStore.edit { prefs ->
            prefs[keyLastPrice(currencyId)] = price
        }
    }

    fun updateLastNotifiedPrice(currencyId: String, price: Double) {
        scope.launch {
            updateLastNotifiedPriceSuspend(currencyId, price)
        }
    }

    companion object {
        @Volatile
        private var instance: NotificationPreferences? = null

        /**
         * Instancia compartida de la app. Cada instancia mantiene un scope y un `stateIn` eager que viven
         * mientras viva el proceso, así que se reutiliza la misma en la UI, el worker y los receptores.
         */
        fun getInstance(context: Context): NotificationPreferences =
            instance ?: synchronized(this) {
                instance ?: NotificationPreferences(context).also { instance = it }
            }
    }
}
