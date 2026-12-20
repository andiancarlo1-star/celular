package com.chargelink.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.service.BatteryMonitorService
import com.chargelink.app.util.ChargeLog
import kotlinx.coroutines.flow.first

/**
 * Guardián del servicio de monitorización. En algunos fabricantes (Xiaomi,
 * Samsung…) el sistema mata el servicio en segundo plano; este worker se
 * ejecuta periódicamente y lo reinicia si el usuario tiene la monitorización
 * activada y el servicio ya no está vivo.
 */
class MonitorWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as ChargeLinkApplication
            val settings = app.container.settingsRepository.settings.first()
            if (settings.monitoringEnabled && !BatteryMonitorService.isRunning) {
                ChargeLog.w("Watchdog: servicio de monitorizacion caido, reiniciando")
                BatteryMonitorService.start(applicationContext)
            }
            Result.success()
        } catch (t: Throwable) {
            ChargeLog.w("Watchdog: error comprobando el servicio", t)
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "chargelink_monitor_watchdog"
    }
}
