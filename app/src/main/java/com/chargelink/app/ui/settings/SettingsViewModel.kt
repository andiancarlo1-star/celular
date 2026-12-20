package com.chargelink.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chargelink.app.AppContainer
import com.chargelink.app.BuildConfig
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.pc.PcLinkState
import com.chargelink.app.service.BatteryMonitorService
import com.chargelink.app.util.SystemSettings
import com.chargelink.app.domain.logic.VersionComparator
import com.chargelink.app.util.UpdateChecker
import com.chargelink.app.util.UpdateInfo
import com.chargelink.app.util.UpdateInstaller
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SystemInfoState(
    val notificationsAllowed: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val autoStartAvailable: Boolean = false,
    val notificationPermissionGranted: Boolean = false
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data object UpToDate : UpdateCheckState
    data object NotConfigured : UpdateCheckState
    data class Available(val info: UpdateInfo) : UpdateCheckState
    /** [progress] 0..1, o -1 si no se conoce el tamaño. */
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateCheckState
    data class ReadyToInstall(val info: UpdateInfo, val apk: File) : UpdateCheckState
    data class DownloadFailed(val info: UpdateInfo) : UpdateCheckState
    data object Error : UpdateCheckState
}

class SettingsViewModel(
    container: AppContainer
) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val notificationHelper = container.notificationHelper
    private val appContext = container.applicationContext

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val pcLinkState: StateFlow<PcLinkState> = container.monitor.pcLinkState

    private val _systemInfo = MutableStateFlow(SystemInfoState())
    val systemInfo: StateFlow<SystemInfoState> = _systemInfo.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    val versionName: String = BuildConfig.VERSION_NAME

    /** Versión de la app de PC conectada (null si no hay PC o es una versión antigua). */
    val pcVersion: StateFlow<String?> = container.monitor.pcVersion

    init {
        // Chequeo silencioso al abrir Configuración, para mostrar si hay versión nueva.
        if (UpdateChecker.isConfigured) checkForUpdates()
    }

    fun checkForUpdates() {
        val current = _updateState.value
        if (current is UpdateCheckState.Checking || current is UpdateCheckState.Downloading) return
        if (!UpdateChecker.isConfigured) {
            _updateState.value = UpdateCheckState.NotConfigured
            return
        }
        _updateState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            val result = UpdateChecker.checkLatest()
            _updateState.value = result.fold(
                onSuccess = { info ->
                    if (VersionComparator.isNewer(info.latestVersion, versionName)) {
                        UpdateCheckState.Available(info)
                    } else {
                        UpdateCheckState.UpToDate
                    }
                },
                onFailure = { UpdateCheckState.Error }
            )
        }
    }

    /** Descarga el APK de la versión nueva y, si hay permiso, abre el instalador. */
    fun downloadUpdate() {
        val info = when (val s = _updateState.value) {
            is UpdateCheckState.Available -> s.info
            is UpdateCheckState.DownloadFailed -> s.info
            else -> return
        }
        _updateState.value = UpdateCheckState.Downloading(info, 0f)
        viewModelScope.launch {
            var lastReported = -1
            UpdateInstaller.download(appContext, info) { progress ->
                val pct = (progress * 100).toInt()
                if (pct != lastReported) {
                    lastReported = pct
                    _updateState.value = UpdateCheckState.Downloading(info, progress)
                }
            }.fold(
                onSuccess = { apk ->
                    _updateState.value = UpdateCheckState.ReadyToInstall(info, apk)
                    installUpdate()
                },
                onFailure = { _updateState.value = UpdateCheckState.DownloadFailed(info) }
            )
        }
    }

    /**
     * Abre el instalador. Si el usuario aún no permitió "instalar apps
     * desconocidas" para ChargeLink, abre esa pantalla del sistema; al volver
     * basta con tocar "Instalar" de nuevo.
     */
    fun installUpdate() {
        val ready = _updateState.value as? UpdateCheckState.ReadyToInstall ?: return
        if (UpdateInstaller.canInstall(appContext)) {
            UpdateInstaller.install(appContext, ready.apk)
        } else {
            UpdateInstaller.openInstallPermissionSettings(appContext)
        }
    }

    fun refreshSystemInfo() {
        _systemInfo.value = SystemInfoState(
            notificationsAllowed = SystemSettings.notificationsEnabledInSystem(appContext),
            batteryOptimizationIgnored = SystemSettings.isIgnoringBatteryOptimizations(appContext),
            autoStartAvailable = SystemSettings.autoStartScreenAvailable(appContext),
            notificationPermissionGranted = SystemSettings.notificationPermissionGranted(appContext)
        )
    }

    fun setAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAlertsEnabled(enabled) }
    }

    fun setThresholdPercent(value: Int) {
        viewModelScope.launch { settingsRepository.setThresholdPercent(value) }
    }

    fun setProgressNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setProgressNotificationsEnabled(enabled) }
    }

    fun setLowBatteryEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLowBatteryEnabled(enabled) }
    }

    fun setLowBatteryPercent(value: Int) {
        viewModelScope.launch { settingsRepository.setLowBatteryPercent(value) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVibrationEnabled(enabled) }
    }

    fun setShowNotification(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowNotification(enabled) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setQuietHoursEnabled(enabled) }
    }

    fun setQuietStartMinute(minute: Int) {
        viewModelScope.launch { settingsRepository.setQuietStartMinute(minute) }
    }

    fun setQuietEndMinute(minute: Int) {
        viewModelScope.launch { settingsRepository.setQuietEndMinute(minute) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setMonitoringEnabled(enabled)
            if (enabled) {
                BatteryMonitorService.start(appContext)
            } else {
                BatteryMonitorService.stop(appContext)
            }
        }
    }

    fun setAutoStopEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoStopEnabled(enabled) }
    }

    fun setPcLinkEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPcLinkEnabled(enabled) }
    }

    fun setPcHost(host: String) {
        viewModelScope.launch { settingsRepository.setPcHost(host) }
    }

    fun setPcPort(port: Int) {
        viewModelScope.launch { settingsRepository.setPcPort(port) }
    }

    fun sendTestNotification() {
        notificationHelper.sendTestNotification()
    }
}
