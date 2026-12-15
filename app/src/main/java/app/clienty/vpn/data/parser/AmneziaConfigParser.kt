package app.clienty.vpn.data.parser

import java.util.Base64
import app.clienty.vpn.data.model.*
import kotlinx.serialization.json.*
import org.amnezia.awg.config.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.InflaterInputStream

/** Imports native WG/AWG profiles and qCompress JSON bundles exported by Amnezia. */
object AmneziaConfigParser {
    private const val MAX_BYTES = 2 * 1024 * 1024
    private val awgKeys = Regex("(?im)^\\s*(Jc|Jmin|Jmax|S[1-4]|H[1-4]|I[1-5]|HeaderProtectionKey|ContentPaddingAddition|RandomTrailers|DisableCookies|RekeyAfterTime|RekeyAttemptTime|RekeyTimeout|KeepaliveTimeout|RejectAfterTime|MaxHandshakeAttempts)\\s*=")

    fun parse(raw: String): List<VpnNode> = runCatching { extract(raw.trim(), 0) }.getOrDefault(emptyList())

    private fun extract(raw: String, depth: Int): List<VpnNode> {
        require(depth < 24 && raw.length <= MAX_BYTES) { "Слишком большой или вложенный конфиг Amnezia" }
        if (raw.startsWith("vpn://", true)) {
            val packed = Base64.getUrlDecoder().decode(raw.substring(6).filterNot { it.isWhitespace() }.replace('+', '-').replace('/', '_'))
            if (packed.firstOrNull() == '{'.code.toByte()) return extract(packed.toString(Charsets.UTF_8), depth + 1)
            require(packed.size > 6 && packed.size <= MAX_BYTES)
            val declared = java.nio.ByteBuffer.wrap(packed, 0, 4).int
            require(declared in 1..MAX_BYTES)
            val out = ByteArrayOutputStream()
            InflaterInputStream(ByteArrayInputStream(packed, 4, packed.size - 4)).use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    require(out.size() + n <= MAX_BYTES)
                    out.write(buf, 0, n)
                }
            }
            require(out.size() == declared)
            return extract(out.toString("UTF-8"), depth + 1)
        }
        if (raw.startsWith("{") || raw.startsWith("[{") || raw.startsWith("[\n{")) {
            return walk(Json.parseToJsonElement(raw), depth + 1).distinctBy { it.wireGuardConfig }
        }
        if (raw.contains("[Interface]", true) && raw.contains("[Peer]", true)) {
            // The upstream parser rejects unknown keys, including shell hooks; nothing is executed.
            val config = Config.parse(raw.byteInputStream())
            require(config.getInterface().addresses.isNotEmpty() && config.peers.isNotEmpty())
            val peer = config.peers.first { it.endpoint.isPresent }
            val endpoint = peer.endpoint.orElseThrow { IllegalArgumentException("Нет Endpoint") }
            val host = endpoint.host.removeSurrounding("[", "]")
            val awg = awgKeys.containsMatchIn(raw)
            return listOf(VpnNode(
                name = "${if (awg) "AmneziaWG" else "WireGuard"} · $host",
                countryCode = "XX", city = host, host = host, port = endpoint.port,
                protocol = if (awg) ProtocolType.AMNEZIAWG else ProtocolType.WIREGUARD,
                transport = TransportType.UDP, security = SecurityLayer.WG_NOISE,
                credential = config.getInterface().keyPair.privateKey.toBase64(),
                publicKey = peer.publicKey.toBase64(),
                allowedIps = peer.allowedIps.joinToString(", "),
                mtuOverride = config.getInterface().mtu.orElse(null),
                wireGuardConfig = config.toAwgQuickString(), subscriptionName = "Amnezia / WireGuard"
            ))
        }
        if (raw.length > 12 && raw.all { it.isLetterOrDigit() || it in "_+/=\r\n-" })
            return extract("vpn://$raw", depth + 1)
        return emptyList()
    }

    private fun walk(value: JsonElement, depth: Int): List<VpnNode> {
        require(depth < 24)
        return when (value) {
            is JsonObject -> value.values.flatMap { walk(it, depth + 1) }
            is JsonArray -> value.flatMap { walk(it, depth + 1) }
            is JsonPrimitive -> if (value.isString) {
                val s = value.content.trim()
                if (s.startsWith("vpn://", true) || s.startsWith("{") || s.contains("[Interface]", true)) extract(s, depth + 1)
                else emptyList()
            } else emptyList()
        }
    }
}
