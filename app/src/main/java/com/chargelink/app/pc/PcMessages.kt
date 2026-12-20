package com.chargelink.app.pc

import com.chargelink.app.domain.model.BatteryStatus
import org.json.JSONObject

/**
 * Mensajes JSON que se envían al puente de la PC.
 */
object PcMessages {

    fun status(status: BatteryStatus, deviceName: String): JSONObject = base("status").apply {
        put("device", deviceName)
        put("percent", status.percentage)
        put("state", status.chargingState.label)
        put("charging", status.isCharging)
        put("charger", status.chargingType.name.lowercase())
        status.batteryTemperature?.let { put("temperature", "%.1f".format(it)) }
        status.batteryVoltage?.let { put("voltage", "%.2f".format(it / 1000.0)) }
    }

    fun progress(percent: Int): JSONObject = base("progress").put("percent", percent)

    fun threshold(percent: Int): JSONObject = base("threshold").put("percent", percent)

    fun full(percent: Int): JSONObject = base("full").put("percent", percent)

    fun lowBattery(percent: Int, critical: Boolean): JSONObject = base("battery_low")
        .put("percent", percent)
        .put("critical", critical)

    fun sessionStarted(percent: Int): JSONObject = base("session_start").put("percent", percent)

    fun sessionEnded(percent: Int): JSONObject = base("session_end").put("percent", percent)

    /**
     * Petición de cortar corriente. En el teléfono se intenta vía root (sysfs);
     * la PC puede usarlo para apagar un enchufe/smart plug conectado.
     */
    fun cutPower(percent: Int, actuallyStopped: Boolean): JSONObject = base("cut_power")
        .put("percent", percent)
        .put("stopped", actuallyStopped)

    /** Autenticación; incluye la versión de la app para que la PC avise si alguna está desactualizada. */
    fun auth(token: String, appVersion: String): JSONObject = base("auth")
        .put("token", token)
        .put("app_version", appVersion)

    fun ping(): JSONObject = base("ping")

    private fun base(type: String): JSONObject = JSONObject().put("type", type)
}
