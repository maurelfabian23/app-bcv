package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "historical_rates",
    indices = [Index(value = ["currencyId", "timestamp"])]
)
data class HistoricalRateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val currencyId: String,
    val priceVes: Double,
    val timestamp: Long,
    val dateFormatted: String
)
