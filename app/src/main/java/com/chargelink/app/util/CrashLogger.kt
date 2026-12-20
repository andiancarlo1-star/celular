package com.chargelink.app.util

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registra fallos no capturados en un archivo de texto (crash.log en los
 * archivos de la app) además del logcat. Instalar en el Application.
 */
object CrashLogger {

    private const val TAG = "ChargeLinkCrash"
    private const val FILE_NAME = "crash.log"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrash(appContext, throwable)
            } catch (_: Exception) {
            }
            Log.e(TAG, "Uncaught exception on ${thread.name}", throwable)
            previous?.uncaughtException(thread, throwable)
                ?: Process.killProcess(Process.myPid())
        }
    }

    private fun writeCrash(context: Context, throwable: Throwable) {
        val file = File(context.filesDir, FILE_NAME)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        file.appendText(
            buildString {
                appendLine("[$timestamp] ${throwable.javaClass.name}: ${throwable.message}")
                throwable.stackTrace.forEach { appendLine("    at $it") }
                appendLine()
            }
        )
    }
}
