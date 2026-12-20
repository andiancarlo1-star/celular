package com.chargelink.app.domain.model

data class AppSettings(
    val alertsEnabled: Boolean = true,
    val thresholdPercent: Int = 100,
    val progressNotificationsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val showNotification: Boolean = true,
    val monitoringEnabled: Boolean = true,
    val autoStopEnabled: Boolean = false,
    val pcLinkEnabled: Boolean = false,
    val pcHost: String = "",
    val pcPort: Int = 8765,
    val pcToken: String = "",
    val quietHoursEnabled: Boolean = false,
    val quietStartMinute: Int = 1320,
    val quietEndMinute: Int = 420,
    val onboardingCompleted: Boolean = false,
    val lowBatteryEnabled: Boolean = true,
    val lowBatteryPercent: Int = 20
)
