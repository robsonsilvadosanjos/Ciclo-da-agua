package com.example

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale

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
        val sha256Digest: String? = null,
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

    private val TRUSTED_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )
    private val BUILD_NUMBER_REGEX = Regex("(?i)-b(\\d+)")
    private val SHA256_REGEX = Regex("(?i)^sha256:([0-9a-f]{64})$")

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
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
                    when (statusCode) {
                        404 -> "Nenhuma versão publicada encontrada ainda."
                        403, 429 -> "Limite temporário de consultas atingido. Tente novamente em alguns minutos."
                        else -> "Não foi possível consultar atualizações (HTTP $statusCode)."
                    },
                )
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseReleaseJson(body, currentVersion, currentVersionCode)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            UpdateCheckState.Error("Tempo esgotado ao consultar atualizações. Tente novamente.")
        } catch (_: UnknownHostException) {
            UpdateCheckState.Error("Sem conexão com a internet para verificar atualizações.")
        } catch (_: ConnectException) {
            UpdateCheckState.Error("Não foi possível conectar ao servidor de atualizações.")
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
        expectedSha256: String? = null,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val safeUrl = sanitizeTrustedGitHubHttpsUrl(downloadUrl)
            ?: return@withContext UpdateCheckState.Error("Endereço de download inválido ou não confiável.")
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
                    when (statusCode) {
                        403, 429 -> "Limite temporário de downloads atingido. Tente novamente em alguns minutos."
                        else -> "Falha ao baixar o APK (HTTP $statusCode)."
                    },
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
                        currentCoroutineContext().ensureActive()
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

            currentCoroutineContext().ensureActive()

            if (totalBytes > 0L && downloaded != totalBytes) {
                partFile.delete()
                return@withContext UpdateCheckState.Error("O download foi interrompido antes de concluir. Tente novamente.")
            }

            if (expectedSizeBytes != null && expectedSizeBytes > 0L && partFile.length() != expectedSizeBytes) {
                partFile.delete()
                return@withContext UpdateCheckState.Error("O arquivo baixado está incompleto. Tente novamente.")
            }

            if (!hasZipMagicHeader(partFile) || partFile.length() < 1_024L) {
                partFile.delete()
                return@withContext UpdateCheckState.Error("O arquivo baixado não é um pacote APK válido.")
            }

            if (!expectedSha256.isNullOrBlank() && !verifyFileSha256(partFile, expectedSha256)) {
                partFile.delete()
                return@withContext UpdateCheckState.Error("A verificação de integridade do APK falhou. Tente novamente.")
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
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (_: SocketTimeoutException) {
            partFile.delete()
            UpdateCheckState.Error("Tempo esgotado durante o download. Verifique sua conexão e tente novamente.")
        } catch (_: UnknownHostException) {
            partFile.delete()
            UpdateCheckState.Error("Sem conexão com a internet durante o download.")
        } catch (_: ConnectException) {
            partFile.delete()
            UpdateCheckState.Error("Não foi possível conectar para baixar a atualização.")
        } catch (e: IOException) {
            partFile.delete()
            val msg = e.message.orEmpty()
            if (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("space", ignoreCase = true)) {
                UpdateCheckState.Error("Espaço insuficiente no aparelho para baixar a atualização.")
            } else {
                UpdateCheckState.Error("Erro de rede ao baixar a atualização. Tente novamente.")
            }
        } catch (e: IllegalStateException) {
            partFile.delete()
            val message = if (e.message?.contains("redirect", ignoreCase = true) == true) {
                "O redirecionamento do servidor não é confiável."
            } else {
                "Não foi possível concluir o recebimento da atualização."
            }
            UpdateCheckState.Error(message)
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
            val safeCurrentUrl = sanitizeTrustedGitHubHttpsUrl(currentUrl)
                ?: throw IllegalStateException("Redirect URL is not trusted HTTPS")
            val conn = (URL(safeCurrentUrl).openConnection() as HttpURLConnection).apply {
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
                val nextHttps = sanitizeTrustedGitHubHttpsUrl(location)
                    ?: throw IllegalStateException("Redirect URL is not trusted HTTPS")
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
        currentVersionCode: Int = 0,
    ): UpdateCheckState {
        return try {
            val json = JSONObject(jsonBody)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isEmpty()) {
                return UpdateCheckState.Error("Resposta inválida do servidor de atualizações.")
            }

            val rawPageUrl = json.optString("html_url").trim()
            val safePageUrl = sanitizeTrustedGitHubHttpsUrl(rawPageUrl) ?: REPO_RELEASES_PAGE_URL
            val releaseTitle = json.optString("name").trim().ifEmpty { tagName }
            val releaseNotes = cleanReleaseNotes(json.optString("body"))

            var apkDownloadUrl: String? = null
            var apkSize: Long? = null
            var apkSha256: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val candidateUrl = sanitizeTrustedGitHubHttpsUrl(asset.optString("browser_download_url"))
                        if (candidateUrl != null) {
                            apkDownloadUrl = candidateUrl
                            val sizeVal = asset.optLong("size", -1L)
                            apkSize = if (sizeVal > 0L) sizeVal else null
                            apkSha256 = extractSha256Digest(asset.optString("digest"))
                            break
                        }
                    }
                }
            }

            if (isRemoteVersionNewer(
                    remoteTag = tagName,
                    localVersion = currentVersion,
                    localVersionCode = currentVersionCode,
                )
            ) {
                UpdateCheckState.UpdateAvailable(
                    currentVersion = currentVersion,
                    latestTag = tagName,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    downloadUrl = apkDownloadUrl ?: safePageUrl,
                    releasePageUrl = safePageUrl,
                    apkSizeBytes = apkSize,
                    sha256Digest = apkSha256,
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

    fun isRemoteVersionNewer(
        remoteTag: String,
        localVersion: String,
        localVersionCode: Int = 0,
    ): Boolean {
        val remoteParts = extractSemanticSegments(remoteTag)
        val localParts = extractSemanticSegments(localVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }

        val remoteBuild = extractBuildNumber(remoteTag) ?: return false
        val localBuild = if (localVersionCode > 0) {
            localVersionCode
        } else {
            extractBuildNumber(localVersion) ?: return false
        }
        return remoteBuild > localBuild
    }

    fun extractBuildNumber(versionRaw: String): Int? {
        return BUILD_NUMBER_REGEX.find(versionRaw.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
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

    fun extractSha256Digest(rawDigest: String?): String? {
        val trimmed = rawDigest?.trim().orEmpty()
        return SHA256_REGEX.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.lowercase()
    }

    fun verifyFileSha256(file: File, expectedHex: String): Boolean {
        val normalizedExpected = expectedHex.trim().removePrefix("sha256:").lowercase()
        if (normalizedExpected.length != 64 || !file.exists()) return false
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            val actualBytes = digest.digest()
            val expectedBytes = ByteArray(32) { i ->
                normalizedExpected.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            MessageDigest.isEqual(actualBytes, expectedBytes)
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeHttpsUrl(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        return if (trimmed.startsWith("https://")) trimmed else null
    }

    fun sanitizeTrustedGitHubHttpsUrl(url: String?): String? {
        val httpsUrl = sanitizeHttpsUrl(url) ?: return null
        return try {
            val uri = URI(httpsUrl)
            val host = uri.host?.lowercase() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val isTrusted = host in TRUSTED_GITHUB_HOSTS || host.endsWith(".githubusercontent.com")
            if (isTrusted) httpsUrl else null
        } catch (_: Exception) {
            null
        }
    }

    fun formatApkSizeMb(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(PT_BR_LOCALE, "%.1f MB", mb)
    }

    private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")

    fun cleanReleaseNotes(raw: String): String {
        return raw
            .replace("**", "")
            .replace("`", "")
            .trim()
    }
}
