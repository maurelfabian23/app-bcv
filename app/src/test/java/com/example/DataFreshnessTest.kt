package com.example

import com.example.ui.screens.describeFreshness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataFreshnessTest {
    private val minute = 60_000L
    private val hour = 60 * minute

    @Test
    fun noDataYieldsStaleMessage() {
        val f = describeFreshness(lastUpdated = 0L, now = 10 * hour)
        assertEquals("SIN DATOS AÚN", f.label)
        assertTrue(f.isStale)
    }

    @Test
    fun recentDataIsFreshAndShowsMinutes() {
        val now = 100 * hour
        assertEquals("ACTUALIZADO AHORA", describeFreshness(now - 20_000L, now).label)
        val f = describeFreshness(now - 5 * minute, now)
        assertEquals("ACTUALIZADO HACE 5 MIN", f.label)
        assertFalse(f.isStale)
    }

    @Test
    fun oldDataIsStaleAndShowsHoursOrDays() {
        val now = 100 * hour
        val twoHours = describeFreshness(now - 2 * hour, now)
        assertEquals("ACTUALIZADO HACE 2 H", twoHours.label)
        assertTrue(twoHours.isStale)
        assertEquals("ACTUALIZADO HACE 3 D", describeFreshness(now - 72 * hour, now).label)
    }

    @Test
    fun futureTimestampIsClampedToNow() {
        assertEquals("ACTUALIZADO AHORA", describeFreshness(lastUpdated = 5 * hour, now = 4 * hour).label)
    }
}
