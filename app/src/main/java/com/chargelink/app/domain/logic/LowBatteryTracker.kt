package com.chargelink.app.domain.logic

/**
 * Decide cuándo avisar de batería baja. Lógica pura y sin estado propio: el
 * estado (último nivel avisado) lo guarda quien la llama, para que sobreviva
 * a que el sistema mate el proceso.
 *
 * Hay dos niveles: el umbral configurable (p. ej. 20 %) y uno crítico fijo del
 * [CRITICAL_PERCENT] %. Cada nivel se avisa una sola vez por descarga; al
 * conectar el cargador (o si la batería sube claramente por encima del umbral)
 * se rearma.
 */
object LowBatteryTracker {

    const val CRITICAL_PERCENT = 10

    /** Margen para no rearmar por pequeñas oscilaciones de la lectura. */
    private const val REARM_MARGIN = 3

    data class Alert(val percent: Int, val level: Int, val critical: Boolean)

    data class Result(val alert: Alert?, val notifiedLevel: Int?)

    /**
     * @param notifiedLevel nivel más bajo ya avisado en esta descarga (null = ninguno).
     * @return la alerta a mostrar (si toca) y el nuevo nivel avisado a guardar.
     *   Si la alerta no llega a mostrarse (p. ej. horario silencioso), quien
     *   llama puede no guardar el nivel para que se avise más tarde.
     */
    fun evaluate(percent: Int, charging: Boolean, threshold: Int, notifiedLevel: Int?): Result {
        if (charging || percent > threshold + REARM_MARGIN) {
            return Result(alert = null, notifiedLevel = null)
        }
        val levels = levels(threshold)
        // El nivel más bajo que ya se cruzó y aún no se avisó.
        val crossed = levels.filter { percent <= it }.minOrNull()
            ?: return Result(alert = null, notifiedLevel = notifiedLevel)
        if (notifiedLevel != null && crossed >= notifiedLevel) {
            return Result(alert = null, notifiedLevel = notifiedLevel)
        }
        val critical = crossed == levels.min() && crossed <= CRITICAL_PERCENT
        return Result(Alert(percent, crossed, critical), notifiedLevel = crossed)
    }

    private fun levels(threshold: Int): List<Int> =
        if (threshold > CRITICAL_PERCENT) listOf(threshold, CRITICAL_PERCENT) else listOf(threshold)
}
