package com.chargelink.app

import com.chargelink.app.domain.logic.LowBatteryTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LowBatteryTrackerTest {

    /** Simula una secuencia de lecturas y devuelve las alertas emitidas. */
    private fun run(
        readings: List<Pair<Int, Boolean>>,
        threshold: Int = 20
    ): List<LowBatteryTracker.Alert> {
        var notified: Int? = null
        val alerts = mutableListOf<LowBatteryTracker.Alert>()
        for ((percent, charging) in readings) {
            val r = LowBatteryTracker.evaluate(percent, charging, threshold, notified)
            r.alert?.let { alerts += it }
            notified = r.notifiedLevel
        }
        return alerts
    }

    @Test
    fun `avisa una vez al cruzar el umbral y otra al nivel critico`() {
        val alerts = run((30 downTo 5).map { it to false })
        assertEquals(2, alerts.size)
        assertEquals(20, alerts[0].percent)
        assertFalse(alerts[0].critical)
        assertEquals(10, alerts[1].percent)
        assertTrue(alerts[1].critical)
    }

    @Test
    fun `no avisa por encima del umbral`() {
        assertTrue(run((80 downTo 21).map { it to false }).isEmpty())
    }

    @Test
    fun `no avisa mientras carga`() {
        assertTrue(run((25 downTo 5).map { it to true }).isEmpty())
    }

    @Test
    fun `conectar el cargador rearma el aviso`() {
        val readings = listOf(19 to false, 18 to false, 18 to true, 18 to false, 17 to false)
        val alerts = run(readings)
        assertEquals(listOf(19, 18), alerts.map { it.percent })
    }

    @Test
    fun `oscilaciones cerca del umbral no repiten el aviso`() {
        val readings = listOf(20 to false, 21 to false, 20 to false, 22 to false, 19 to false)
        assertEquals(1, run(readings).size)
    }

    @Test
    fun `si ya esta por debajo del critico avisa solo el critico`() {
        val alerts = run(listOf(8 to false, 7 to false))
        assertEquals(1, alerts.size)
        assertTrue(alerts[0].critical)
        assertEquals(10, alerts[0].level)
    }

    @Test
    fun `umbral igual al critico da un solo nivel critico`() {
        val alerts = run((15 downTo 3).map { it to false }, threshold = 10)
        assertEquals(1, alerts.size)
        assertTrue(alerts[0].critical)
    }

    @Test
    fun `sin alerta conserva el nivel avisado`() {
        val r = LowBatteryTracker.evaluate(15, false, 20, notifiedLevel = 20)
        assertNull(r.alert)
        assertEquals(20, r.notifiedLevel)
    }
}
