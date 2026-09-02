package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AlertDirection {
    ABOVE, BELOW
}

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val currencyId: String,
    val currencyName: String,
    val targetPrice: Double,
    val direction: AlertDirection,
    val isActive: Boolean = true,
    val isTriggered: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val triggeredAt: Long? = null,
    val triggeredPrice: Double? = null,
    val note: String = ""
)
