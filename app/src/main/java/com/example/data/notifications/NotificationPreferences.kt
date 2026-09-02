package com.example.data.notifications

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class NotificationPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("rate_notification_prefs", Context.MODE_PRIVATE)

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
            currencyId = "USDT_BINANCE",
            currencyName = "USDT Binance (P2P)",
            symbol = "USDT",
            isEnabled = true,
            notifyOnRise = true,
            notifyOnFall = true,
            minPercentThreshold = 0.1,
            lastNotifiedPrice = 0.0
        ),
        RateNotificationSetting(
            currencyId = "USDT_OKX",
            currencyName = "USDT OKX (P2P)",
            symbol = "USDT",
            isEnabled = true,
            notifyOnRise = true,
            notifyOnFall = true,
            minPercentThreshold = 0.1,
            lastNotifiedPrice = 0.0
        )
    )

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<List<RateNotificationSetting>> = _settingsFlow.asStateFlow()

    fun loadSettings(): List<RateNotificationSetting> {
        val result = mutableListOf<RateNotificationSetting>()
        for (default in defaultSettings) {
            val jsonStr = prefs.getString("setting_${default.currencyId}", null)
            if (jsonStr != null) {
                try {
                    val obj = JSONObject(jsonStr)
                    result.add(
                        RateNotificationSetting(
                            currencyId = default.currencyId,
                            currencyName = default.currencyName,
                            symbol = default.symbol,
                            isEnabled = obj.optBoolean("isEnabled", default.isEnabled),
                            notifyOnRise = obj.optBoolean("notifyOnRise", default.notifyOnRise),
                            notifyOnFall = obj.optBoolean("notifyOnFall", default.notifyOnFall),
                            minPercentThreshold = obj.optDouble("minPercentThreshold", default.minPercentThreshold),
                            lastNotifiedPrice = obj.optDouble("lastNotifiedPrice", default.lastNotifiedPrice)
                        )
                    )
                } catch (e: Exception) {
                    result.add(default)
                }
            } else {
                result.add(default)
            }
        }
        return result
    }

    fun updateSetting(setting: RateNotificationSetting) {
        val json = JSONObject().apply {
            put("isEnabled", setting.isEnabled)
            put("notifyOnRise", setting.notifyOnRise)
            put("notifyOnFall", setting.notifyOnFall)
            put("minPercentThreshold", setting.minPercentThreshold)
            put("lastNotifiedPrice", setting.lastNotifiedPrice)
        }
        prefs.edit().putString("setting_${setting.currencyId}", json.toString()).apply()
        _settingsFlow.value = loadSettings()
    }

    fun updateLastNotifiedPrice(currencyId: String, price: Double) {
        val current = _settingsFlow.value.find { it.currencyId == currencyId } ?: return
        val updated = current.copy(lastNotifiedPrice = price)
        updateSetting(updated)
    }
}
