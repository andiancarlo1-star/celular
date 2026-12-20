package com.chargelink.app

import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.model.ChargerType
import com.chargelink.app.pc.PcMessages
import org.junit.Assert.assertEquals
import org.junit.Test

class PcMessagesTest {

    @Test
    fun `auth incluye el token y la version`() {
        val msg = PcMessages.auth("abc123", "1.2.0")
        assertEquals("auth", msg.getString("type"))
        assertEquals("abc123", msg.getString("token"))
        assertEquals("1.2.0", msg.getString("app_version"))
    }

    @Test
    fun `ping solo lleva el tipo`() {
        val msg = PcMessages.ping()
        assertEquals("ping", msg.getString("type"))
        assertEquals(false, msg.has("percent"))
    }

    @Test
    fun `status incluye los campos de bateria`() {
        val status = BatteryStatus(85, true, ChargerType.AC, null, null, 123L, false)
        val msg = PcMessages.status(status, "Mi telefono")
        assertEquals("status", msg.getString("type"))
        assertEquals("Mi telefono", msg.getString("device"))
        assertEquals(85, msg.getInt("percent"))
        assertEquals("Cargando", msg.getString("state"))
        assertEquals(true, msg.getBoolean("charging"))
    }

    @Test
    fun `los mensajes de evento llevan el porcentaje`() {
        assertEquals(50, PcMessages.threshold(50).getInt("percent"))
        assertEquals(100, PcMessages.full(100).getInt("percent"))
        assertEquals(70, PcMessages.progress(70).getInt("percent"))
        assertEquals(40, PcMessages.sessionStarted(40).getInt("percent"))
        assertEquals(41, PcMessages.sessionEnded(41).getInt("percent"))
    }

    @Test
    fun `bateria baja indica porcentaje y si es critica`() {
        val msg = PcMessages.lowBattery(9, critical = true)
        assertEquals("battery_low", msg.getString("type"))
        assertEquals(9, msg.getInt("percent"))
        assertEquals(true, msg.getBoolean("critical"))
    }
}
