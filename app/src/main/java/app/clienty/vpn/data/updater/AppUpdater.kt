package app.clienty.vpn.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class GitHubUpdateInfo(
    val versionTag: String,
    val releaseName: String,
    val changelog: String,
    val apkUrl: String,
    val apkSizeBytes: Long
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val info: GitHubUpdateInfo) : AppUpdateState
    data class Downloading(val info: GitHubUpdateInfo, val progressPct: Int) : AppUpdateState
    data class ReadyToInstall(val info: GitHubUpdateInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

object AppUpdater {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/shloma-gh/clienty-you/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(currentVersionName: String): Result<GitHubUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ClientyYou-Android/$currentVersionName")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub API вернул код $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val root = json.parseToJsonElement(body) as? JsonObject
                    ?: error("Некорректный ответ GitHub API")
                val tag = root["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
                if (tag.isBlank() || !isNewerVersion(tag, currentVersionName)) {
                    return@runCatching null
                }

                val assets = root["assets"] as? JsonArray ?: error("В релизе нет файлов")
                val apkAsset = assets.firstNotNullOfOrNull { el ->
                    val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
                    val name = obj["name"]?.jsonPrimitive?.content.orEmpty()
                    val url = obj["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) obj else null
                } ?: error("APK-файл в последнем релизе не найден")

                GitHubUpdateInfo(
                    versionTag = tag,
                    releaseName = root["name"]?.jsonPrimitive?.content?.ifBlank { tag } ?: tag,
                    changelog = root["body"]?.jsonPrimitive?.content.orEmpty().take(500),
                    apkUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.content.orEmpty(),
                    apkSizeBytes = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L
                )
            }
        }

    suspend fun downloadApk(
        context: Context,
        info: GitHubUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> old.delete() }
            val outFile = File(updatesDir, "ClientyYou-${info.versionTag}.apk")
            val tempFile = File(updatesDir, "download.tmp")

            var currentUrl = info.apkUrl
            var redirects = 0
            var conn: HttpURLConnection
            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "ClientyYou-Android")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirects < 6) {
                    val next = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (next.isNullOrBlank()) error("Пустой редирект при скачивании")
                    currentUrl = next
                    redirects++
                } else {
                    break
                }
            }

            if (conn.responseCode !in 200..299) {
                val code = conn.responseCode
                conn.disconnect()
                error("Ошибка загрузки APK (HTTP $code)")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.apkSizeBytes
            conn.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    var readTotal = 0L
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) {
                            val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
            conn.disconnect()
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            outFile
        }
    }

    /** Returns true if installer opened, false if unknown-sources permission must be granted first. */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    internal fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val rParts = normalizeVersion(remoteTag)
        val cParts = normalizeVersion(currentVersion)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun normalizeVersion(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return clean.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    }
}
