package com.chargelink.app.util

import com.chargelink.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Datos de la última release publicada.
 *
 * @param apkUrl enlace directo de descarga del APK (null si la release no trae APK).
 * @param apkSha256 hash SHA-256 del APK publicado por GitHub (null si no lo informa).
 */
data class UpdateInfo(
    val latestVersion: String,
    val pageUrl: String,
    val apkUrl: String?,
    val apkSize: Long,
    val apkSha256: String?,
    val notes: String
)

class UpdatesNotConfiguredException : IllegalStateException("Repositorio de actualizaciones no configurado")

/**
 * Comprueba la última versión publicada en GitHub Releases mediante la API
 * pública (`/repos/{owner}/{repo}/releases/latest`). Cada release debe traer
 * el APK firmado como archivo adjunto (y, si se quiere, ChargeLinkDesktop.exe
 * para la PC).
 */
object UpdateChecker {

    val repo: String = BuildConfig.UPDATE_REPO.trim()

    val isConfigured: Boolean
        get() = repo.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatest(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.failure(UpdatesNotConfiguredException())
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ChargeLink-Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                Result.success(parseRelease(body))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /** Convierte la respuesta JSON de la API de GitHub en [UpdateInfo]. */
    fun parseRelease(json: String): UpdateInfo {
        val obj = JSONObject(json)
        val tag = obj.getString("tag_name")
        val assets = obj.optJSONArray("assets")
        var apkUrl: String? = null
        var apkSize = 0L
        var apkSha: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true) &&
                    !name.contains("debug", ignoreCase = true)
                ) {
                    apkUrl = asset.optString("browser_download_url").ifBlank { null }
                    apkSize = asset.optLong("size", 0L)
                    apkSha = asset.optString("digest")
                        .takeIf { it.startsWith("sha256:") }
                        ?.removePrefix("sha256:")
                    break
                }
            }
        }
        return UpdateInfo(
            latestVersion = tag.removePrefix("v").removePrefix("V"),
            pageUrl = obj.optString("html_url"),
            apkUrl = apkUrl,
            apkSize = apkSize,
            apkSha256 = apkSha,
            notes = obj.optString("body").take(2000)
        )
    }
}
