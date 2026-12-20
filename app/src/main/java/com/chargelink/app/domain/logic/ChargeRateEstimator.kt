package com.chargelink.app.domain.logic

data class ChargeSample(val timestamp: Long, val percentage: Int)

/**
 * Estima la velocidad de carga a partir de muestras (timestamp, porcentaje)
 * usando una regresión lineal simple, y calcula los minutos restantes para
 * alcanzar un porcentaje objetivo.
 */
object ChargeRateEstimator {

    fun ratePercentPerMinute(samples: List<ChargeSample>): Float? {
        if (samples.size < 2) return null
        val n = samples.size
        val meanX = samples.sumOf { it.timestamp.toDouble() } / n
        val meanY = samples.sumOf { it.percentage.toDouble() } / n

        var numerator = 0.0
        var denominator = 0.0
        for (sample in samples) {
            val dx = sample.timestamp - meanX
            numerator += dx * (sample.percentage - meanY)
            denominator += dx * dx
        }
        if (denominator == 0.0) return null

        val slopePerMs = numerator / denominator
        val rate = slopePerMs * 60_000.0
        return if (rate <= 0.0) null else rate.toFloat()
    }

    fun minutesToTarget(
        currentPercentage: Int,
        targetPercentage: Int,
        ratePercentPerMinute: Float
    ): Int? {
        if (ratePercentPerMinute <= 0f) return null
        val remaining = (targetPercentage - currentPercentage).toFloat()
        if (remaining <= 0f) return null
        return (remaining / ratePercentPerMinute).toInt().coerceAtLeast(1)
    }
}
