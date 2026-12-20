package com.chargelink.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            alertsEnabled = prefs[Keys.ALERTS_ENABLED] ?: true,
            thresholdPercent = (prefs[Keys.THRESHOLD_PERCENT] ?: 100).coerceIn(50, 100),
            progressNotificationsEnabled = prefs[Keys.PROGRESS_NOTIFICATIONS_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            showNotification = prefs[Keys.SHOW_NOTIFICATION] ?: true,
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            autoStopEnabled = prefs[Keys.AUTO_STOP_ENABLED] ?: false,
            pcLinkEnabled = prefs[Keys.PC_LINK_ENABLED] ?: false,
            pcHost = prefs[Keys.PC_HOST] ?: "",
            pcPort = (prefs[Keys.PC_PORT] ?: 8765).coerceIn(1, 65535),
            pcToken = prefs[Keys.PC_TOKEN] ?: "",
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietStartMinute = (prefs[Keys.QUIET_START_MINUTE] ?: 1320).coerceIn(0, 1439),
            quietEndMinute = (prefs[Keys.QUIET_END_MINUTE] ?: 420).coerceIn(0, 1439),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            lowBatteryEnabled = prefs[Keys.LOW_BATTERY_ENABLED] ?: true,
            lowBatteryPercent = (prefs[Keys.LOW_BATTERY_PERCENT] ?: 20)
                .coerceIn(LOW_BATTERY_MIN, LOW_BATTERY_MAX)
        )
    }

    override suspend fun setAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ALERTS_ENABLED] = enabled }
    }

    override suspend fun setThresholdPercent(value: Int) {
        dataStore.edit { it[Keys.THRESHOLD_PERCENT] = value.coerceIn(50, 100) }
    }

    override suspend fun setProgressNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PROGRESS_NOTIFICATIONS_ENABLED] = enabled }
    }

    override suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    override suspend fun setVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    override suspend fun setShowNotification(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_NOTIFICATION] = enabled }
    }

    override suspend fun setMonitoringEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    override suspend fun setAutoStopEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_STOP_ENABLED] = enabled }
    }

    override suspend fun setPcLinkEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PC_LINK_ENABLED] = enabled }
    }

    override suspend fun setPcHost(host: String) {
        dataStore.edit { it[Keys.PC_HOST] = host.trim() }
    }

    override suspend fun setPcPort(port: Int) {
        dataStore.edit { it[Keys.PC_PORT] = port.coerceIn(1, 65535) }
    }

    override suspend fun setPcToken(token: String) {
        dataStore.edit { it[Keys.PC_TOKEN] = token.trim() }
    }

    override suspend fun setQuietHoursEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    override suspend fun setQuietStartMinute(minute: Int) {
        dataStore.edit { it[Keys.QUIET_START_MINUTE] = minute.coerceIn(0, 1439) }
    }

    override suspend fun setQuietEndMinute(minute: Int) {
        dataStore.edit { it[Keys.QUIET_END_MINUTE] = minute.coerceIn(0, 1439) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setLowBatteryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LOW_BATTERY_ENABLED] = enabled }
    }

    override suspend fun setLowBatteryPercent(value: Int) {
        dataStore.edit { it[Keys.LOW_BATTERY_PERCENT] = value.coerceIn(LOW_BATTERY_MIN, LOW_BATTERY_MAX) }
    }

    companion object {
        const val LOW_BATTERY_MIN = 10
        const val LOW_BATTERY_MAX = 50
    }

    private object Keys {
        val LOW_BATTERY_ENABLED = booleanPreferencesKey("low_battery_enabled")
        val LOW_BATTERY_PERCENT = intPreferencesKey("low_battery_percent")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        val THRESHOLD_PERCENT = intPreferencesKey("threshold_percent")
        val PROGRESS_NOTIFICATIONS_ENABLED = booleanPreferencesKey("progress_notifications_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val SHOW_NOTIFICATION = booleanPreferencesKey("show_notification")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val AUTO_STOP_ENABLED = booleanPreferencesKey("auto_stop_enabled")
        val PC_LINK_ENABLED = booleanPreferencesKey("pc_link_enabled")
        val PC_HOST = stringPreferencesKey("pc_host")
        val PC_PORT = intPreferencesKey("pc_port")
        val PC_TOKEN = stringPreferencesKey("pc_token")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MINUTE = intPreferencesKey("quiet_start_minute")
        val QUIET_END_MINUTE = intPreferencesKey("quiet_end_minute")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
