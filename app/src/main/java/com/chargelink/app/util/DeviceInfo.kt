package com.chargelink.app.util

import android.os.Build

/**
 * Información del dispositivo, sin hardcodear modelo ni fabricante.
 */
object DeviceInfo {

    val manufacturer: String
        get() = Build.MANUFACTURER.trim().ifEmpty { "Desconocido" }

    val model: String
        get() = Build.MODEL.trim().ifEmpty { "Dispositivo" }

    val deviceName: String
        get() = if (manufacturer.lowercase() in listOf("samsung", "xiaomi", "google", "motorola", "oppo", "vivo", "oneplus")) {
            "$manufacturer $model"
        } else {
            model
        }

    val androidVersion: String
        get() = Build.VERSION.RELEASE

    val isXiaomi: Boolean
        get() {
            val m = manufacturer.lowercase()
            return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
        }
}
