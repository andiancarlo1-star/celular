package com.chargelink.app

import com.chargelink.app.domain.logic.PercentCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class PercentCalculatorTest {

    @Test
    fun `porcentaje directo cuando scale es 100`() {
        assertEquals(0, PercentCalculator.calculate(0, 100))
        assertEquals(25, PercentCalculator.calculate(25, 100))
        assertEquals(80, PercentCalculator.calculate(80, 100))
        assertEquals(100, PercentCalculator.calculate(100, 100))
    }

    @Test
    fun `calcula correctamente level y scale`() {
        assertEquals(50, PercentCalculator.calculate(500, 1000))
        assertEquals(100, PercentCalculator.calculate(1000, 1000))
        assertEquals(33, PercentCalculator.calculate(330, 1000))
    }

    @Test
    fun `redondea hacia abajo con enteros`() {
        assertEquals(73, PercentCalculator.calculate(25, 34))
        assertEquals(79, PercentCalculator.calculate(79, 100))
    }

    @Test
    fun `escala invalida devuelve cero`() {
        assertEquals(0, PercentCalculator.calculate(50, 0))
        assertEquals(0, PercentCalculator.calculate(50, -1))
    }

    @Test
    fun `limita el resultado entre 0 y 100`() {
        assertEquals(100, PercentCalculator.calculate(110, 100))
        assertEquals(0, PercentCalculator.calculate(-5, 100))
    }
}
