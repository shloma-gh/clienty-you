package app.clienty.vpn.service

import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.DnsMode
import app.clienty.vpn.data.model.Ipv6Mode
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.data.model.ProtocolType
import app.clienty.vpn.data.model.RoutingMode
import app.clienty.vpn.data.model.RuleAction
import app.clienty.vpn.data.model.RuleMatchType
import app.clienty.vpn.data.model.SecurityLayer
import app.clienty.vpn.data.model.TransportType
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.model.VpnNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Compiles VpnNode + ClientySettings into an Xray-core JSON configuration
 * consumed by libv2ray.aar (CoreController.startLoop).
 */
object CoreConfigCompiler {
    private val prettyJson = Json { prettyPrint = true }

    fun isSupportedByXrayCore(protocol: ProtocolType): Boolean = when (protocol) {
        ProtocolType.VLESS,
        ProtocolType.XHTTP,
        ProtocolType.MKCP,
        ProtocolType.VMESS,
        ProtocolType.TROJAN,
        ProtocolType.SHADOWSOCKS,
        ProtocolType.SS2022,
        ProtocolType.HYSTERIA2,
        ProtocolType.HY2_SALAMANDER,
        ProtocolType.WIREGUARD,
        ProtocolType.WARP,
        ProtocolType.MASQUE,
        ProtocolType.SOCKS5,
        ProtocolType.HTTP -> true
        ProtocolType.TUIC,
        ProtocolType.AMNEZIAWG,
        ProtocolType.OPENVPN,
        ProtocolType.SSH -> false
    }

    fun compile(node: VpnNode, settings: ClientySettings): String {
        val root = buildJsonObject {
            putJsonObject("log") {
                put(
                    "loglevel",
                    when (settings.logLevel) {
                        LogLevel.DEBUG -> "debug"
                        LogLevel.WARN -> "warning"
                        LogLevel.INFO -> "info"
                    }
                )
            }
            putJsonObject("stats") {}
            putJsonObject("policy") {
                putJsonObject("levels") {
                    putJsonObject("0") {
                        put("statsUserUplink", true)
                        put("statsUserDownlink", true)
                    }
                }
                putJsonObject("system") {
                    put("statsOutboundUplink", true)
                    put("statsOutboundDownlink", true)
                }
            }
            put("dns", buildDnsBlock(settings))
            putJsonArray("inbounds") {
                if (settings.tunnelMode == TunnelMode.TUN) {
                    add(buildTunInbound(node, settings))
                }
                add(buildSocksInbound(settings))
                add(buildHttpInbound(settings))
            }
            putJsonArray("outbounds") {
                add(buildProxyOutbound(node, settings))
                add(buildJsonObject {
                    put("tag", "direct")
                    put("protocol", "freedom")
                    putJsonObject("settings") {
                        put("domainStrategy", "UseIP")
                    }
                })
                add(buildJsonObject {
                    put("tag", "block")
                    put("protocol", "blackhole")
                })
                add(buildJsonObject {
                    put("tag", "dns-out")
                    put("protocol", "dns")
                })
            }
            put("routing", buildRoutingBlock(node, settings))
        }
        return prettyJson.encodeToString(JsonObject.serializer(), root)
    }

    private fun buildDnsBlock(settings: ClientySettings): JsonObject = buildJsonObject {
        putJsonObject("hosts") {
            put("dns.quad9.net", "9.9.9.9")
            put("cloudflare-dns.com", "1.1.1.1")
            put("dns.adguard-dns.com", "94.140.14.14")
            put("dns.google", "8.8.8.8")
        }
        putJsonArray("servers") {
            add(JsonPrimitive(formatXrayDns(settings.primaryDns, settings.dnsMode)))
            val fallback = settings.fallbackDns.trim().ifBlank { "1.1.1.1" }
            add(JsonPrimitive(fallback))
        }
        put(
            "queryStrategy",
            when (settings.ipv6Mode) {
                Ipv6Mode.DISABLED, Ipv6Mode.PREFER_V4 -> "UseIPv4"
                Ipv6Mode.DUAL_STACK -> "UseIP"
                Ipv6Mode.ONLY_V6 -> "UseIPv6"
            }
        )
    }

    private fun buildTunInbound(node: VpnNode, settings: ClientySettings): JsonObject = buildJsonObject {
        put("tag", "tun-in")
        put("protocol", "tun")
        putJsonObject("settings") {
            put("name", "tun0")
            put("mtu", (node.mtuOverride ?: settings.mtu).coerceIn(1200, 1500))
            put("userLevel", 0)
        }
        putJsonObject("sniffing") {
            put("enabled", settings.sniffingEnabled)
            putJsonArray("destOverride") {
                add(JsonPrimitive("http"))
                add(JsonPrimitive("tls"))
                add(JsonPrimitive("quic"))
            }
        }
    }

    private fun buildSocksInbound(settings: ClientySettings): JsonObject = buildJsonObject {
        put("tag", "socks-in")
        put("listen", "127.0.0.1")
        put("port", settings.localSocksPort)
        put("protocol", "socks")
        putJsonObject("settings") {
            put("auth", "noauth")
            put("udp", true)
            put("userLevel", 0)
        }
        putJsonObject("sniffing") {
            put("enabled", settings.sniffingEnabled)
            putJsonArray("destOverride") {
                add(JsonPrimitive("http"))
                add(JsonPrimitive("tls"))
                add(JsonPrimitive("quic"))
            }
        }
    }

    private fun buildHttpInbound(settings: ClientySettings): JsonObject = buildJsonObject {
        put("tag", "http-in")
        put("listen", "127.0.0.1")
        put("port", settings.localHttpPort)
        put("protocol", "http")
        putJsonObject("settings") {
            put("userLevel", 0)
        }
    }

    private fun buildProxyOutbound(node: VpnNode, settings: ClientySettings): JsonObject = buildJsonObject {
        put("tag", "proxy")

        when (node.protocol) {
            ProtocolType.VLESS, ProtocolType.XHTTP, ProtocolType.MKCP -> {
                put("protocol", "vless")
                putJsonObject("settings") {
                    putJsonArray("vnext") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            putJsonArray("users") {
                                add(buildJsonObject {
                                    put("id", node.credential)
                                    put("encryption", "none")
                                    if (node.flow.isNotBlank() && node.protocol == ProtocolType.VLESS) {
                                        put("flow", node.flow)
                                    }
                                    put("level", 0)
                                })
                            }
                        })
                    }
                }
            }
            ProtocolType.VMESS -> {
                put("protocol", "vmess")
                putJsonObject("settings") {
                    putJsonArray("vnext") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            putJsonArray("users") {
                                add(buildJsonObject {
                                    put("id", node.credential)
                                    put("security", node.cipher.ifBlank { "auto" })
                                    put("level", 0)
                                })
                            }
                        })
                    }
                }
            }
            ProtocolType.TROJAN -> {
                put("protocol", "trojan")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            put("password", node.credential)
                            put("level", 0)
                        })
                    }
                }
            }
            ProtocolType.SHADOWSOCKS, ProtocolType.SS2022 -> {
                put("protocol", "shadowsocks")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            val defaultMethod = if (node.protocol == ProtocolType.SS2022) {
                                "2022-blake3-aes-128-gcm"
                            } else {
                                "aes-256-gcm"
                            }
                            put("method", node.cipher.ifBlank { defaultMethod })
                            put("password", node.credential)
                            put("level", 0)
                        })
                    }
                }
            }
            ProtocolType.HYSTERIA2, ProtocolType.HY2_SALAMANDER -> {
                put("protocol", "hysteria")
                putJsonObject("settings") {
                    put("version", 2)
                    put("address", node.host)
                    put("port", node.port)
                }
            }
            ProtocolType.WIREGUARD, ProtocolType.WARP -> {
                put("protocol", "wireguard")
                putJsonObject("settings") {
                    put("secretKey", node.credential)
                    putJsonArray("address") {
                        add(JsonPrimitive("172.16.0.2/32"))
                    }
                    val reservedBytes = parseReservedBytes(node.shortId)
                    if (reservedBytes.isNotEmpty() || node.protocol == ProtocolType.WARP) {
                        putJsonArray("reserved") {
                            val list = if (reservedBytes.size == 3) reservedBytes else listOf(0, 0, 0)
                            list.forEach { add(JsonPrimitive(it)) }
                        }
                    }
                    putJsonArray("peers") {
                        add(buildJsonObject {
                            put("publicKey", node.publicKey)
                            if (node.presharedKey.isNotBlank()) put("preSharedKey", node.presharedKey)
                            put("endpoint", "${node.host}:${node.port}")
                            putJsonArray("allowedIPs") {
                                node.allowedIps.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .forEach { add(JsonPrimitive(it)) }
                            }
                            if (node.keepaliveSec > 0) put("keepAlive", node.keepaliveSec)
                        })
                    }
                    put("mtu", node.mtuOverride ?: if (node.protocol == ProtocolType.WARP) 1280 else settings.mtu)
                }
            }
            ProtocolType.MASQUE -> {
                put("protocol", "masque")
                putJsonObject("settings") {
                    put("address", node.host)
                    put("port", node.port)
                }
            }
            ProtocolType.SOCKS5 -> {
                put("protocol", "socks")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            if (node.username.isNotBlank() || node.credential.isNotBlank()) {
                                putJsonArray("users") {
                                    add(buildJsonObject {
                                        put("user", node.username)
                                        put("pass", node.credential)
                                    })
                                }
                            }
                        })
                    }
                }
            }
            ProtocolType.HTTP -> {
                put("protocol", "http")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", node.host)
                            put("port", node.port)
                            if (node.username.isNotBlank() || node.credential.isNotBlank()) {
                                putJsonArray("users") {
                                    add(buildJsonObject {
                                        put("user", node.username)
                                        put("pass", node.credential)
                                    })
                                }
                            }
                        })
                    }
                }
            }
            else -> {
                put("protocol", node.protocol.scheme)
            }
        }

        if (node.protocol != ProtocolType.WIREGUARD && node.protocol != ProtocolType.WARP) {
            put("streamSettings", buildStreamSettings(node, settings))
        }

        if (settings.muxEnabled && node.protocol in listOf(
                ProtocolType.VLESS, ProtocolType.VMESS, ProtocolType.TROJAN, ProtocolType.SHADOWSOCKS, ProtocolType.SS2022
            ) && node.flow.isBlank()
        ) {
            putJsonObject("mux") {
                put("enabled", true)
                put("concurrency", settings.muxMaxStreams.coerceIn(1, 32))
            }
        }
    }

    private fun buildStreamSettings(node: VpnNode, settings: ClientySettings): JsonObject = buildJsonObject {
        val network = when {
            node.protocol == ProtocolType.HYSTERIA2 || node.protocol == ProtocolType.HY2_SALAMANDER -> "hysteria"
            node.protocol == ProtocolType.MASQUE || node.transport == TransportType.MASQUE -> "masque"
            node.protocol == ProtocolType.XHTTP || node.transport == TransportType.SPLIT_HTTP -> "xhttp"
            node.protocol == ProtocolType.MKCP || node.transport == TransportType.KCP -> "kcp"
            node.transport == TransportType.WS -> "ws"
            node.transport == TransportType.GRPC -> "grpc"
            node.transport == TransportType.HTTP_UPGRADE -> "httpupgrade"
            node.transport == TransportType.XDRIVE -> "xdrive"
            else -> "tcp"
        }
        put("network", network)

        val security = when {
            node.protocol == ProtocolType.HYSTERIA2 ||
                node.protocol == ProtocolType.HY2_SALAMANDER ||
                node.protocol == ProtocolType.MASQUE -> "tls"
            node.protocol == ProtocolType.SHADOWSOCKS ||
                node.protocol == ProtocolType.SS2022 ||
                node.protocol == ProtocolType.MKCP ||
                node.protocol == ProtocolType.SOCKS5 ||
                node.protocol == ProtocolType.HTTP -> {
                if (node.security == SecurityLayer.TLS) "tls" else "none"
            }
            node.security == SecurityLayer.REALITY -> "reality"
            node.security == SecurityLayer.NONE -> "none"
            else -> "tls"
        }
        put("security", security)

        if (security == "tls") {
            putJsonObject("tlsSettings") {
                put("serverName", node.sni.ifBlank { node.host })
                put("allowInsecure", false)
                if (node.alpn.isNotBlank()) {
                    putJsonArray("alpn") {
                        node.alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            .forEach { add(JsonPrimitive(it)) }
                    }
                }
                if (node.fingerprint.isNotBlank()) {
                    put("fingerprint", node.fingerprint)
                }
            }
        } else if (security == "reality") {
            putJsonObject("realitySettings") {
                put("serverName", node.sni.ifBlank { node.host })
                put("publicKey", node.publicKey)
                put("shortId", node.shortId)
                put("fingerprint", node.fingerprint.ifBlank { "chrome" })
                put("spiderX", "/")
            }
        }

        when (network) {
            "ws" -> putJsonObject("wsSettings") {
                put("path", node.path.ifBlank { "/" })
                if (node.sni.isNotBlank()) {
                    putJsonObject("headers") {
                        put("Host", node.sni)
                    }
                }
            }
            "grpc" -> putJsonObject("grpcSettings") {
                put("serviceName", node.serviceName.ifBlank { node.path.trimStart('/') })
            }
            "httpupgrade" -> putJsonObject("httpupgradeSettings") {
                put("path", node.path.ifBlank { "/" })
                if (node.sni.isNotBlank()) put("host", node.sni)
            }
            "xhttp" -> putJsonObject("xhttpSettings") {
                put("path", node.path.ifBlank { "/" })
                if (node.sni.isNotBlank()) put("host", node.sni)
                put("mode", "auto")
            }
            "kcp" -> putJsonObject("kcpSettings") {
                put("mtu", 1350)
                put("tti", 50)
                put("uplinkCapacity", 12)
                put("downlinkCapacity", 100)
                put("congestion", false)
                if (node.obfsPassword.isNotBlank()) put("seed", node.obfsPassword)
                putJsonObject("header") {
                    put("type", node.obfsType.ifBlank { "wechat-video" })
                }
            }
            "masque" -> putJsonObject("masqueSettings") {
                put("endpoint", node.path.ifBlank { "https://${node.host}:${node.port}/" })
                if (node.credential.isNotBlank()) put("privateKey", node.credential)
                if (node.publicKey.isNotBlank()) put("publicKey", node.publicKey)
            }
            "hysteria" -> {
                putJsonObject("hysteriaSettings") {
                    put("version", 2)
                    put("auth", node.credential)
                    if (node.upMbps > 0) put("up", "${node.upMbps} mbps")
                    if (node.downMbps > 0) put("down", "${node.downMbps} mbps")
                }
                if ((node.protocol == ProtocolType.HY2_SALAMANDER || node.obfsType.equals("salamander", ignoreCase = true)) &&
                    node.obfsPassword.isNotBlank()
                ) {
                    putJsonObject("finalmask") {
                        putJsonArray("udp") {
                            add(buildJsonObject {
                                put("type", "salamander")
                                putJsonObject("settings") {
                                    put("password", node.obfsPassword)
                                }
                            })
                        }
                    }
                }
            }
        }

        if (settings.tcpFastOpen) {
            putJsonObject("sockopt") {
                put("tcpFastOpen", true)
            }
        }
    }

    private fun buildRoutingBlock(node: VpnNode, settings: ClientySettings): JsonObject = buildJsonObject {
        put("domainStrategy", "IPIfNonMatch")
        putJsonArray("rules") {
            if (settings.interceptDnsPort53 && settings.tunnelMode == TunnelMode.TUN) {
                add(buildJsonObject {
                    put("type", "field")
                    putJsonArray("inboundTag") { add(JsonPrimitive("tun-in")) }
                    put("port", "53")
                    put("outboundTag", "dns-out")
                })
            }

            // Ensure outbound server hostname/IP itself isn't looped
            if (node.host.isNotBlank()) {
                add(buildJsonObject {
                    put("type", "field")
                    if (node.host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) {
                        putJsonArray("ip") { add(JsonPrimitive(node.host)) }
                    } else {
                        putJsonArray("domain") { add(JsonPrimitive("full:${node.host}")) }
                    }
                    put("outboundTag", "direct")
                })
            }

            if (settings.allowLanBypass) {
                add(buildJsonObject {
                    put("type", "field")
                    putJsonArray("ip") { add(JsonPrimitive("geoip:private")) }
                    put("outboundTag", "direct")
                })
            }

            if (settings.adBlockEnabled) {
                add(buildJsonObject {
                    put("type", "field")
                    putJsonArray("domain") { add(JsonPrimitive("geosite:category-ads-all")) }
                    put("outboundTag", "block")
                })
            }

            settings.customRules.filter { it.enabled }.forEach { rule ->
                val outTag = when (rule.action) {
                    RuleAction.PROXY -> "proxy"
                    RuleAction.DIRECT -> "direct"
                    RuleAction.BLOCK -> "block"
                }
                add(buildJsonObject {
                    put("type", "field")
                    when (rule.matchType) {
                        RuleMatchType.DOMAIN_SUFFIX -> {
                            val clean = rule.pattern.trim().trimStart('.')
                            putJsonArray("domain") { add(JsonPrimitive("domain:$clean")) }
                        }
                        RuleMatchType.DOMAIN_EXACT ->
                            putJsonArray("domain") { add(JsonPrimitive("full:${rule.pattern.trim()}")) }
                        RuleMatchType.IP_CIDR ->
                            putJsonArray("ip") { add(JsonPrimitive(rule.pattern.trim())) }
                        RuleMatchType.GEOSITE ->
                            putJsonArray("domain") { add(JsonPrimitive("geosite:${rule.pattern.trim()}")) }
                        RuleMatchType.GEOIP ->
                            putJsonArray("ip") { add(JsonPrimitive("geoip:${rule.pattern.trim()}")) }
                        RuleMatchType.DOMAIN_KEYWORD ->
                            putJsonArray("domain") { add(JsonPrimitive("keyword:${rule.pattern.trim()}")) }
                        RuleMatchType.DOMAIN_REGEX ->
                            putJsonArray("domain") { add(JsonPrimitive("regexp:${rule.pattern.trim()}")) }
                        RuleMatchType.PORT -> {
                            val port = rule.pattern.trim().toIntOrNull()
                            require(port != null && port in 1..65535) { "Некорректный порт" }
                            put("port", port.toString())
                        }
                        RuleMatchType.NETWORK -> {
                            val network = rule.pattern.trim().lowercase()
                            require(network == "tcp" || network == "udp") { "Сеть должна быть tcp или udp" }
                            put("network", network)
                        }
                        RuleMatchType.LIST -> error("Список правил не раскрыт")
                    }
                    put("outboundTag", outTag)
                })
            }

            if (settings.routingMode == RoutingMode.BYPASS_LAN_AND_RU) {
                add(buildJsonObject {
                    put("type", "field")
                    putJsonArray("ip") { add(JsonPrimitive("geoip:ru")) }
                    put("outboundTag", "direct")
                })
            }

            // Final catch-all rule
            add(buildJsonObject {
                put("type", "field")
                put("network", "tcp,udp")
                put(
                    "outboundTag",
                    if (settings.routingMode == RoutingMode.RULE_BASED) "direct" else "proxy"
                )
            })
        }
    }

    private fun parseReservedBytes(raw: String): List<Int> {
        val clean = raw.trim().trimStart('[').trimEnd(']')
        if (clean.isBlank()) return emptyList()
        return clean.split(",", " ").mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 255) }.take(3)
    }

    private fun formatXrayDns(raw: String, mode: DnsMode): String {
        val clean = raw.trim()
        return when (mode) {
            DnsMode.DOH -> {
                val address = clean.substringAfter("://", clean).ifBlank { "dns.quad9.net" }
                "https://" + address + if (address.contains("/")) "" else "/dns-query"
            }
            DnsMode.DOT, DnsMode.DOQ, DnsMode.UDP -> {
                val host = clean.substringAfter("://", clean).substringBefore("/").ifBlank { "1.1.1.1" }
                when (mode) {
                    DnsMode.DOT -> "tls://$host"
                    DnsMode.DOQ -> "quic://$host"
                    else -> host
                }
            }
        }
    }
}
