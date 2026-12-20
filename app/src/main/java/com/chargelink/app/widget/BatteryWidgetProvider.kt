package com.chargelink.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.RemoteViews
import com.chargelink.app.R
import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.model.ChargingState
import com.chargelink.app.util.BatteryIntentParser

/**
 * Widget de pantalla de inicio que muestra el nivel de batería y su estado.
 * Se refresca con el broadcast sticky de batería y en cada evento que
 * procesa [com.chargelink.app.service.BatteryMonitorHandler].
 */
class BatteryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val sticky = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val status = sticky?.let { BatteryIntentParser.parse(it) }
        if (status != null) {
            updateWidgets(context, appWidgetManager, appWidgetIds, status)
        }
    }

    companion object {
        fun pushUpdate(context: Context, status: BatteryStatus) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, BatteryWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids, status)
            }
        }

        private fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            status: BatteryStatus
        ) {
            val views = buildViews(context, status)
            for (id in ids) {
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildViews(context: Context, status: BatteryStatus): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.battery_widget)
            views.setTextViewText(R.id.widget_percent, "${status.percentage}%")
            val stateText = when (status.chargingState) {
                ChargingState.CHARGING -> context.getString(R.string.widget_state_charging)
                ChargingState.FULL -> context.getString(R.string.widget_state_full)
                ChargingState.DISCONNECTED -> context.getString(R.string.widget_state_disconnected)
            }
            views.setTextViewText(R.id.widget_state, stateText)
            val stateColor = if (status.isCharging) {
                context.getColor(R.color.widget_state_charging)
            } else {
                context.getColor(R.color.widget_state_idle)
            }
            views.setTextColor(R.id.widget_state, stateColor)
            return views
        }
    }
}
