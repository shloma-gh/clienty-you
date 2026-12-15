package app.clienty.vpn.data.parser

import android.content.Context
import app.clienty.vpn.data.DeviceIdentity
import android.util.Base64
import app.clienty.vpn.data.model.VpnNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class SubscriptionFetchResult(
    val nodes: List<VpnNode>,
    val suggestedName: String? = null,
    val uploadBytes: Long? = null,
    val downloadBytes: Long? = null,
    val totalBytes: Long? = null,
    val expireEpochSec: Long? = null,
    val error: String? = null
)

object SubscriptionFetcher {

    suspend fun fetch(rawUrl: String, context: Context): SubscriptionFetchResult = withContext(Dispatchers.IO) {
        val normalizedUrl = rawUrl.trim()
        if (!normalizedUrl.startsWith("http://", ignoreCase = true) &&
            !normalizedUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext SubscriptionFetchResult(
                nodes = emptyList(),
                error = "URL должен начинаться с https:// или http://"
            )
        }

        runCatching {
            val conn = (URL(normalizedUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                DeviceIdentity.headers(context).forEach { (key, value) -> setRequestProperty(key, value) }
                setRequestProperty("Accept", "*/*")
            }

            try {
                val code = conn.responseCode
                if (conn.getHeaderField("x-hwid-blocked").equals("true", true)) {
                    return@withContext SubscriptionFetchResult(emptyList(), error = "Это устройство заблокировано провайдером подписки.")
                }
                if (conn.getHeaderField("x-hwid-max-devices-reached").equals("true", true) ||
                    conn.getHeaderField("x-hwid-limit").equals("true", true)) {
                    return@withContext SubscriptionFetchResult(emptyList(), error = "Достигнут лимит устройств подписки. Удалите старое устройство в личном кабинете или обратитесь к провайдеру.")
                }
                if (conn.getHeaderField("x-hwid-not-supported").equals("true", true)) {
                    return@withContext SubscriptionFetchResult(emptyList(), error = "Сервер не принял HWID устройства. Обратитесь к провайдеру подписки.")
                }
                if (code !in 200..299) {
                    return@withContext SubscriptionFetchResult(
                        nodes = emptyList(),
                        error = "HTTP $code: ${conn.responseMessage ?: "ошибка сервера"}"
                    )
                }

                val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                val parsedNodes = UriConfigParser.parseBatch(body)
                if (parsedNodes.isEmpty()) {
                    return@withContext SubscriptionFetchResult(
                        nodes = emptyList(),
                        error = "Подписка загружена, но поддерживаемые узлы не найдены"
                    )
                }

                val userInfo = parseUserInfo(conn.getHeaderField("Subscription-Userinfo"))
                val headerTitle = parseTitleHeader(
                    conn.getHeaderField("Profile-Title") ?: conn.getHeaderField("Subscription-Title"),
                    conn.getHeaderField("Content-Disposition")
                )
                val bodyTitle = parseBodyProfileTitle(body)
                val fallbackHostTitle = runCatching {
                    URL(normalizedUrl).host.removePrefix("www.")
                }.getOrNull()

                val resolvedTitle = headerTitle?.takeIf { it.isNotBlank() }
                    ?: bodyTitle?.takeIf { it.isNotBlank() }
                    ?: fallbackHostTitle

                SubscriptionFetchResult(
                    nodes = parsedNodes,
                    suggestedName = resolvedTitle,
                    uploadBytes = userInfo["upload"],
                    downloadBytes = userInfo["download"],
                    totalBytes = userInfo["total"],
                    expireEpochSec = userInfo["expire"]
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            SubscriptionFetchResult(
                nodes = emptyList(),
                error = err.localizedMessage ?: "Сбой загрузки подписки"
            )
        }
    }

    private fun parseUserInfo(header: String?): Map<String, Long> {
        if (header.isNullOrBlank()) return emptyMap()
        return header.split(";")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else {
                    val key = part.substring(0, idx).trim().lowercase()
                    val value = part.substring(idx + 1).trim().toLongOrNull()
                    if (value != null) key to value else null
                }
            }
            .toMap()
    }

    private fun parseTitleHeader(profileTitle: String?, contentDisposition: String?): String? {
        if (!profileTitle.isNullOrBlank()) {
            val clean = profileTitle.trim()
            if (clean.startsWith("base64:", ignoreCase = true)) {
                val decoded = decodeBase64(clean.removePrefix("base64:").trim())
                if (!decoded.isNullOrBlank()) return decoded.trim()
            }
            return runCatching { URLDecoder.decode(clean, StandardCharsets.UTF_8.name()) }
                .getOrDefault(clean)
                .trim()
        }
        if (!contentDisposition.isNullOrBlank()) {
            val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            val filename = match?.groupValues?.getOrNull(1)?.trim()
            if (!filename.isNullOrBlank()) {
                return runCatching { URLDecoder.decode(filename, StandardCharsets.UTF_8.name()) }
                    .getOrDefault(filename)
                    .substringBeforeLast(".")
                    .trim()
            }
        }
        return null
    }

    private fun parseBodyProfileTitle(rawBody: String): String? {
        val text = if (rawBody.contains("://")) rawBody else decodeBase64(rawBody) ?: rawBody
        text.lineSequence().take(12).forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("#profile-title:", ignoreCase = true) ||
                line.startsWith("//profile-title:", ignoreCase = true)
            ) {
                val value = line.substringAfter(":").trim()
                if (value.startsWith("base64:", ignoreCase = true)) {
                    val decoded = decodeBase64(value.removePrefix("base64:").trim())
                    if (!decoded.isNullOrBlank()) return decoded.trim()
                }
                if (value.isNotBlank()) return value
            }
        }
        return null
    }

    private fun decodeBase64(raw: String): String? {
        val cleaned = raw.trim().replace('-', '+').replace('_', '/')
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            String(Base64.decode(padded, Base64.DEFAULT), StandardCharsets.UTF_8)
        }.getOrNull()
    }
}
