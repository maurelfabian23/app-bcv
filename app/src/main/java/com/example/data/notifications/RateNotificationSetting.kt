package com.example.data.notifications

data class RateNotificationSetting(
    val currencyId: String,
    val currencyName: String,
    val symbol: String,
    val isEnabled: Boolean = true,
    val notifyOnRise: Boolean = true,
    val notifyOnFall: Boolean = true,
    val minPercentThreshold: Double = 0.1, // 0.1% minimum variance to notify
    val lastNotifiedPrice: Double = 0.0
)
