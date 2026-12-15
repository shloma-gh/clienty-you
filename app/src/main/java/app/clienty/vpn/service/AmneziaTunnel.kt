package app.clienty.vpn.service

import android.net.VpnService
import android.os.Build
import app.clienty.vpn.data.model.*
import org.amnezia.awg.GoBackend
import org.amnezia.awg.config.Config

/** Official userspace engine inside Clienty's foreground VPN service. */
class AmneziaTunnel(private val service: VpnService) {
    @Volatile private var handle = -1
    val isRunning get() = handle >= 0

    @Synchronized fun start(node: VpnNode, settings: ClientySettings) {
        require(node.wireGuardConfig.isNotBlank()) { "Импортируйте полный конфиг AmneziaWG (.conf или vpn://)." }
        System.loadLibrary("wg-go")
        val config = Config.parse(node.wireGuardConfig.byteInputStream())
        config.peers.forEach {
            require(!it.endpoint.isPresent || it.endpoint.get().resolved.isPresent) { "Не удалось разрешить Endpoint AmneziaWG" }
        }
        val nativeConfig = config.toAwgUserspaceString()
        val builder = service.Builder().setSession("Clienty You · ${node.name}")
            .setMtu(config.getInterface().mtu.orElse(1280)).setBlocking(true)
        config.getInterface().addresses.forEach { builder.addAddress(it.address, it.mask) }
        config.peers.forEach { peer -> peer.allowedIps.forEach { builder.addRoute(it.address, it.mask) } }
        val dns = config.getInterface().dnsServers
        if (dns.isEmpty()) builder.addDnsServer(settings.fallbackDns)
        else dns.forEach { builder.addDnsServer(it) }
        config.getInterface().dnsSearchDomains.forEach { builder.addSearchDomain(it) }
        when (settings.appSplitMode) {
            AppSplitMode.INCLUDE_ONLY_SELECTED -> {
                require(settings.splitAppPackages.isNotEmpty()) { "Выберите приложения для туннеля" }
                settings.splitAppPackages.forEach { builder.addAllowedApplication(it) }
            }
            AppSplitMode.EXCLUDE_SELECTED -> settings.splitAppPackages.forEach { builder.addDisallowedApplication(it) }
            AppSplitMode.DISABLED -> {
                config.getInterface().includedApplications.forEach { builder.addAllowedApplication(it) }
                config.getInterface().excludedApplications.forEach { builder.addDisallowedApplication(it) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setMetered(false)
        val tun = checkNotNull(builder.establish()) { "Не удалось создать TUN AmneziaWG" }
        try {
            handle = GoBackend.awgTurnOn("ClientyYou", tun.detachFd(), nativeConfig)
            check(handle >= 0) { "Ядро AmneziaWG отклонило конфигурацию ($handle)" }
            val v4 = GoBackend.awgGetSocketV4(handle)
            val v6 = GoBackend.awgGetSocketV6(handle)
            check((v4 < 0 || service.protect(v4)) && (v6 < 0 || service.protect(v6))) { "Не удалось исключить UDP-сокеты из VPN" }
        } catch (e: Throwable) { stop(); throw e }
        finally { tun.close() }
    }

    @Synchronized fun totals(): Pair<Long, Long> {
        val status = if (handle >= 0) GoBackend.awgGetConfig(handle).orEmpty() else ""
        var rx = 0L
        var tx = 0L
        status.lineSequence().forEach {
            if (it.startsWith("rx_bytes=")) rx += it.substringAfter('=').toLongOrNull() ?: 0L
            if (it.startsWith("tx_bytes=")) tx += it.substringAfter('=').toLongOrNull() ?: 0L
        }
        return rx to tx
    }

    @Synchronized fun stop() { if (handle >= 0) GoBackend.awgTurnOff(handle); handle = -1 }
}
