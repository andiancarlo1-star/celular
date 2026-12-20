package com.chargelink.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Descarga el APK de una release y lanza el instalador del sistema.
 *
 * Android solo acepta la actualización si el APK está firmado con la misma
 * clave que la app instalada, así que un APK ajeno nunca reemplaza a ChargeLink.
 * Además, si GitHub publica el SHA-256 del archivo, se verifica antes de instalar.
 */
object UpdateInstaller {

    private const val DIR = "updates"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** ¿El usuario ya permitió a ChargeLink instalar apps? (Android 8+) */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Abre la pantalla del sistema para permitir "instalar apps desconocidas". */
    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * Descarga el APK a la caché de la app. [onProgress] recibe 0..1 (o -1 si
     * el tamaño es desconocido). Si ya estaba descargado y verificado, lo reutiliza.
     */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: return@withContext Result.failure(
            IllegalStateException("La release no incluye APK")
        )
        try {
            val dir = File(context.cacheDir, DIR).apply { mkdirs() }
            // Borra APKs de versiones anteriores para no ocupar espacio.
            dir.listFiles()?.forEach { if (!it.name.contains(info.latestVersion)) it.delete() }

            val target = File(dir, "ChargeLink-${info.latestVersion}.apk")
            if (target.exists() && isValid(target, info)) {
                onProgress(1f)
                return@withContext Result.success(target)
            }

            val partial = File(dir, target.name + ".part")
            val request = Request.Builder().url(url).header("User-Agent", "ChargeLink-Android").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("Respuesta vacía")
                val total = body.contentLength().takeIf { it > 0 } ?: info.apkSize
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        var done = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            output.write(buffer, 0, read)
                            done += read
                            onProgress(if (total > 0) done.toFloat() / total else -1f)
                        }
                    }
                }
            }
            if (!isValid(partial, info)) {
                partial.delete()
                error("El archivo descargado no coincide con la firma publicada")
            }
            target.delete()
            partial.renameTo(target)
            Result.success(target)
        } catch (t: Throwable) {
            ChargeLog.w("Descarga de actualización fallida", t)
            Result.failure(t)
        }
    }

    /** Lanza el instalador del sistema con el APK descargado. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun isValid(file: File, info: UpdateInfo): Boolean {
        if (file.length() == 0L) return false
        if (info.apkSize > 0 && file.length() != info.apkSize) return false
        val expected = info.apkSha256 ?: return true
        return sha256(file).equals(expected, ignoreCase = true)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
