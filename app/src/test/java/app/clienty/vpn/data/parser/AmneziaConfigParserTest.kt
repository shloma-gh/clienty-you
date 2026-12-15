package app.clienty.vpn.data.parser

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Base64
import java.util.zip.DeflaterOutputStream

class AmneziaConfigParserTest {
    private val key = Base64.getEncoder().encodeToString(ByteArray(32) { 1 })
    private val profile = """
        [Interface]
        PrivateKey = $key
        Address = 10.8.0.2/32, fd00::2/128
        DNS = 1.1.1.1
        Jc = 4
        Jmin = 40
        Jmax = 80
        S1 = 15
        S2 = 20
        S3 = 12
        S4 = 12
        H1 = 100-110
        H2 = 200-210
        H3 = 300-310
        H4 = 400-410
        I1 = <b 0xaabb><r 20>
        HeaderProtectionKey = $key
        ContentPaddingAddition = 10-20
        RandomTrailers = on
        DisableCookies = off
        [Peer]
        PublicKey = $key
        Endpoint = [2001:db8::1]:51820
        AllowedIPs = 0.0.0.0/0, ::/0
        PersistentKeepalive = 25
    """.trimIndent()

    private fun bundle(text: String): String {
        val bytes = text.toByteArray()
        val out = ByteArrayOutputStream()
        out.write(ByteBuffer.allocate(4).putInt(bytes.size).array())
        DeflaterOutputStream(out).use { it.write(bytes) }
        return "vpn://" + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    @Test fun preservesAllAwgParametersAndIpv6() {
        val node = AmneziaConfigParser.parse(profile).single()
        assertEquals("2001:db8::1", node.host)
        assertEquals(51820, node.port)
        assertTrue(node.wireGuardConfig.contains("H1 = 100-110"))
        assertTrue(node.wireGuardConfig.contains("I1 = <b 0xaabb><r 20>"))
        assertTrue(node.wireGuardConfig.contains("HeaderProtectionKey = $key"))
        val reparsed = AmneziaConfigParser.parse(node.wireGuardConfig).single()
        assertEquals(node.wireGuardConfig, reparsed.wireGuardConfig)
    }

    @Test fun importsRealAmneziaNestedLastConfigEnvelope() {
        val inner = buildJsonObject { put("config", profile) }.toString()
        val envelope = buildJsonObject {
            put("containers", buildJsonArray { add(buildJsonObject {
                put("awg", buildJsonObject { put("last_config", inner) })
            }) })
        }.toString()
        assertEquals(1, AmneziaConfigParser.parse(bundle(envelope)).size)
        assertEquals(1, AmneziaConfigParser.parse(bundle(envelope).removePrefix("vpn://")).size)
    }

    @Test fun rejectsHooksUnknownFieldsAndTruncatedCompressedPayload() {
        assertTrue(AmneziaConfigParser.parse(profile.replace("DNS = 1.1.1.1", "PostUp = arbitrary-command")).isEmpty())
        assertTrue(AmneziaConfigParser.parse(profile.replace("Jc = 4", "UnknownObfuscation = 4")).isEmpty())
        assertTrue(AmneziaConfigParser.parse(bundle("{\"config\":\"invalid\"}").dropLast(10)).isEmpty())
    }

    @Test fun importsNamedLinksAndContainersInMixedSubscriptions() {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(profile.toByteArray())
        assertEquals(1, UriConfigParser.parseBatch("vpn://$encoded").size)
        val mixed = "awg://$encoded#Germany%20One\n" +
            "vless://11111111-1111-1111-1111-111111111111@example.com:443#Other\n" +
            "amneziawg://$encoded#France"
        val nodes = UriConfigParser.parseBatch(mixed)
        assertEquals(3, nodes.size)
        assertEquals("Germany One", nodes.first().name)
        assertEquals("France", nodes.last().name)
        val container = buildJsonObject {
            put("type", "amneziawg")
            put("servers", buildJsonArray {
                add(buildJsonObject { put("name", "Germany"); put("config", encoded) })
                add(buildJsonObject { put("config", "invalid!") })
            })
        }.toString()
        assertEquals("Germany", UriConfigParser.parseBatch(container).single().name)
        assertEquals(1, UriConfigParser.parseBatch(bundle(profile).removePrefix("vpn://")).size)
    }

    @Test fun importsDeviceSection() {
        val device = "[Device]\nJc = 4\n" + profile.replace("Jc = 4", "")
        val node = AmneziaConfigParser.parse(device).single()
        assertEquals(app.clienty.vpn.data.model.ProtocolType.AMNEZIAWG, node.protocol)
        val hex = "01".repeat(32)
        assertEquals(1, AmneziaConfigParser.parse(profile.replace("HeaderProtectionKey = $key", "HeaderProtectionKey = $hex")).size)
    }
}
