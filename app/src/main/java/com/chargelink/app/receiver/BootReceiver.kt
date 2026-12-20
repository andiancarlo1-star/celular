package com.chargelink.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.service.BatteryMonitorService
import com.chargelink.app.util.ChargeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Reinicia la monitorización después de un reinicio o de una actualización
 * de la app, si el usuario la tiene activada. No intenta saltarse
 * restricciones de seguridad: en Xiaomi el usuario debe habilitar el
 * "Inicio automático" manualmente.
 */
class BootReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        val app = context.applicationContext as ChargeLinkApplication
                        val settings = app.container.settingsRepository.settings.first()
                        if (settings.monitoringEnabled) {
                            ChargeLog.i("BootReceiver: resuming monitoring")
                            BatteryMonitorService.start(context)
                        }
                    } catch (t: Throwable) {
                        ChargeLog.w("BootReceiver: could not resume monitoring (may require autostart permission)", t)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
