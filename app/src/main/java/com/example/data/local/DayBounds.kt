package com.example.data.local

import java.util.Calendar

/** Límites de día calendario en la zona horaria local del dispositivo. */
object DayBounds {
    fun startOfDay(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /** Inicio del día siguiente (límite exclusivo del día de [timestamp]). */
    fun endOfDay(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(timestamp)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun isSameDay(a: Long, b: Long): Boolean = startOfDay(a) == startOfDay(b)
}
