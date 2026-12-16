package app.clienty.vpn.service

import android.content.Context
import android.net.Uri
import app.clienty.vpn.data.model.RoutingRule
import app.clienty.vpn.data.model.RuleAction
import app.clienty.vpn.data.model.RuleMatchType
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

object RoutingLists {
    private val prefixes = mapOf(
        "domain" to RuleMatchType.DOMAIN_SUFFIX, "full" to RuleMatchType.DOMAIN_EXACT,
        "keyword" to RuleMatchType.DOMAIN_KEYWORD, "regexp" to RuleMatchType.DOMAIN_REGEX,
        "ip" to RuleMatchType.IP_CIDR, "geoip" to RuleMatchType.GEOIP,
        "geosite" to RuleMatchType.GEOSITE, "port" to RuleMatchType.PORT,
        "network" to RuleMatchType.NETWORK, "list" to RuleMatchType.LIST
    )
    fun parse(input: String, fallback: RuleMatchType, action: RuleAction): RoutingRule {
        val text = input.trim()
        val match = Regex("^([a-zA-Z]+):(.+)$").matchEntire(text)
        val type = match?.groupValues?.get(1)?.lowercase()?.let(prefixes::get) ?: fallback
        var pattern = if (match != null && prefixes.containsKey(match.groupValues[1].lowercase())) match.groupValues[2].trim() else text
        if (type == RuleMatchType.LIST && pattern.startsWith("(") && pattern.endsWith(")"))
            pattern = pattern.substring(1, pattern.length - 1).trim()
        require(pattern.isNotEmpty()) { "Пустое правило" }
        return RoutingRule(matchType = type, pattern = pattern, action = action)
    }
    fun resolve(context: Context, rules: List<RoutingRule>): List<RoutingRule> {
        val result = mutableListOf<RoutingRule>()
        for (rule in rules.filter { it.enabled }) {
            if (rule.matchType != RuleMatchType.LIST) result.add(rule)
            else {
                val source = rule.pattern.trim().removeSurrounding("(", ")")
                val text = read(context, source)
                text.lineSequence().forEachIndexed { index, raw ->
                    var line = raw.trim().trimStart('\uFEFF')
                    if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) return@forEachIndexed
                    require(line.length <= 2048) { "Слишком длинная строка ${index + 1}" }
                    if (line.startsWith("||") && line.endsWith("^")) line = "domain:" + line.substring(2, line.length - 1)
                    val fallback = if (Regex("^[0-9a-fA-F:.]+(/[0-9]+)?$").matches(line)) RuleMatchType.IP_CIDR else RuleMatchType.DOMAIN_SUFFIX
                    val item = parse(line, fallback, rule.action)
                    require(item.matchType != RuleMatchType.LIST) { "Вложенный list: в строке ${index + 1}" }
                    result.add(item)
                    require(result.size <= 50000) { "Слишком много правил" }
                }
            }
        }
        return result
    }
    private fun bounded(stream: InputStream): String = stream.use {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            require(output.size() + n <= 4 * 1024 * 1024) { "Список больше 4 МБ" }
            output.write(buffer, 0, n)
        }
        output.toString("UTF-8")
    }
    private fun read(context: Context, source: String): String {
        if (source.startsWith("content://"))
            return bounded(context.contentResolver.openInputStream(Uri.parse(source)) ?: error("Файл недоступен"))
        if (!source.contains("://")) return bounded(java.io.File(source).inputStream())
        var url = URL(source)
        if (url.host.equals("github.com", true)) {
            val parts = url.path.trim('/').split('/')
            if (parts.size >= 5 && parts[2] == "blob")
                url = URL("https://raw.githubusercontent.com/" + (parts.take(2) + parts.drop(3)).joinToString("/"))
        }
        repeat(5) {
            require(url.protocol == "https") { "Для списка нужен HTTPS" }
            val connection = url.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    url = URL(url, connection.getHeaderField("Location") ?: error("Пустой редирект"))
                } else {
                    require(code in 200..299) { "Ошибка загрузки списка: HTTP $code" }
                    return bounded(connection.inputStream)
                }
            } finally { connection.disconnect() }
        }
        error("Слишком много редиректов")
    }
}
