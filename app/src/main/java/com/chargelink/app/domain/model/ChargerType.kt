package com.chargelink.app.domain.model

enum class ChargerType(val label: String) {
    AC("AC"),
    USB("USB"),
    WIRELESS("Wireless"),
    DOCK("Dock"),
    UNKNOWN("Desconocido");

    companion object {
        fun fromPlugged(plugged: Int): ChargerType = when (plugged) {
            1 -> AC
            2 -> USB
            4 -> WIRELESS
            8 -> DOCK
            else -> UNKNOWN
        }
    }
}
