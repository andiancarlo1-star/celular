package com.chargelink.app.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.notification.NotificationHelper
import com.chargelink.app.util.ChargeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano que mantiene viva la monitorización y muestra la
 * notificación persistente "ChargeLink está monitorizando la batería".
 *
 * El trabajo real lo hace [BatteryMonitorHandler] (también invocado por
 * BatteryReceiver), este servicio solo mantiene el proceso, la notificación
 * y un refresco periódico de seguridad por si el sistema no emite el
 * broadcast de batería de forma inmediata.
 */
class BatteryMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var notificationHelper: NotificationHelper

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        val container = (application as ChargeLinkApplication).container
        notificationHelper = container.notificationHelper
        notificationHelper.ensureChannels()
        container.monitor.initialize(this)

        val notification = notificationHelper.buildServiceNotification()
        startInForeground(notification)
        ChargeLog.i("Foreground service started")

        scope.launch {
            while (isActive) {
                delay(REFRESH_INTERVAL_MS)
                container.monitor.refresh(this@BatteryMonitorService)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        ChargeLog.i("Foreground service destroyed")
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIFICATION_ID_SERVICE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID_SERVICE, notification)
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private const val REFRESH_INTERVAL_MS = 30_000L

        fun start(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BatteryMonitorService::class.java))
        }
    }
}
