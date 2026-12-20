package com.chargelink.app

import android.app.Application
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.chargelink.app.notification.NotificationHelper
import com.chargelink.app.util.ChargeLog
import com.chargelink.app.util.CrashLogger
import com.chargelink.app.worker.MonitorWatchdogWorker
import com.chargelink.app.worker.UpdateCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ChargeLinkApplication : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CrashLogger.install(this)
        container.notificationHelper.ensureChannels()
        scheduleWatchdog(this)
        UpdateCheckWorker.schedule(this)
        appScope.launch {
            try {
                container.monitor.initialize(this@ChargeLinkApplication)
            } catch (t: Throwable) {
                ChargeLog.e("monitor init failed", t)
            }
        }
    }

    private fun scheduleWatchdog(context: Context) {
        val request = PeriodicWorkRequestBuilder<MonitorWatchdogWorker>(
            15, TimeUnit.MINUTES
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            MonitorWatchdogWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
