package com.chargelink.app

import android.content.Context
import com.chargelink.app.data.local.AppDatabase
import com.chargelink.app.data.preferences.SettingsRepositoryImpl
import com.chargelink.app.data.preferences.settingsDataStore
import com.chargelink.app.data.repository.BatteryRepositoryImpl
import com.chargelink.app.data.repository.ChargingSessionRepositoryImpl
import com.chargelink.app.domain.repository.BatteryRepository
import com.chargelink.app.domain.repository.ChargingRepository
import com.chargelink.app.domain.repository.SettingsRepository
import com.chargelink.app.notification.NotificationHelper
import com.chargelink.app.service.BatteryMonitorHandler

/**
 * Contenedor manual de dependencias (DI ligera, sin frameworks).
 * Sustituible por Hilt si el proyecto crece.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val applicationContext: Context get() = appContext

    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val chargingSessionDao = database.chargingSessionDao()

    val settingsRepository: SettingsRepository =
        SettingsRepositoryImpl(appContext.settingsDataStore)

    val chargingRepository: ChargingRepository =
        ChargingSessionRepositoryImpl(chargingSessionDao)

    val batteryRepository: BatteryRepository = BatteryRepositoryImpl()

    val notificationHelper: NotificationHelper = NotificationHelper(appContext)

    val monitor: BatteryMonitorHandler = BatteryMonitorHandler(
        batteryRepository = batteryRepository,
        chargingRepository = chargingRepository,
        settingsRepository = settingsRepository,
        notificationHelper = notificationHelper
    )
}
