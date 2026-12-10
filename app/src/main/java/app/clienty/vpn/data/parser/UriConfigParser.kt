package app.clienty.vpn.data.parser

import android.util.Base64
import app.clienty.vpn.data.model.ProtocolType
import app.clienty.vpn.data.model.SecurityLayer
import app.clienty.vpn.data.model.TransportType
import app.clienty.vpn.data.model.VpnNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object UriConfigParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseBatch(rawInput: String): List<VpnNode> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Try WireGuard INI block first if it contains [Interface]
        if (trimmed.contains("[Interface]", ignoreCase = true) &&
            trimmed.contains("[Peer]", ignoreCase = true)
        ) {
            return listOfNotNull(parseWireGuardIni(trimmed))
        }

        val candidates = if (!trimmed.contains("://")) {
            decodeBase64Safe(trimmed)?.lines().orEmpty()
        } else {
            trimmed.lines()
        }

        return candidates.mapNotNull { line ->
            val clean = line.trim()
            if (clean.isEmpty() || clean.startsWith("#")) null else parseSingleUri(clean)
        }
    }

    fun parseSingleUri(uriString: String): VpnNode? {
        val raw = uriString.trim()
        return runCatching {
            when {
                raw.startsWith("vless://", ignoreCase = true) -> parseVlessOrTrojan(raw, ProtocolType.VLESS)
                raw.startsWith("xhttp://", ignoreCase = true) -> parseXhttp(raw)
                raw.startsWith("mkcp://", ignoreCase = true) -> parseMkcp(raw)
                raw.startsWith("trojan://", ignoreCase = true) -> parseVlessOrTrojan(raw, ProtocolType.TROJAN)
                raw.startsWith("vmess://", ignoreCase = true) -> parseVmess(raw)
                raw.startsWith("ss2022://", ignoreCase = true) -> parseShadowsocks(raw, force2022 = true)
                raw.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(raw, force2022 = false)
                raw.startsWith("hy2s://", ignoreCase = true) -> parseHysteria2(raw, forceSalamander = true)
                raw.startsWith("hy2://", ignoreCase = true) ||
                    raw.startsWith("hysteria2://", ignoreCase = true) -> parseHysteria2(raw, forceSalamander = false)
                raw.startsWith("tuic://", ignoreCase = true) -> parseTuic(raw)
                raw.startsWith("warp://", ignoreCase = true) -> parseWgUri(raw, isWarp = true)
                raw.startsWith("wg://", ignoreCase = true) -> parseWgUri(raw, isWarp = false)
                raw.startsWith("masque://", ignoreCase = true) -> parseMasque(raw)
                raw.startsWith("ssh://", ignoreCase = true) -> parseSimpleAuthUri(raw, ProtocolType.SSH)
                raw.startsWith("socks5://", ignoreCase = true) ||
                    raw.startsWith("socks://", ignoreCase = true) -> parseSimpleAuthUri(raw, ProtocolType.SOCKS5)
                raw.startsWith("http://", ignoreCase = true) ||
                    raw.startsWith("https://", ignoreCase = true) -> parseSimpleAuthUri(raw, ProtocolType.HTTP)
                else -> null
            }
        }.getOrNull()
    }

    private fun parseVlessOrTrojan(raw: String, protocol: ProtocolType): VpnNode? {
        val uri = URI(raw)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else protocol.defaultPort
        val params = parseQuery(uri.rawQuery)
        val fragment = decodeUrl(uri.rawFragment).ifBlank { "$host:$port" }

        val transport = when (params["type"]?.lowercase()) {
            "ws" -> TransportType.WS
            "grpc" -> TransportType.GRPC
            "httpupgrade" -> TransportType.HTTP_UPGRADE
            "splithttp", "xhttp" -> TransportType.SPLIT_HTTP
            "quic" -> TransportType.QUIC
            "kcp" -> TransportType.KCP
            else -> TransportType.TCP
        }
        val security = when (params["security"]?.lowercase()) {
            "reality" -> SecurityLayer.REALITY
            "xtls" -> SecurityLayer.XTLS_VISION
            "none" -> SecurityLayer.NONE
            else -> SecurityLayer.TLS
        }

        val effectiveProtocol = if (protocol == ProtocolType.VLESS && transport == TransportType.SPLIT_HTTP) {
            ProtocolType.XHTTP
        } else {
            protocol
        }

        return VpnNode(
            name = fragment,
            countryCode = inferCountryCode(fragment, host),
            city = fragment.substringBefore("·").trim().take(20),
            host = host,
            port = port,
            protocol = effectiveProtocol,
            transport = transport,
            security = security,
            credential = uri.userInfo.orEmpty(),
            sni = params["sni"].orEmpty().ifBlank { host },
            publicKey = params["pbk"].orEmpty(),
            shortId = params["sid"].orEmpty(),
            fingerprint = params["fp"].orEmpty().ifBlank { "chrome" },
            alpn = params["alpn"].orEmpty().ifBlank { "h2,http/1.1" },
            path = params["path"].orEmpty().ifBlank { "/" },
            serviceName = params["serviceName"].orEmpty(),
            flow = params["flow"].orEmpty(),
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseVmess(raw: String): VpnNode? {
        val encoded = raw.removePrefix("vmess://").trim()
        val decoded = decodeBase64Safe(encoded) ?: return null
        val obj = json.parseToJsonElement(decoded) as? JsonObject ?: return null

        val host = obj["add"]?.jsonPrimitive?.content ?: return null
        val port = obj["port"]?.jsonPrimitive?.intOrNull ?: 443
        val ps = obj["ps"]?.jsonPrimitive?.content?.ifBlank { host } ?: host
        val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
        val net = obj["net"]?.jsonPrimitive?.content?.lowercase() ?: "tcp"
        val tls = obj["tls"]?.jsonPrimitive?.content?.lowercase() ?: ""
        val sni = obj["sni"]?.jsonPrimitive?.content.orEmpty()
            .ifBlank { obj["host"]?.jsonPrimitive?.content.orEmpty() }
        val path = obj["path"]?.jsonPrimitive?.content.orEmpty().ifBlank { "/" }

        val transport = when (net) {
            "ws" -> TransportType.WS
            "grpc" -> TransportType.GRPC
            "kcp" -> TransportType.KCP
            "quic" -> TransportType.QUIC
            else -> TransportType.TCP
        }

        return VpnNode(
            name = ps,
            countryCode = inferCountryCode(ps, host),
            city = ps.take(20),
            host = host,
            port = port,
            protocol = ProtocolType.VMESS,
            transport = transport,
            security = if (tls == "tls") SecurityLayer.TLS else SecurityLayer.NONE,
            credential = id,
            sni = sni.ifBlank { host },
            path = path,
            cipher = obj["scy"]?.jsonPrimitive?.content.orEmpty().ifBlank { "auto" },
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseXhttp(raw: String): VpnNode? {
        val normalized = "vless://" + raw.removePrefix("xhttp://")
        return parseVlessOrTrojan(normalized, ProtocolType.VLESS)?.copy(
            protocol = ProtocolType.XHTTP,
            transport = TransportType.SPLIT_HTTP
        )
    }

    private fun parseMkcp(raw: String): VpnNode? {
        val normalized = "vless://" + raw.removePrefix("mkcp://")
        val parsed = parseVlessOrTrojan(normalized, ProtocolType.VLESS) ?: return null
        val params = parseQuery(URI(normalized).rawQuery)
        return parsed.copy(
            protocol = ProtocolType.MKCP,
            transport = TransportType.KCP,
            security = SecurityLayer.NONE,
            obfsType = params["headerType"].orEmpty().ifBlank { "wechat-video" },
            obfsPassword = params["seed"].orEmpty()
        )
    }

    private fun parseMasque(raw: String): VpnNode? {
        val uri = URI(raw)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "MASQUE · $host" }
        return VpnNode(
            name = name,
            countryCode = inferCountryCode(name, host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = ProtocolType.MASQUE,
            transport = TransportType.MASQUE,
            security = SecurityLayer.TLS,
            credential = params["private_key"].orEmpty().ifBlank { uri.userInfo.orEmpty() },
            publicKey = params["public_key"].orEmpty(),
            sni = params["sni"].orEmpty().ifBlank { host },
            path = params["endpoint"].orEmpty().ifBlank { "https://$host:$port/" },
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseShadowsocks(raw: String, force2022: Boolean): VpnNode? {
        val withoutScheme = raw.substringAfter("://")
        val fragment = decodeUrl(withoutScheme.substringAfter("#", "")).ifBlank { "Shadowsocks" }
        val mainPart = withoutScheme.substringBefore("#")

        return if (mainPart.contains("@")) {
            val userPart = mainPart.substringBefore("@")
            val hostPortQuery = mainPart.substringAfter("@")
            val hostPort = hostPortQuery.substringBefore("?")
            val host = hostPort.substringBeforeLast(":")
            val port = hostPort.substringAfterLast(":").toIntOrNull() ?: 8388
            val decodedUser = decodeBase64Safe(userPart) ?: userPart
            val method = decodedUser.substringBefore(":", "aes-256-gcm")
            val password = decodedUser.substringAfter(":", decodedUser)
            val proto = if (force2022 || method.startsWith("2022-", ignoreCase = true)) {
                ProtocolType.SS2022
            } else {
                ProtocolType.SHADOWSOCKS
            }

            VpnNode(
                name = fragment,
                countryCode = inferCountryCode(fragment, host),
                city = host.take(18),
                host = host,
                port = port,
                protocol = proto,
                transport = TransportType.TCP,
                security = SecurityLayer.NONE,
                credential = password,
                cipher = method,
                subscriptionName = "Импорт URI"
            )
        } else {
            val decoded = decodeBase64Safe(mainPart) ?: return null
            val methodPass = decoded.substringBefore("@")
            val hostPort = decoded.substringAfter("@")
            val host = hostPort.substringBeforeLast(":")
            val port = hostPort.substringAfterLast(":").toIntOrNull() ?: 8388
            val method = methodPass.substringBefore(":")
            val proto = if (force2022 || method.startsWith("2022-", ignoreCase = true)) {
                ProtocolType.SS2022
            } else {
                ProtocolType.SHADOWSOCKS
            }
            VpnNode(
                name = fragment,
                countryCode = inferCountryCode(fragment, host),
                city = host.take(18),
                host = host,
                port = port,
                protocol = proto,
                transport = TransportType.TCP,
                security = SecurityLayer.NONE,
                credential = methodPass.substringAfter(":"),
                cipher = method,
                subscriptionName = "Импорт URI"
            )
        }
    }

    private fun parseHysteria2(raw: String, forceSalamander: Boolean): VpnNode? {
        val normalized = raw
            .replaceFirst("hysteria2://", "hy2://", ignoreCase = true)
            .replaceFirst("hy2s://", "hy2://", ignoreCase = true)
        val uri = URI(normalized)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "Hysteria2 · $host" }
        val obfsType = params["obfs"].orEmpty().ifBlank { if (forceSalamander) "salamander" else "" }
        val obfsPwd = params["obfs-password"].orEmpty()
        val proto = if (forceSalamander || obfsType.equals("salamander", ignoreCase = true)) {
            ProtocolType.HY2_SALAMANDER
        } else {
            ProtocolType.HYSTERIA2
        }

        return VpnNode(
            name = name,
            countryCode = inferCountryCode(name, host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = proto,
            transport = TransportType.QUIC,
            security = SecurityLayer.TLS,
            credential = uri.userInfo.orEmpty(),
            sni = params["sni"].orEmpty().ifBlank { host },
            alpn = "h3",
            obfsType = obfsType,
            obfsPassword = obfsPwd,
            upMbps = params["upmbps"]?.toIntOrNull() ?: 50,
            downMbps = params["downmbps"]?.toIntOrNull() ?: 200,
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseTuic(raw: String): VpnNode? {
        val uri = URI(raw)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "TUIC · $host" }
        val userParts = uri.userInfo.orEmpty().split(":", limit = 2)

        return VpnNode(
            name = name,
            countryCode = inferCountryCode(name, host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = ProtocolType.TUIC,
            transport = TransportType.QUIC,
            security = SecurityLayer.TLS,
            username = userParts.getOrElse(0) { "" },
            credential = userParts.getOrElse(1) { "" },
            sni = params["sni"].orEmpty().ifBlank { host },
            alpn = params["alpn"].orEmpty().ifBlank { "h3" },
            congestionControl = params["congestion_control"].orEmpty().ifBlank { "bbr" },
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseWgUri(raw: String, isWarp: Boolean): VpnNode? {
        val normalized = raw.replaceFirst("warp://", "wg://", ignoreCase = true)
        val uri = URI(normalized)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else if (isWarp) 2408 else 51820
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { if (isWarp) "WARP · $host" else "WireGuard · $host" }
        val reserved = params["reserved"].orEmpty()
        val proto = if (isWarp || reserved.isNotBlank()) ProtocolType.WARP else ProtocolType.WIREGUARD

        return VpnNode(
            name = name,
            countryCode = inferCountryCode(name, host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = proto,
            transport = TransportType.UDP,
            security = SecurityLayer.WG_NOISE,
            credential = params["private_key"].orEmpty().ifBlank { uri.userInfo.orEmpty() },
            publicKey = params["public_key"].orEmpty(),
            presharedKey = params["psk"].orEmpty(),
            shortId = reserved,
            allowedIps = params["allowed_ips"].orEmpty().ifBlank { "0.0.0.0/0, ::/0" },
            mtuOverride = params["mtu"]?.toIntOrNull() ?: if (proto == ProtocolType.WARP) 1280 else null,
            awgJunkCount = params["jc"]?.toIntOrNull() ?: 0,
            subscriptionName = "Импорт URI"
        )
    }

    private fun parseWireGuardIni(ini: String): VpnNode? {
        var privateKey = ""
        var publicKey = ""
        var psk = ""
        var endpoint = ""
        var allowedIps = "0.0.0.0/0, ::/0"
        var mtu: Int? = null
        var keepalive = 25
        var jc = 0

        ini.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("[")) return@forEach
            val key = line.substringBefore("=").trim().lowercase()
            val value = line.substringAfter("=", "").trim()
            when (key) {
                "privatekey" -> privateKey = value
                "publickey" -> publicKey = value
                "presharedkey" -> psk = value
                "endpoint" -> endpoint = value
                "allowedips" -> allowedIps = value
                "mtu" -> mtu = value.toIntOrNull()
                "persistentkeepalive" -> keepalive = value.toIntOrNull() ?: 25
                "jc" -> jc = value.toIntOrNull() ?: 0
            }
        }

        if (endpoint.isBlank()) return null
        val host = endpoint.substringBeforeLast(":")
        val port = endpoint.substringAfterLast(":").toIntOrNull() ?: 51820

        return VpnNode(
            name = "WireGuard · $host",
            countryCode = inferCountryCode("", host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = ProtocolType.WIREGUARD,
            transport = TransportType.UDP,
            security = SecurityLayer.WG_NOISE,
            credential = privateKey,
            publicKey = publicKey,
            presharedKey = psk,
            allowedIps = allowedIps,
            mtuOverride = mtu,
            keepaliveSec = keepalive,
            awgJunkCount = jc,
            subscriptionName = "WireGuard INI"
        )
    }

    private fun parseSimpleAuthUri(raw: String, protocol: ProtocolType): VpnNode? {
        val uri = URI(raw)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else protocol.defaultPort
        val name = decodeUrl(uri.rawFragment).ifBlank { "${protocol.shortCode} · $host" }
        val userInfo = uri.userInfo.orEmpty()
        val username = userInfo.substringBefore(":", "")
        val password = userInfo.substringAfter(":", "")

        return VpnNode(
            name = name,
            countryCode = inferCountryCode(name, host),
            city = host.take(18),
            host = host,
            port = port,
            protocol = protocol,
            transport = TransportType.TCP,
            security = if (protocol == ProtocolType.SSH) SecurityLayer.SSH_KEY else SecurityLayer.NONE,
            username = username,
            credential = password,
            subscriptionName = "Импорт URI"
        )
    }

    fun exportToUri(node: VpnNode): String {
        val title = java.net.URLEncoder.encode(node.name, "UTF-8").replace("+", "%20")
        return when (node.protocol) {
            ProtocolType.VLESS, ProtocolType.TROJAN -> {
                val sec = when (node.security) {
                    SecurityLayer.REALITY -> "reality"
                    SecurityLayer.NONE -> "none"
                    else -> "tls"
                }
                val type = when (node.transport) {
                    TransportType.WS -> "ws"
                    TransportType.GRPC -> "grpc"
                    TransportType.HTTP_UPGRADE -> "httpupgrade"
                    TransportType.SPLIT_HTTP -> "splithttp"
                    TransportType.QUIC -> "quic"
                    TransportType.KCP -> "kcp"
                    else -> "tcp"
                }
                val extra = buildList {
                    add("type=$type")
                    add("security=$sec")
                    if (node.sni.isNotBlank()) add("sni=${node.sni}")
                    if (node.publicKey.isNotBlank()) add("pbk=${node.publicKey}")
                    if (node.shortId.isNotBlank()) add("sid=${node.shortId}")
                    if (node.flow.isNotBlank()) add("flow=${node.flow}")
                    if (node.fingerprint.isNotBlank()) add("fp=${node.fingerprint}")
                }.joinToString("&")
                "${node.protocol.scheme}://${node.credential}@${node.host}:${node.port}?$extra#$title"
            }
            ProtocolType.HYSTERIA2 ->
                "hy2://${node.credential}@${node.host}:${node.port}?sni=${node.sni}&upmbps=${node.upMbps}&downmbps=${node.downMbps}#$title"
            ProtocolType.TUIC ->
                "tuic://${node.username}:${node.credential}@${node.host}:${node.port}?sni=${node.sni}&congestion_control=${node.congestionControl}#$title"
            ProtocolType.SHADOWSOCKS -> {
                val creds = Base64.encodeToString(
                    "${node.cipher}:${node.credential}".toByteArray(),
                    Base64.NO_WRAP or Base64.URL_SAFE
                )
                "ss://$creds@${node.host}:${node.port}#$title"
            }
            ProtocolType.WIREGUARD ->
                "wg://${node.host}:${node.port}?public_key=${node.publicKey}&allowed_ips=${node.allowedIps}&jc=${node.awgJunkCount}#$title"
            else ->
                "${node.protocol.scheme}://${node.username}:${node.credential}@${node.host}:${node.port}#$title"
        }
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else decodeUrl(pair.substring(0, idx)) to decodeUrl(pair.substring(idx + 1))
        }.toMap()
    }

    private fun decodeUrl(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
    }

    private fun decodeBase64Safe(raw: String): String? {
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

    private fun inferCountryCode(name: String, host: String): String {
        val text = "$name $host".lowercase()
        return when {
            text.contains(".de") || text.contains("fra") || text.contains("франкфурт") -> "DE"
            text.contains(".nl") || text.contains("ams") || text.contains("амстердам") -> "NL"
            text.contains(".fi") || text.contains("hel") || text.contains("хельсинки") -> "FI"
            text.contains(".pl") || text.contains("waw") || text.contains("варшав") -> "PL"
            text.contains(".ch") || text.contains("zrh") || text.contains("цюрих") -> "CH"
            text.contains(".sg") || text.contains("sgp") || text.contains("сингапур") -> "SG"
            text.contains(".jp") || text.contains("tyo") || text.contains("токио") -> "JP"
            text.contains(".ee") || text.contains("tll") || text.contains("таллин") -> "EE"
            text.contains(".uk") || text.contains("lon") -> "GB"
            text.contains(".us") || text.contains("nyc") -> "US"
            else -> "XX"
        }
    }
}
