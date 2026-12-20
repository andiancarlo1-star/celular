package com.chargelink.app.util

import android.content.Intent
import android.os.BatteryManager
import com.chargelink.app.domain.logic.BatteryStatusMapper
import com.chargelink.app.domain.model.BatteryStatus

/**
 * Extrae los extras de ACTION_BATTERY_CHANGED y construye un BatteryStatus.
 */
object BatteryIntentParser {

    fun parse(intent: Intent, timestamp: Long = System.currentTimeMillis()): BatteryStatus? {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)

        val temperature = if (intent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
            intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        } else {
            null
        }

        val voltage = if (intent.hasExtra(BatteryManager.EXTRA_VOLTAGE)) {
            intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        } else {
            null
        }

        return BatteryStatusMapper.fromValues(
            level = level,
            scale = scale,
            status = status,
            plugged = plugged,
            temperatureCelsius = temperature,
            voltageMv = voltage,
            timestamp = timestamp
        )
    }
}
