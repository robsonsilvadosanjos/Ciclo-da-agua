package com.example

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState

    data class UpToDate(
        val currentVersion: String,
        val latestTag: String,
        val releasePageUrl: String,
    ) : UpdateCheckState

    data class UpdateAvailable(
        val currentVersion: String,
        val latestTag: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val releasePageUrl: String,
        val apkSizeBytes: Long?,
    ) : UpdateCheckState

    data class Downloading(
        val latestTag: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateCheckState

    data class ReadyToInstall(
        val latestTag: String,
        val apkPath: String,
        val needsUnknownSourcePermission: Boolean,
    ) : UpdateCheckState

    data class Error(
        val message: String,
    ) : UpdateCheckState
}

object AppUpdateChecker {
    const val REPO_RELEASES_PAGE_URL =
        "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases"
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/robsonsilvadosanjos/Ciclo-da-gua/releases/latest"
    private const val MAX_REDIRECTS = 5
    private const val UPDATES_DIR = "updates"
    private const val UPDATE_APK_FILENAME = "ciclo-da-agua-update.apk"

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CicloDaAgua-Android/$currentVersion")
            }

            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext UpdateCheckState.Error(
                    if (statusCode == 404) {
                        "Nenhuma versão publicada encontrada ainda."
                    } else {
                        "Não foi possível consultar atualizações (HTTP $statusCode)."
                    },
                )
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseReleaseJson(body, currentVersion)
        } catch (_: Exception) {
            UpdateCheckState.Error("Sem conexão para verificar atualizações no momento.")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        latestTag: String,
        expectedSizeBytes: Long?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val safeUrl = sanitizeHttpsUrl(downloadUrl)
            ?: return@withContext UpdateCheckState.Error("Endereço para baixar inválido.")
        if (!safeUrl.contains(".apk", ignoreCase = true) && expectedSizeBytes == null) {
            return@withContext UpdateCheckState.Error("Nenhum arquivo APK direto encontrado nesta versão.")
        }

        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        updatesDir.listFiles()?.forEach { oldFile ->
            if (oldFile.name.endsWith(".apk") || oldFile.name.endsWith(".part")) {
                oldFile.delete()
            }
        }

        val partFile = File(updatesDir, "$UPDATE_APK_FILENAME.part")
        val targetFile = File(updatesDir, UPDATE_APK_FILENAME)

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingHttpsRedirects(safeUrl)
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext UpdateCheckState.Error(
                    "Falha ao baixar o APK (HTTP $statusCode).",
                )
            }

            val headerLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connection.contentLengthLong
            } else {
                connection.contentLength.toLong()
            }
            val totalBytes = when {
                headerLength > 0L -> headerLength
                expectedSizeBytes != null && expectedSizeBytes > 0L -> expectedSizeBytes
                else -> -1L
            }

            var downloaded = 0L
            var lastReported = 0L
            onProgress(0L, totalBytes)

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReported >= 64 * 1024 || (totalBytes > 0 && downloaded >= totalBytes)) {
                            lastReported = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (!hasZipMagicHeader(partFile) || partFile.length() < 1_024L) {
                partFile.delete()
                return@withContext UpdateCheckState.Error("O arquivo baixado não é um pacote APK válido.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            UpdateCheckState.ReadyToInstall(
                latestTag = latestTag,
                apkPath = targetFile.absolutePath,
                needsUnknownSourcePermission = !canInstallUnknownApps(context),
            )
        } catch (_: Exception) {
            partFile.delete()
            UpdateCheckState.Error("Não foi possível concluir o recebimento da atualização.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingHttpsRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "CicloDaAgua-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                val nextHttps = sanitizeHttpsUrl(location)
                    ?: throw IllegalStateException("Redirect URL is not HTTPS")
                currentUrl = nextHttps
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    fun hasZipMagicHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return FileInputStream(file).use { stream ->
            val header = ByteArray(2)
            stream.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
        }
    }

    fun canInstallUnknownApps(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun parseReleaseJson(
        jsonBody: String,
        currentVersion: String,
    ): UpdateCheckState {
        return try {
            val json = JSONObject(jsonBody)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isEmpty()) {
                return UpdateCheckState.Error("Resposta inválida do servidor de atualizações.")
            }

            val rawPageUrl = json.optString("html_url").trim()
            val safePageUrl = sanitizeHttpsUrl(rawPageUrl) ?: REPO_RELEASES_PAGE_URL
            val releaseTitle = json.optString("name").trim().ifEmpty { tagName }
            val releaseNotes = json.optString("body").trim()

            var apkDownloadUrl: String? = null
            var apkSize: Long? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val candidateUrl = sanitizeHttpsUrl(asset.optString("browser_download_url"))
                        if (candidateUrl != null) {
                            apkDownloadUrl = candidateUrl
                            val sizeVal = asset.optLong("size", -1L)
                            apkSize = if (sizeVal > 0L) sizeVal else null
                            break
                        }
                    }
                }
            }

            if (isRemoteVersionNewer(remoteTag = tagName, localVersion = currentVersion)) {
                UpdateCheckState.UpdateAvailable(
                    currentVersion = currentVersion,
                    latestTag = tagName,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    downloadUrl = apkDownloadUrl ?: safePageUrl,
                    releasePageUrl = safePageUrl,
                    apkSizeBytes = apkSize,
                )
            } else {
                UpdateCheckState.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = tagName,
                    releasePageUrl = safePageUrl,
                )
            }
        } catch (_: Exception) {
            UpdateCheckState.Error("Não foi possível ler os dados da última versão.")
        }
    }

    fun isRemoteVersionNewer(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = extractSemanticSegments(remoteTag)
        val localParts = extractSemanticSegments(localVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun extractSemanticSegments(versionRaw: String): List<Int> {
        val cleaned = versionRaw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.')
            .mapNotNull { segment -> segment.filter { it.isDigit() }.toIntOrNull() }
    }

    fun sanitizeHttpsUrl(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        return if (trimmed.startsWith("https://")) trimmed else null
    }

    fun formatApkSizeMb(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return "%.1f MB".format(mb)
    }
}
