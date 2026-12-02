package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rates")
data class RateEntity(
    @PrimaryKey
    val currencyId: String, // "USD_BCV", "EUR_BCV", "USDT_P2P"
    val name: String,
    val symbol: String,
    val priceVes: Double,
    val changePercent: Double,
    val changeAmount: Double,
    val lastUpdated: Long,
    val source: String,
    // Máximo/mínimo de las muestras registradas durante el día calendario en curso (no una ventana real de 24 h).
    val high24h: Double,
    val low24h: Double,
    val previousClose: Double
)
