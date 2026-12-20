package com.chargelink.app

import com.chargelink.app.domain.logic.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class QuietHoursTest {

    private fun at(hour: Int, minute: Int, day: Int = 1): Long {
        val date = LocalDateTime.of(2026, 1, day, hour, minute)
        return date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    @Test
    fun `deshabilitado nunca suprime`() {
        assertEquals(false, QuietHours.shouldSuppress(at(23, 0), false, 22 * 60, 7 * 60))
    }

    @Test
    fun `franja dentro del mismo dia`() {
        val start = 8 * 60
        val end = 18 * 60
        assertEquals(false, QuietHours.shouldSuppress(at(7, 59), true, start, end))
        assertEquals(true, QuietHours.shouldSuppress(at(8, 0), true, start, end))
        assertEquals(true, QuietHours.shouldSuppress(at(12, 0), true, start, end))
        assertEquals(false, QuietHours.shouldSuppress(at(18, 0), true, start, end))
    }

    @Test
    fun `franja que cruza medianoche`() {
        val start = 22 * 60
        val end = 7 * 60
        assertEquals(true, QuietHours.shouldSuppress(at(23, 30), true, start, end))
        assertEquals(true, QuietHours.shouldSuppress(at(0, 30, 2), true, start, end))
        assertEquals(true, QuietHours.shouldSuppress(at(6, 59), true, start, end))
        assertEquals(false, QuietHours.shouldSuppress(at(7, 0), true, start, end))
        assertEquals(false, QuietHours.shouldSuppress(at(21, 59), true, start, end))
    }

    @Test
    fun `inicio igual a fin nunca suprime`() {
        assertEquals(false, QuietHours.shouldSuppress(at(12, 0), true, 12 * 60, 12 * 60))
    }
}
