package app.clienty.vpn.service

import app.clienty.vpn.data.model.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class CoreConfigCompilerTest {
    @Test fun compilesExtendedRoutingRules() {
        val rule = RoutingLists.parse("geoip:ru", RuleMatchType.DOMAIN_SUFFIX, RuleAction.BLOCK)
        assertEquals(RuleMatchType.GEOIP, rule.matchType)
        val config = CoreConfigCompiler.compile(node, ClientySettings(customRules = listOf(rule)))
        assertTrue(config.contains("geoip:ru"))
        assertTrue(config.contains("\"outboundTag\": \"block\""))
        val list = RoutingLists.parse("list:(https://example.org/rules.txt)", RuleMatchType.DOMAIN_SUFFIX, RuleAction.DIRECT)
        assertEquals(RuleMatchType.LIST, list.matchType)
        assertEquals("https://example.org/rules.txt", list.pattern)
    }

    private val node = VpnNode(
        name = "Test", countryCode = "XX", city = "", host = "example.com", port = 443,
        protocol = ProtocolType.VLESS, credential = "11111111-1111-1111-1111-111111111111",
        security = SecurityLayer.REALITY, sni = "example.com",
        publicKey = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE", shortId = "abcd",
        flow = "xtls-rprx-vision"
    )

    @Test fun compilesTunAndProxyRouting() {
        val config = CoreConfigCompiler.compile(node, ClientySettings())
        assertTrue(config.contains("\"protocol\": \"tun\""))
        assertTrue(config.contains("\"outboundTag\": \"proxy\""))
        assertTrue(config.contains(node.publicKey))
    }

    @Test fun validatesWithMatchingXrayCoreWhenAvailable() {
        val executable = System.getenv("CLIENTY_XRAY_TEST")
        assumeTrue(!executable.isNullOrBlank())
        val xray = File(executable!!).absoluteFile
        val temp = File.createTempFile("clienty-test-", ".json")
        try {
            val profiles = listOf(
                node,
                node.copy(security = SecurityLayer.TLS, flow = "", transport = TransportType.WS),
                node.copy(protocol = ProtocolType.TROJAN, security = SecurityLayer.TLS, flow = ""),
                node.copy(protocol = ProtocolType.VMESS, security = SecurityLayer.TLS, flow = "")
            )
            for (profile in profiles) {
                temp.writeText(CoreConfigCompiler.compile(profile, ClientySettings()))
                val process = ProcessBuilder(xray.path, "run", "-test", "-config", temp.path)
                    .directory(xray.parentFile).redirectErrorStream(true).start()
                val output = process.inputStream.bufferedReader().readText()
                assertEquals("${profile.protocol}: $output", 0, process.waitFor())
            }
        } finally { temp.delete() }
    }

    @Test fun forwardsTrafficThroughMatchingXrayCoreWhenAvailable() {
        val executable = System.getenv("CLIENTY_XRAY_TEST")
        assumeTrue(!executable.isNullOrBlank())
        val xray = File(executable!!).absoluteFile
        fun freePort() = ServerSocket(0).use { it.localPort }
        val serverPort = freePort()
        val socksPort = freePort()
        val httpPort = freePort()
        val serverFile = File.createTempFile("clienty-server-", ".json")
        val clientFile = File.createTempFile("clienty-client-", ".json")
        val logFile = File.createTempFile("clienty-xray-", ".log")
        val processes = mutableListOf<Process>()
        val target = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        target.soTimeout = 10000
        try {
            serverFile.writeText("""{"inbounds":[{"listen":"127.0.0.1","port":$serverPort,"protocol":"vless","settings":{"clients":[{"id":"${node.credential}"}],"decryption":"none"}}],"outbounds":[{"protocol":"freedom"}]}""")
            clientFile.writeText(CoreConfigCompiler.compile(
                node.copy(host = "localhost", port = serverPort, security = SecurityLayer.NONE, flow = ""),
                ClientySettings(tunnelMode = TunnelMode.LOCAL_PROXY, routingMode = RoutingMode.GLOBAL,
                    allowLanBypass = false, customRules = emptyList(), localSocksPort = socksPort, localHttpPort = httpPort)
            ))
            for (file in listOf(serverFile, clientFile)) {
                processes += ProcessBuilder(xray.path, "run", "-config", file.path)
                    .directory(xray.parentFile).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.to(logFile)).start()
            }
            thread(isDaemon = true) {
                runCatching { target.accept().use { socket ->
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".toByteArray())
                } }
            }
            var ready = false
            repeat(50) {
                if (!ready) {
                    ready = runCatching { Socket("127.0.0.1", socksPort).use { }; true }.getOrDefault(false)
                    if (!ready) Thread.sleep(100)
                }
            }
            assertTrue("Xray SOCKS listener failed to start", ready)
            Socket(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort))).use { socket ->
                socket.soTimeout = 5000
                socket.connect(InetSocketAddress("127.0.0.1", target.localPort), 5000)
                socket.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray())
                val response = socket.getInputStream().bufferedReader().readText()
                assertTrue(response.endsWith("OK"))
            }
        } finally {
            processes.forEach { it.destroyForcibly(); it.waitFor() }
            target.close()
            serverFile.delete()
            clientFile.delete()
            logFile.delete()
        }
    }
}
