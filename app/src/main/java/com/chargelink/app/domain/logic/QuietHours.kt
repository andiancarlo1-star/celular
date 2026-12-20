package com.chargelink.app.domain.logic

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Franja horaria en la que se silencian las notificaciones.
 *
 * Los minutos se expresan desde medianoche (0..1439). Una franja puede cruzar
 * la medianoche (p. ej. 22:00 -> 07:00), y una franja nula (inicio == fin)
 * nunca silencia.
 */
object QuietHours {

    fun shouldSuppress(
        nowMillis: Long,
        enabled: Boolean,
        startMinute: Int,
        endMinute: Int
    ): Boolean {
        if (!enabled || startMinute == endMinute) return false
        val time = LocalTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
        val minute = time.hour * 60 + time.minute
        return if (startMinute < endMinute) {
            minute in startMinute until endMinute
        } else {
            minute >= startMinute || minute < endMinute
        }
    }
}
