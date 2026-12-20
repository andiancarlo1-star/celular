package com.chargelink.app.data.repository

import com.chargelink.app.domain.logic.BatteryStatusMapper
import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.repository.BatteryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BatteryRepositoryImpl : BatteryRepository {

    private val _batteryStatus = MutableStateFlow(BatteryStatus.empty())
    override val batteryStatus: StateFlow<BatteryStatus> = _batteryStatus.asStateFlow()

    private val _lastUpdate = MutableStateFlow<Long?>(null)
    override val lastUpdate: StateFlow<Long?> = _lastUpdate.asStateFlow()

    override fun updateStatus(status: BatteryStatus) {
        _batteryStatus.value = status
        _lastUpdate.value = status.timestamp
    }
}
