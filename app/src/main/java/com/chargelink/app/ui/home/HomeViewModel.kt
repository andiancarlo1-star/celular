package com.chargelink.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chargelink.app.AppContainer
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.pc.PcLinkState
import com.chargelink.app.service.BatteryMonitorService
import com.chargelink.app.util.DeviceInfo
import com.chargelink.app.util.SystemSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionState(
    val notificationsGranted: Boolean = false,
    val batteryOptimizationDisabled: Boolean = false,
    val autoStartAvailable: Boolean = false
)

class HomeViewModel(
    container: AppContainer
) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val batteryRepository = container.batteryRepository

    val batteryStatus = batteryRepository.batteryStatus
    val lastUpdate = batteryRepository.lastUpdate
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val deviceName: String = DeviceInfo.deviceName

    val pcLinkState: StateFlow<PcLinkState> = container.monitor.pcLinkState

    val chargeEstimateMinutes: StateFlow<Int?> = container.monitor.chargeEstimateMinutes

    private val _permissions = MutableStateFlow(PermissionState())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    fun refreshPermissions() {
        _permissions.value = PermissionState(
            notificationsGranted = SystemSettings.notificationPermissionGranted(appContext),
            batteryOptimizationDisabled = SystemSettings.isIgnoringBatteryOptimizations(appContext),
            autoStartAvailable = SystemSettings.autoStartScreenAvailable(appContext)
        )
    }

    private val appContext = container.applicationContext
}
