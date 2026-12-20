package com.chargelink.app.domain.repository

import com.chargelink.app.domain.model.BatteryStatus
import kotlinx.coroutines.flow.StateFlow

interface BatteryRepository {
    val batteryStatus: StateFlow<BatteryStatus>
    val lastUpdate: StateFlow<Long?>
    fun updateStatus(status: BatteryStatus)
}
