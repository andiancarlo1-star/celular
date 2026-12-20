package com.chargelink.app.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.chargelink.app.MainActivity
import com.chargelink.app.R

/**
 * Centraliza la creación de canales y notificaciones.
 */
class NotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alerts_desc)
            enableLights(true)
            lightColor = Color.GREEN
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), null)
            enableVibration(true)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            context.getString(R.string.channel_service_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_service_desc)
            setShowBadge(false)
        }

        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.channel_progress_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_progress_desc)
            enableVibration(false)
            setSound(null, null)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            context.getString(R.string.channel_updates_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_updates_desc)
        }

        notificationManager.createNotificationChannels(
            listOf(alertsChannel, serviceChannel, progressChannel, updatesChannel)
        )
    }

    /**
     * Aviso de versión nueva disponible. Al tocarla abre Configuración, donde
     * está el botón para descargar e instalar.
     */
    fun sendUpdateAvailableNotification(version: String) {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val title = context.getString(R.string.notification_update_title)
        val content = context.getString(R.string.notification_update_body, version)
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_battery)
            .setColor(ContextCompat.getColor(context, R.color.ic_launcher_background))
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setContentIntent(pending)
            .setAutoCancel(true)
        notificationManager.notify(NOTIFICATION_ID_UPDATE, builder.build())
    }

    /**
     * Notificación de alerta cuando se alcanza el porcentaje configurado.
     * Respeta los ajustes de sonido/vibración configurados en la app.
     */
    fun sendThresholdNotification(deviceName: String, percent: Int, sound: Boolean, vibration: Boolean) {
        val isFull = percent >= 100
        val title = if (isFull) {
            context.getString(R.string.notification_full_title)
        } else {
            context.getString(R.string.notification_threshold_title, percent)
        }
        val content = if (isFull) {
            context.getString(R.string.notification_full_body, deviceName, percent)
        } else {
            context.getString(R.string.notification_threshold_body, percent)
        }

        val builder = baseBuilder(CHANNEL_ALERTS, R.drawable.ic_stat_battery)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)

        if (sound) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }
        if (vibration) {
            builder.setVibrate(longArrayOf(0, 250, 150, 250))
        }

        notificationManager.notify(NOTIFICATION_ID_ALERT, builder.build())
    }

    /**
     * Aviso de batería baja. El nivel crítico usa sonido y vibración siempre.
     */
    fun sendLowBatteryNotification(
        deviceName: String,
        percent: Int,
        critical: Boolean,
        sound: Boolean,
        vibration: Boolean
    ) {
        val title = if (critical) {
            context.getString(R.string.notification_low_critical_title, percent)
        } else {
            context.getString(R.string.notification_low_title, percent)
        }
        val content = context.getString(R.string.notification_low_body, deviceName, percent)
        val builder = baseBuilder(CHANNEL_ALERTS, R.drawable.ic_stat_battery)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)
        if (sound || critical) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }
        if (vibration || critical) {
            builder.setVibrate(longArrayOf(0, 250, 150, 250))
        }
        notificationManager.notify(NOTIFICATION_ID_LOW_BATTERY, builder.build())
    }

    /**
     * Notificación de avance cada 10 % mientras carga.
     */
    fun sendProgressNotification(deviceName: String, percent: Int) {
        val title = context.getString(R.string.notification_progress_title, percent)
        val content = context.getString(R.string.notification_progress_body, deviceName, percent)
        val builder = baseBuilder(CHANNEL_PROGRESS, R.drawable.ic_stat_battery)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)

        notificationManager.notify(NOTIFICATION_ID_PROGRESS_BASE + percent, builder.build())
    }

    /**
     * Notificación de prueba (modo demostración).
     */
    fun sendTestNotification() {
        val title = context.getString(R.string.notification_test_title)
        val content = context.getString(R.string.notification_test_body)
        val builder = baseBuilder(CHANNEL_ALERTS, R.drawable.ic_stat_battery)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)

        notificationManager.notify(NOTIFICATION_ID_TEST, builder.build())
    }

    /**
     * Notificación de auto-stop: avisa que la carga se pausó (root funcionó) o
     * que hay que desconectar el cargador (no hay root). Siempre con sonido y
     * vibración porque es una acción urgente.
     */
    fun sendAutoStopNotification(deviceName: String, percent: Int, actuallyStopped: Boolean) {
        val title = if (actuallyStopped) {
            context.getString(R.string.notification_autostop_title)
        } else {
            context.getString(R.string.notification_autostop_unplug_title)
        }
        val content = if (actuallyStopped) {
            context.getString(R.string.notification_autostop_stopped_body, deviceName, percent)
        } else {
            context.getString(R.string.notification_autostop_unplug_body, deviceName, percent)
        }
        val builder = baseBuilder(CHANNEL_ALERTS, R.drawable.ic_stat_battery)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setVibrate(longArrayOf(0, 250, 150, 250))

        notificationManager.notify(NOTIFICATION_ID_AUTOSTOP, builder.build())
    }

    /**
     * Notificación persistente del servicio en primer plano.
     */
    fun buildServiceNotification(): Notification {
        return baseBuilder(CHANNEL_SERVICE, R.drawable.ic_stat_battery)
            .setContentTitle(context.getString(R.string.notification_service_title))
            .setContentText(context.getString(R.string.notification_service_text))
            .setOngoing(true)
            .build()
    }

    private fun baseBuilder(channelId: String, iconRes: Int): NotificationCompat.Builder {
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setColor(ContextCompat.getColor(context, R.color.ic_launcher_background))
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
    }

    companion object {
        const val CHANNEL_ALERTS = "chargelink_alerts"
        const val CHANNEL_SERVICE = "chargelink_service"
        const val CHANNEL_PROGRESS = "chargelink_progress"
        const val CHANNEL_UPDATES = "chargelink_updates"
        const val NOTIFICATION_ID_ALERT = 1001
        const val NOTIFICATION_ID_TEST = 1002
        const val NOTIFICATION_ID_SERVICE = 1003
        const val NOTIFICATION_ID_AUTOSTOP = 1004
        const val NOTIFICATION_ID_UPDATE = 1005
        const val NOTIFICATION_ID_LOW_BATTERY = 1006
        const val NOTIFICATION_ID_PROGRESS_BASE = 2000
    }
}
