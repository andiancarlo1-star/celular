package com.chargelink.app.domain.model

enum class ChargingState(val label: String) {
    DISCONNECTED("No conectado"),
    CHARGING("Cargando"),
    FULL("Carga completa")
}
