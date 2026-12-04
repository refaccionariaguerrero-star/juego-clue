package com.juegoclue.app.updater

import com.juegoclue.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resultado de la comprobación de actualizaciones en GitHub Releases.
 */
sealed class UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseNotes: String,
        val directApkUrl: String
    ) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Comprobador de actualizaciones conectado a GitHub Releases (Regla 8).
 * Descarga directa siempre desde: .../releases/latest/download/JuegoClue.apk
 */
object AppUpdateChecker {

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO.trim()
        if (repo.isBlank()) {
            return@withContext UpdateCheckResult.NotConfigured
        }

        runCatching {
            val url = URL("https://api.github.com/repos/$repo/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "JuegoClue-Android")
            }

            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return@withContext UpdateCheckResult.Error("No se encontró un Release publicado (HTTP $code).")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").removePrefix("v").trim()
            val notes = json.optString("body", "Nueva actualización disponible.")
            val directApkUrl = "https://github.com/$repo/releases/latest/download/JuegoClue.apk"

            if (tagName.isNotBlank() && isNewerVersion(tagName, BuildConfig.VERSION_NAME)) {
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = tagName,
                    releaseNotes = notes,
                    directApkUrl = directApkUrl
                )
            } else {
                UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }
        }.getOrElse { ex ->
            UpdateCheckResult.Error(ex.message ?: "Error de conexión al buscar actualizaciones.")
        }
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}

