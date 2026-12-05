package com.juegoclue.app.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.juegoclue.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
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
 * Comprobador, descargador e instalador automático de actualizaciones desde GitHub Releases (Regla 8).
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

    /**
     * Descarga el APK de actualización dentro del caché privado de la app reportando
     * el progreso en porcentaje (0..100). Maneja redirecciones de GitHub Releases.
     */
    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "JuegoClue_update.apk")
            if (outFile.exists()) outFile.delete()

            var currentUrl = apkUrl
            var conn: HttpURLConnection? = null
            var redirects = 0

            while (redirects < 8) {
                val nextConn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "JuegoClue-Android")
                }
                val code = nextConn.responseCode
                if (code in listOf(
                        HttpURLConnection.HTTP_MOVED_PERM,
                        HttpURLConnection.HTTP_MOVED_TEMP,
                        HttpURLConnection.HTTP_SEE_OTHER,
                        307,
                        308
                    )
                ) {
                    val location = nextConn.getHeaderField("Location")
                    nextConn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirección inválida al descargar el APK.")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else {
                    conn = nextConn
                    break
                }
            }

            val activeConn = conn ?: throw IllegalStateException("Demasiadas redirecciones al descargar el APK.")
            try {
                if (activeConn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("No se pudo descargar el APK (HTTP ${activeConn.responseCode}).")
                }

                val totalBytes = activeConn.contentLengthLong
                var downloadedBytes = 0L
                var lastReportedPct = -1

                activeConn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                        output.flush()
                    }
                }
                withContext(Dispatchers.Main) { onProgress(100) }
                outFile
            } finally {
                activeConn.disconnect()
            }
        }
    }

    /**
     * Comprueba si Android permite a esta app lanzar el instalador de paquetes.
     */
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /**
     * Abre directamente la pantalla de permiso "Instalar apps desconocidas" para Juego Clue.
     */
    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /**
     * Lanza el instalador nativo de Android con el APK descargado mediante FileProvider.
     */
    fun installApk(context: Context, apkFile: File) {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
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
