package com.chargelink.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.util.ChargeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recibe ACTION_BATTERY_CHANGED. Como es un broadcast sticky protegido, se
 * entrega aunque la app esté cerrada, siempre que el proceso no esté
 * forzado por el sistema (por eso se recomienda desactivar la optimización
 * de batería y activar el inicio automático en Xiaomi).
 */
class BatteryReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BATTERY_CHANGED) return

        val pendingResult = goAsync()
        scope.launch {
            try {
                val app = context.applicationContext as ChargeLinkApplication
                app.container.monitor.initialize(context.applicationContext)
                app.container.monitor.handleBatteryChanged(intent)
            } catch (t: Throwable) {
                ChargeLog.e("BatteryReceiver error", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
