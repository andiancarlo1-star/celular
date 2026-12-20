package com.chargelink.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chargelink.app.BuildConfig
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.domain.logic.VersionComparator
import com.chargelink.app.util.ChargeLog
import com.chargelink.app.util.UpdateChecker
import java.util.concurrent.TimeUnit

/**
 * Busca una versión nueva una vez al día (solo con conexión) y avisa con una
 * notificación. Cada versión se notifica una sola vez.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!UpdateChecker.isConfigured) return Result.success()
        val info = UpdateChecker.checkLatest().getOrElse {
            ChargeLog.w("Chequeo de actualizaciones fallido: ${it.message}")
            return Result.retry()
        }
        if (!VersionComparator.isNewer(info.latestVersion, BuildConfig.VERSION_NAME)) {
            return Result.success()
        }
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_NOTIFIED, null) == info.latestVersion) return Result.success()

        val app = applicationContext as ChargeLinkApplication
        app.container.notificationHelper.sendUpdateAvailableNotification(info.latestVersion)
        prefs.edit().putString(KEY_NOTIFIED, info.latestVersion).apply()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "chargelink_update_check"
        private const val PREFS = "chargelink_updates"
        private const val KEY_NOTIFIED = "notified_version"

        fun schedule(context: Context) {
            if (!UpdateChecker.isConfigured) {
                WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
