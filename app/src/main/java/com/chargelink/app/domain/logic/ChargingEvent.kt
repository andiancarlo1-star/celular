package com.chargelink.app.domain.logic

import com.chargelink.app.domain.model.ChargingSession

sealed interface ChargingEvent {
    data class SessionStarted(val session: ChargingSession) : ChargingEvent
    data class ThresholdReached(val session: ChargingSession, val battery: Int) : ChargingEvent
    data class ProgressReached(val session: ChargingSession, val battery: Int) : ChargingEvent
    data class SessionEnded(val session: ChargingSession) : ChargingEvent
}
