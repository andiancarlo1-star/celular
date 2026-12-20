package com.chargelink.app.domain.model

data class ChargingSession(
    val id: Long = 0L,
    val startTime: Long,
    val endTime: Long? = null,
    val startBattery: Int,
    val endBattery: Int? = null,
    val thresholdReached: Boolean = false,
    val chargerType: String = ChargerType.UNKNOWN.name
) {
    val durationMillis: Long?
        get() = if (endTime != null) endTime - startTime else null
}
