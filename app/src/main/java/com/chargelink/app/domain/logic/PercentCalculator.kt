package com.chargelink.app.domain.logic

/**
 * Calcula el porcentaje de batería a partir de level / scale.
 * No asume que EXTRA_LEVEL ya es el porcentaje.
 */
object PercentCalculator {

    fun calculate(level: Int, scale: Int): Int {
        if (scale <= 0) return 0
        val pct = (level.toDouble() / scale.toDouble()) * 100.0
        return pct.toInt().coerceIn(0, 100)
    }
}
