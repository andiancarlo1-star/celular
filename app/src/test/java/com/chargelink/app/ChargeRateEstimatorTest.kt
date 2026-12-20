package com.chargelink.app

import com.chargelink.app.domain.logic.ChargeRateEstimator
import com.chargelink.app.domain.logic.ChargeSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChargeRateEstimatorTest {

    @Test
    fun `no calcula con menos de dos muestras`() {
        assertNull(ChargeRateEstimator.ratePercentPerMinute(listOf(ChargeSample(0, 50))))
        assertNull(ChargeRateEstimator.ratePercentPerMinute(emptyList()))
    }

    @Test
    fun `sin pendiente no calcula`() {
        val samples = listOf(ChargeSample(0, 50), ChargeSample(60_000, 50))
        assertNull(ChargeRateEstimator.ratePercentPerMinute(samples))
    }

    @Test
    fun `pendiente positiva calcula porcentaje por minuto`() {
        val samples = listOf(
            ChargeSample(0, 50),
            ChargeSample(60_000, 51),
            ChargeSample(120_000, 52)
        )
        val rate = ChargeRateEstimator.ratePercentPerMinute(samples)!!
        assertEquals(1.0f, rate, 0.1f)
    }

    @Test
    fun `velocidad descendente devuelve null`() {
        val samples = listOf(ChargeSample(0, 50), ChargeSample(60_000, 49))
        assertNull(ChargeRateEstimator.ratePercentPerMinute(samples))
    }

    @Test
    fun `minutos para alcanzar el objetivo`() {
        assertEquals(20, ChargeRateEstimator.minutesToTarget(60, 80, 1.0f))
        assertEquals(40, ChargeRateEstimator.minutesToTarget(60, 80, 0.5f))
    }

    @Test
    fun `objetivo ya superado devuelve null`() {
        assertNull(ChargeRateEstimator.minutesToTarget(85, 80, 1.0f))
    }

    @Test
    fun `velocidad cero devuelve null`() {
        assertNull(ChargeRateEstimator.minutesToTarget(60, 80, 0f))
    }
}
