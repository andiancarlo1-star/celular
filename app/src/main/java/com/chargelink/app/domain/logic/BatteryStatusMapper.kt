package com.chargelink.app.domain.logic

import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.model.ChargerType

/**
 * Construye un [BatteryStatus] a partir de los valores crudos que entrega
 * Android. Es pura (sin dependencias de Android) para poder testearla.
 *
 * Constantes del sistema (BatteryManager):
 *   STATUS: 1=UNKNOWN, 2=CHARGING, 3=DISCHARGING, 4=NOT_CHARGING, 5=FULL
 *   PLUGGED: 0=NONE, 1=AC, 2=USB, 4=WIRELESS, 8=DOCK
 */
object BatteryStatusMapper {

    private const val STATUS_FULL = 5
    private const val PLUGGED_NONE = 0

    fun fromValues(
        level: Int,
        scale: Int,
        status: Int,
        plugged: Int,
        temperatureCelsius: Float? = null,
        voltageMv: Int? = null,
        timestamp: Long = System.currentTimeMillis()
    ): BatteryStatus? {
        if (level < 0 || scale <= 0) return null

        val percentage = PercentCalculator.calculate(level, scale)

        // Un dispositivo enchufado a una fuente de alimentación se considera
        // "cargando" aunque Android reporte BATTERY_STATUS_NOT_CHARGING
        // (protección de batería, carga limitada, cargador débil, etc.).
        // Esto es lo que espera el usuario: si está conectado, muestra Cargando.
        val isCharging = plugged != PLUGGED_NONE
        val isFull = status == STATUS_FULL

        return BatteryStatus(
            percentage = percentage,
            isCharging = isCharging,
            chargingType = ChargerType.fromPlugged(plugged),
            batteryTemperature = temperatureCelsius,
            batteryVoltage = voltageMv,
            timestamp = timestamp,
            isFull = isFull
        )
    }
}
