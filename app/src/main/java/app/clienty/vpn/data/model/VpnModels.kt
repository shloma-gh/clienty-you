package app.clienty.vpn.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ProtocolType(
    val label: String,
    val shortCode: String,
    val defaultPort: Int,
    val scheme: String
) {
    VLESS("VLESS", "VLESS", 443, "vless"),
    VMESS("VMess", "VMESS", 443, "vmess"),
    TROJAN("Trojan", "TRJN", 443, "trojan"),
    SHADOWSOCKS("Shadowsocks", "SS", 8388, "ss"),
    SS2022("Shadowsocks 2022", "SS22", 8388, "ss2022"),
    XHTTP("VLESS XHTTP (Stealth)", "XHTTP", 443, "xhttp"),
    HYSTERIA2("Hysteria 2", "HY2", 443, "hy2"),
    HY2_SALAMANDER("Hysteria 2 + Salamander", "HY2S", 443, "hy2s"),
    WIREGUARD("WireGuard", "WG", 51820, "wg"),
    AMNEZIAWG("AmneziaWG", "AWG", 51820, "awg"),
    WARP("Cloudflare WARP", "WARP", 2408, "warp"),
    MASQUE("MASQUE (HTTP/3)", "MASQ", 443, "masque"),
    MKCP("mKCP Stealth", "mKCP", 443, "mkcp"),
    TUIC("TUIC v5", "TUIC", 443, "tuic"),
    OPENVPN("OpenVPN", "OVPN", 1194, "ovpn"),
    SSH("SSH Tunnel", "SSH", 22, "ssh"),
    SOCKS5("SOCKS5", "S5", 1080, "socks5"),
    HTTP("HTTP(S) Proxy", "HTTP", 8080, "http")
}

@Serializable
enum class TransportType(val label: String) {
    TCP("TCP"),
    WS("WebSocket"),
    GRPC("gRPC"),
    HTTP_UPGRADE("HTTPUpgrade"),
    SPLIT_HTTP("SplitHTTP (XHTTP)"),
    MASQUE("MASQUE (H3)"),
    XDRIVE("XDrive (Cloud)"),
    QUIC("QUIC"),
    KCP("mKCP"),
    UDP("UDP")
}

@Serializable
enum class SecurityLayer(val label: String) {
    NONE("None"),
    TLS("TLS"),
    REALITY("XTLS-Reality"),
    XTLS_VISION("XTLS-Vision"),
    WG_NOISE("Noise_IK + AWG"),
    SSH_KEY("Ed25519 / Password")
}

@Serializable
enum class TunnelMode(val label: String, val summary: String) {
    TUN("Системный TUN", "Перехват всего трафика через Android VpnService"),
    LOCAL_PROXY("Локальный прокси", "Только локальные SOCKS5 и HTTP без захвата TUN")
}

@Serializable
enum class Ipv6Mode(val label: String) {
    DISABLED("Отключен"),
    PREFER_V4("Предпочитать IPv4"),
    DUAL_STACK("Dual-Stack (IPv4 + IPv6)"),
    ONLY_V6("Только IPv6")
}

@Serializable
enum class DnsMode(val label: String) {
    DOH("DoH (DNS-over-HTTPS)"),
    DOT("DoT (DNS-over-TLS)"),
    DOQ("DoQ (DNS-over-QUIC)"),
    UDP("UDP / Обычный")
}

@Serializable
enum class RoutingMode(val label: String, val description: String) {
    GLOBAL("Весь трафик в туннель", "Все внешние запросы направляются через выбранный узел"),
    BYPASS_LAN_AND_RU("Обход локальных и RU-сетей", "Прямой доступ к локальным подсетям и российским/СНГ префиксам"),
    BYPASS_PRIVATE_ONLY("Обход только LAN", "RFC 1918 и локальные диапазоны идут напрямую"),
    RULE_BASED("По пользовательским правилам", "Маршрутизация строго по таблице доменов и CIDR")
}

@Serializable
enum class AppSplitMode(val label: String) {
    DISABLED("Выключено (все приложения)"),
    EXCLUDE_SELECTED("Исключить выбранные (обход VPN)"),
    INCLUDE_ONLY_SELECTED("Туннелировать только выбранные")
}

@Serializable
enum class RuleAction(val label: String) {
    PROXY("PROXY"),
    DIRECT("DIRECT"),
    BLOCK("BLOCK")
}

@Serializable
enum class RuleMatchType(val label: String) {
    DOMAIN_SUFFIX("Домен (suffix)"),
    DOMAIN_EXACT("Точный домен"),
    IP_CIDR("Подсеть CIDR"),
    GEOSITE("GeoSite тег"),
    GEOIP("GeoIP тег"),
    DOMAIN_KEYWORD("Ключевое слово"),
    DOMAIN_REGEX("Регулярное выражение"),
    PORT("Порт"),
    NETWORK("TCP / UDP"),
    LIST("TXT / HTTPS список")
}

@Serializable
enum class ThemeMode(val label: String) {
    PAPER("Бумажная (#F8F7F4)"),
    GRAPHITE("Графитовая (#141413)"),
    SYSTEM("Системная")
}

@Serializable
enum class AccentChoice(val label: String) {
    TERRACOTTA("Терракотовый"),
    FOREST("Лесной зеленый"),
    COBALT("Кобальтовый")
}

@Serializable
enum class SpeedUnit(val label: String) {
    MBPS("Мбит/с"),
    MB_PER_SEC("МБ/с")
}

@Serializable
enum class LogLevel(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    DEBUG("DEBUG")
}

@Serializable
data class RoutingRule(
    val id: String = UUID.randomUUID().toString(),
    val matchType: RuleMatchType,
    val pattern: String,
    val action: RuleAction,
    val enabled: Boolean = true,
    val note: String = ""
)

@Serializable
data class VpnNode(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val countryCode: String,
    val city: String,
    val host: String,
    val port: Int,
    val protocol: ProtocolType,
    val transport: TransportType = TransportType.TCP,
    val security: SecurityLayer = SecurityLayer.TLS,
    val credential: String = "",
    val username: String = "",
    val sni: String = "",
    val publicKey: String = "",
    val shortId: String = "",
    val fingerprint: String = "chrome",
    val alpn: String = "h2,http/1.1",
    val path: String = "/",
    val serviceName: String = "",
    val flow: String = "",
    val congestionControl: String = "bbr",
    val upMbps: Int = 50,
    val downMbps: Int = 200,
    val obfsType: String = "",
    val obfsPassword: String = "",
    val cipher: String = "2022-blake3-aes-128-gcm",
    val allowedIps: String = "0.0.0.0/0, ::/0",
    val presharedKey: String = "",
    val keepaliveSec: Int = 25,
    val awgJunkCount: Int = 0,
    val wireGuardConfig: String = "",
    val mtuOverride: Int? = null,
    val subscriptionName: String = "Локальный профиль",
    val subscriptionId: String? = null,
    val lastLatencyMs: Int? = null,
    val isPinned: Boolean = false
)

@Serializable
data class VpnSubscription(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val lastUpdatedEpochMs: Long = 0L,
    val nodeCount: Int = 0,
    val uploadBytes: Long? = null,
    val downloadBytes: Long? = null,
    val totalBytes: Long? = null,
    val expireEpochSec: Long? = null,
    val lastError: String? = null
)

@Serializable
data class ClientySettings(
    val autoConnectOnBoot: Boolean = false,
    val reconnectOnNetworkChange: Boolean = true,
    val keepCpuAwake: Boolean = true,
    val tunnelMode: TunnelMode = TunnelMode.TUN,
    val strictKillSwitch: Boolean = false,
    val allowLanBypass: Boolean = true,
    val localSocksPort: Int = 10808,
    val localHttpPort: Int = 10809,
    val showTrafficInNotification: Boolean = true,

    val mtu: Int = 1400,
    val ipv6Mode: Ipv6Mode = Ipv6Mode.PREFER_V4,
    val tlsFragmentEnabled: Boolean = false,
    val tlsFragmentLength: String = "10-30",
    val tlsFragmentInterval: String = "10-20",
    val muxEnabled: Boolean = false,
    val muxProtocol: String = "h2mux",
    val muxMaxStreams: Int = 8,
    val muxPadding: Boolean = true,
    val tcpFastOpen: Boolean = true,
    val sniffingEnabled: Boolean = true,
    val fakeDnsEnabled: Boolean = false,

    val dnsMode: DnsMode = DnsMode.DOH,
    val primaryDns: String = "https://dns.quad9.net/dns-query",
    val fallbackDns: String = "1.1.1.1",
    val interceptDnsPort53: Boolean = true,
    val adBlockEnabled: Boolean = false,
    val trackerBlockEnabled: Boolean = true,

    val routingMode: RoutingMode = RoutingMode.BYPASS_LAN_AND_RU,
    val appSplitMode: AppSplitMode = AppSplitMode.DISABLED,
    val splitAppPackages: Set<String> = emptySet(),
    val bypassSystemPush: Boolean = true,
    val customRules: List<RoutingRule> = defaultRoutingRules(),

    val autoUpdateSubscriptions: Boolean = true,
    val subscriptionIntervalHours: Int = 6,
    val autoCheckAppUpdates: Boolean = true,
    val batteryPromptShown: Boolean = false,
    val useDynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentChoice: AccentChoice = AccentChoice.TERRACOTTA,
    val speedUnit: SpeedUnit = SpeedUnit.MBPS,
    val compactNodeList: Boolean = false,
    val logLevel: LogLevel = LogLevel.INFO
)

enum class ConnectionState(val label: String) {
    DISCONNECTED("ОТКЛЮЧЕНО"),
    CONNECTING("ПОДКЛЮЧЕНИЕ"),
    CONNECTED("АКТИВЕН"),
    DISCONNECTING("ОСТАНОВКА"),
    ERROR("ОШИБКА")
}

data class TunnelTelemetry(
    val state: ConnectionState = ConnectionState.DISCONNECTED,
    val activeNodeId: String? = null,
    val activeNodeLabel: String = "Нет выбранного узла",
    val activeProtocolLabel: String = "—",
    val connectedSinceEpochMs: Long = 0L,
    val rxBytesTotal: Long = 0L,
    val txBytesTotal: Long = 0L,
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L,
    val currentPingMs: Int? = null,
    val tunAddress: String = "172.19.0.1/30",
    val effectiveDns: String = "—",
    val lastError: String? = null
)

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String
)

fun defaultRoutingRules(): List<RoutingRule> = listOf(
    RoutingRule(
        id = "rule-lan-1",
        matchType = RuleMatchType.IP_CIDR,
        pattern = "192.168.0.0/16",
        action = RuleAction.DIRECT,
        note = "Локальная сеть"
    ),
    RoutingRule(
        id = "rule-lan-2",
        matchType = RuleMatchType.IP_CIDR,
        pattern = "10.0.0.0/8",
        action = RuleAction.DIRECT,
        note = "Корпоративный диапазон RFC1918"
    ),
    RoutingRule(
        id = "rule-ru-tld",
        matchType = RuleMatchType.DOMAIN_SUFFIX,
        pattern = ".ru",
        action = RuleAction.DIRECT,
        note = "Российские домены напрямую"
    ),
    RoutingRule(
        id = "rule-ads",
        matchType = RuleMatchType.GEOSITE,
        pattern = "category-ads-all",
        action = RuleAction.BLOCK,
        enabled = false,
        note = "Фильтрация рекламных сетей"
    )
)

fun defaultSeedNodes(): List<VpnNode> = emptyList()
