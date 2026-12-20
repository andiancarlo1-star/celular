package com.chargelink.app

import com.chargelink.app.domain.logic.BatteryStatusMapper
import com.chargelink.app.domain.model.ChargerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryStatusMapperTest {

    @Test
    fun `detecta carga por AC`() {
        val status = BatteryStatusMapper.fromValues(
            level = 50, scale = 100, status = 2, plugged = 1, timestamp = 1000L
        )
        assertEquals(50, status?.percentage)
        assertTrue(status?.isCharging == true)
        assertEquals(ChargerType.AC, status?.chargingType)
        assertFalse(status?.isFull == true)
    }

    @Test
    fun `detecta carga completa`() {
        val status = BatteryStatusMapper.fromValues(
            level = 100, scale = 100, status = 5, plugged = 1, timestamp = 1000L
        )
        assertEquals(100, status?.percentage)
        assertTrue(status?.isCharging == true)
        assertTrue(status?.isFull == true)
    }

    @Test
    fun `detecta desconectado`() {
        val status = BatteryStatusMapper.fromValues(
            level = 80, scale = 100, status = 3, plugged = 0, timestamp = 1000L
        )
        assertEquals(80, status?.percentage)
        assertFalse(status?.isCharging == true)
        assertFalse(status?.isFull == true)
    }

    @Test
    fun `detecta tipo de cargador`() {
        assertEquals(
            ChargerType.USB,
            BatteryStatusMapper.fromValues(50, 100, 2, 2, timestamp = 0)?.chargingType
        )
        assertEquals(
            ChargerType.WIRELESS,
            BatteryStatusMapper.fromValues(50, 100, 2, 4, timestamp = 0)?.chargingType
        )
        assertEquals(
            ChargerType.DOCK,
            BatteryStatusMapper.fromValues(50, 100, 2, 8, timestamp = 0)?.chargingType
        )
        assertEquals(
            ChargerType.UNKNOWN,
            BatteryStatusMapper.fromValues(50, 100, 2, 0, timestamp = 0)?.chargingType
        )
    }

    @Test
    fun `temperatura y voltaje se conservan`() {
        val status = BatteryStatusMapper.fromValues(
            level = 50, scale = 100, status = 2, plugged = 1,
            temperatureCelsius = 32.5f, voltageMv = 4200, timestamp = 1000L
        )
        assertEquals(32.5f, status?.batteryTemperature)
        assertEquals(4200, status?.batteryVoltage)
    }

    @Test
    fun `enchufado con estado NOT_CHARGING se considera cargando`() {
        val status = BatteryStatusMapper.fromValues(
            level = 60, scale = 100, status = 4, plugged = 1, timestamp = 1000L
        )
        assertEquals(60, status?.percentage)
        assertTrue(status?.isCharging == true)
        assertEquals(ChargerType.AC, status?.chargingType)
        assertFalse(status?.isFull == true)
    }

    @Test
    fun `enchufado con estado UNKNOWN se considera cargando`() {
        val status = BatteryStatusMapper.fromValues(
            level = 60, scale = 100, status = 1, plugged = 4, timestamp = 1000L
        )
        assertTrue(status?.isCharging == true)
        assertEquals(ChargerType.WIRELESS, status?.chargingType)
    }

    @Test
    fun `datos invalidos devuelven null`() {
        assertNull(BatteryStatusMapper.fromValues(-1, 100, 2, 1, timestamp = 0))
        assertNull(BatteryStatusMapper.fromValues(50, 0, 2, 1, timestamp = 0))
    }
}
