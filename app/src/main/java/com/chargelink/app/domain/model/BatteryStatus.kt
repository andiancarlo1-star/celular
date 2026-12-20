package com.chargelink.app.domain.model

data class BatteryStatus(
    val percentage: Int,
    val isCharging: Boolean,
    val chargingType: ChargerType,
    val batteryTemperature: Float?,
    val batteryVoltage: Int?,
    val timestamp: Long,
    val isFull: Boolean = false
) {
    val chargingState: ChargingState
        get() = when {
            !isCharging -> ChargingState.DISCONNECTED
            isFull -> ChargingState.FULL
            else -> ChargingState.CHARGING
        }

    companion object {
        fun empty(): BatteryStatus = BatteryStatus(
            percentage = 0,
            isCharging = false,
            chargingType = ChargerType.UNKNOWN,
            batteryTemperature = null,
            batteryVoltage = null,
            timestamp = 0L,
            isFull = false
        )
    }
}
