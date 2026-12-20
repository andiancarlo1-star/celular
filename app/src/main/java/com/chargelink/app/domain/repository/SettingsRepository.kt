package com.chargelink.app.domain.repository

import com.chargelink.app.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setAlertsEnabled(enabled: Boolean)
    suspend fun setThresholdPercent(value: Int)
    suspend fun setProgressNotificationsEnabled(enabled: Boolean)
    suspend fun setSoundEnabled(enabled: Boolean)
    suspend fun setVibrationEnabled(enabled: Boolean)
    suspend fun setShowNotification(enabled: Boolean)
    suspend fun setMonitoringEnabled(enabled: Boolean)
    suspend fun setAutoStopEnabled(enabled: Boolean)
    suspend fun setPcLinkEnabled(enabled: Boolean)
    suspend fun setPcHost(host: String)
    suspend fun setPcPort(port: Int)
    suspend fun setPcToken(token: String)
    suspend fun setQuietHoursEnabled(enabled: Boolean)
    suspend fun setQuietStartMinute(minute: Int)
    suspend fun setQuietEndMinute(minute: Int)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setLowBatteryEnabled(enabled: Boolean)
    suspend fun setLowBatteryPercent(value: Int)
}
