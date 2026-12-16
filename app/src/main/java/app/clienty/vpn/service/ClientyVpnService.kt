package app.clienty.vpn.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import app.clienty.vpn.MainActivity
import app.clienty.vpn.R
import app.clienty.vpn.data.model.AppSplitMode
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.ConnectionState
import app.clienty.vpn.data.model.Ipv6Mode
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.data.model.RoutingMode
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.model.VpnNode
import app.clienty.vpn.data.repository.ClientyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.io.File
import java.net.InetAddress
import kotlin.math.max

class ClientyVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var telemetryJob: Job? = null
    private var probeJob: Job? = null
    private var recoveryJob: Job? = null
    private var networkReconnectJob: Job? = null
    private var recoveryAttempts = 0
    @Volatile private var destroyed = false
    private var coreEnvironmentReady = false
    private var tunInterface: ParcelFileDescriptor? = null
    private var coreController: CoreController? = null
    private var amneziaTunnel: AmneziaTunnel? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private lateinit var repository: ClientyRepository

    @Volatile
    private var activeNode: VpnNode? = null

    @Volatile
    private var activeSettings: ClientySettings? = null

    @Volatile
    private var rxBytesCounter = 0L

    @Volatile
    private var txBytesCounter = 0L

    override fun onCreate() {
        super.onCreate()
        repository = ClientyRepository(applicationContext)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                VpnRuntimeStore.appendLog(LogLevel.INFO, "VPN", "Получен запрос отключения")
                serviceScope.launch {
                    commandMutex.withLock {
                        if (destroyed) return@withLock
                        repository.setWantActive(false)
                        stopTunnel(stopService = true)
                    }
                }
            }
            ACTION_RECONNECT -> {
                promoteForeground("Переподключение...", null)
                serviceScope.launch {
                    commandMutex.withLock {
                        if (destroyed) return@withLock
                        VpnRuntimeStore.appendLog(LogLevel.INFO, "NET", "Запрос переподключения туннеля")
                        stopTunnel(stopService = false)
                        startSafely()
                    }
                }
            }
            ACTION_START, null -> {
                promoteForeground("Подключение...", null)
                serviceScope.launch {
                    commandMutex.withLock {
                        if (destroyed) return@withLock
                        if (intent == null) {
                            val wanted = repository.getWantActive()
                            val permitted = VpnService.prepare(this@ClientyVpnService) == null
                            VpnRuntimeStore.appendLog(LogLevel.WARN, "VPN", "Системный перезапуск службы, active=$wanted, permission=$permitted")
                            if (!wanted || !permitted) {
                                stopTunnel(stopService = true)
                                return@withLock
                            }
                        }
                        recoveryAttempts = 0
                        repository.setWantActive(true)
                        startSafely()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        VpnRuntimeStore.appendLog(LogLevel.WARN, "VPN", "Системное разрешение VPN отозвано")
        serviceScope.launch {
            commandMutex.withLock {
                repository.setWantActive(false)
                stopTunnel(stopService = true)
            }
        }
        // The default implementation stops the service immediately, before our cleanup finishes.
    }

    override fun onDestroy() {
        VpnRuntimeStore.appendLog(LogLevel.WARN, "VPN", "Android уничтожает VPN-службу; active=${activeNode != null}")
        destroyed = true
        // Native shutdown may wait for network probes. Never block Android's main thread.
        cleanupScope.launch {
            try {
                commandMutex.withLock { releaseResources() }
            } finally {
                serviceScope.cancel()
            }
        }
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (activeNode != null) {
            VpnRuntimeStore.appendLog(
                LogLevel.INFO,
                "BG",
                "Приложение закрыто из списка недавних — туннель продолжает работу в фоне"
            )
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun initXrayCoreEnv() {
        runCatching {
            val assetDir = filesDir.absolutePath
            val marker = File(filesDir, "xray-assets-26.12.11.ready")
            listOf("geoip.dat", "geosite.dat").forEach { fileName ->
                val target = File(filesDir, fileName)
                if (!marker.exists() || !target.exists() || target.length() == 0L) {
                    val temporary = File(filesDir, "$fileName.tmp")
                    try {
                        assets.open(fileName).use { input ->
                            temporary.outputStream().use { output -> input.copyTo(output) }
                        }
                        check(temporary.renameTo(target)) { "Не удалось обновить $fileName" }
                    } finally {
                        temporary.delete()
                    }
                }
            }
            marker.createNewFile()
            Libv2ray.initCoreEnv(assetDir, "")
            VpnRuntimeStore.appendLog(LogLevel.INFO, "XRAY", Libv2ray.checkVersionX())
        }.onFailure { err ->
            VpnRuntimeStore.appendLog(LogLevel.WARN, "XRAY", "Ошибка initCoreEnv: ${err.localizedMessage}")
        }.getOrThrow()
    }

    private suspend fun startSafely() {
        try {
            startTunnelFromRepo()
        } catch (err: Exception) {
            VpnRuntimeStore.appendLog(LogLevel.WARN, "CORE", "Ошибка запуска: ${err.localizedMessage}")
            stopTunnel(stopService = true)
            VpnRuntimeStore.setState(ConnectionState.ERROR, err.localizedMessage ?: "Ошибка запуска туннеля")
        } catch (err: LinkageError) {
            VpnRuntimeStore.appendLog(LogLevel.WARN, "CORE", "Ошибка загрузки ядра: ${err.message}")
            stopTunnel(stopService = true)
            VpnRuntimeStore.setState(ConnectionState.ERROR, "Не удалось загрузить нативное ядро")
        }
    }

    private suspend fun startTunnelFromRepo() {
        releaseResources()
        val node = repository.getSelectedNodeSnapshot()
        val settings = repository.getSettingsSnapshot()
        if (node == null) {
            VpnRuntimeStore.setState(ConnectionState.ERROR, "Нет выбранного профиля")
            VpnRuntimeStore.appendLog(LogLevel.WARN, "CORE", "Не выбран ни один сервер")
            stopTunnel(stopService = true)
            return
        }

        val useAmnezia = node.protocol == app.clienty.vpn.data.model.ProtocolType.AMNEZIAWG || node.wireGuardConfig.isNotBlank() || node.awgJunkCount > 0
        if (!useAmnezia && !CoreConfigCompiler.isSupportedByXrayCore(node.protocol)) {
            val msg = "Протокол ${node.protocol.label} пока не поддерживается встроенным ядром Xray"
            VpnRuntimeStore.setState(ConnectionState.ERROR, msg)
            VpnRuntimeStore.appendLog(LogLevel.WARN, "CORE", msg)
            stopTunnel(stopService = true)
            return
        }

        activeNode = node
        activeSettings = settings
        rxBytesCounter = 0L
        txBytesCounter = 0L

        VpnRuntimeStore.setState(ConnectionState.CONNECTING)
        VpnRuntimeStore.updateTelemetry {
            it.copy(
                state = ConnectionState.CONNECTING,
                activeNodeId = node.id,
                activeNodeLabel = node.name,
                activeProtocolLabel = "${node.protocol.label} / ${node.transport.label}",
                effectiveDns = settings.primaryDns,
                lastError = null
            )
        }
        promoteForeground("Подключение: ${node.name}", node)
        requestTileUpdate()

        if (useAmnezia) {
            try {
                val engine = AmneziaTunnel(this)
                amneziaTunnel = engine
                acquireWakeLockIfNeeded(settings)
                registerNetworkCallbackIfNeeded(settings)
                engine.start(node, settings)
                VpnRuntimeStore.setState(ConnectionState.CONNECTED)
                VpnRuntimeStore.updateTelemetry { it.copy(
                    state = ConnectionState.CONNECTED, connectedSinceEpochMs = System.currentTimeMillis(),
                    tunAddress = "AmneziaWG TUN", effectiveDns = "DNS / AllowedIPs из профиля", lastError = null
                ) }
                promoteForeground("Подключено: ${node.name}", node)
                VpnRuntimeStore.appendLog(LogLevel.INFO, "AWG", "Ядро AmneziaWG запущено; маршруты и DNS из профиля")
                requestTileUpdate()
                telemetryJob = serviceScope.launch {
                    var previous = 0L to 0L
                    try {
                        while (isActive && engine.isRunning) {
                            delay(1000)
                            val totals = engine.totals()
                            VpnRuntimeStore.updateTelemetry { it.copy(
                                rxBytesTotal = totals.first, txBytesTotal = totals.second,
                                rxBytesPerSec = (totals.first - previous.first).coerceAtLeast(0),
                                txBytesPerSec = (totals.second - previous.second).coerceAtLeast(0)
                            ) }
                            previous = totals
                        }
                        if (isActive) scheduleRecovery(node, "AmneziaWG остановился")
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) {
                        scheduleRecovery(node, "Ошибка AmneziaWG: ${e.localizedMessage}")
                    }
                }
            } catch (err: Exception) {
                stopTunnel(stopService = true)
                VpnRuntimeStore.setState(ConnectionState.ERROR, err.localizedMessage ?: "Ошибка AmneziaWG")
                VpnRuntimeStore.appendLog(LogLevel.WARN, "AWG", err.localizedMessage ?: "Ошибка запуска")
            }
            return
        }
        if (!coreEnvironmentReady) {
            initXrayCoreEnv()
            coreEnvironmentReady = true
        }
        val resolvedRules = RoutingLists.resolve(this, settings.customRules)
        val compiledConfig = CoreConfigCompiler.compile(node, settings.copy(customRules = resolvedRules))
        VpnRuntimeStore.appendLog(
            LogLevel.INFO,
            "CORE",
            "Запуск ${node.protocol.label} (${node.host}:${node.port}), режим=${settings.tunnelMode.name}, MTU=${node.mtuOverride ?: settings.mtu}"
        )
        VpnRuntimeStore.appendLog(
            LogLevel.DEBUG,
            "CFG",
            "Xray-конфиг скомпилирован (${compiledConfig.length} байт)"
        )

        acquireWakeLockIfNeeded(settings)
        registerNetworkCallbackIfNeeded(settings)

        var tunFd = 0
        if (settings.tunnelMode == TunnelMode.TUN) {
            val established = establishTunInterface(node, settings)
            if (established == null) {
                val errMsg = "Не удалось создать системный TUN-интерфейс"
                VpnRuntimeStore.setState(ConnectionState.ERROR, errMsg)
                VpnRuntimeStore.appendLog(LogLevel.WARN, "TUN", "VpnService.Builder.establish() вернул null")
                stopTunnel(stopService = true)
                return
            }
            tunInterface = established
            tunFd = established.fd
        }

        val callback = object : CoreCallbackHandler {
            override fun startup(): Long {
                VpnRuntimeStore.appendLog(LogLevel.INFO, "XRAY", "Ядро Xray запущено")
                return 0L
            }

            override fun shutdown(): Long {
                VpnRuntimeStore.appendLog(LogLevel.INFO, "XRAY", "Ядро Xray остановлено")
                return 0L
            }

            override fun onEmitStatus(statusCode: Long, statusMessage: String?): Long {
                if (!statusMessage.isNullOrBlank()) {
                    VpnRuntimeStore.appendLog(LogLevel.INFO, "XRAY", statusMessage)
                }
                return 0L
            }
        }

        val controller = Libv2ray.newCoreController(callback)
        coreController = controller

        val startError = runCatching {
            controller.startLoop(compiledConfig, tunFd)
        }.exceptionOrNull()

        if (startError != null || !controller.isRunning) {
            val message = startError?.localizedMessage ?: "Ядро Xray не запустилось"
            VpnRuntimeStore.appendLog(LogLevel.WARN, "XRAY", "Ошибка запуска: $message")
            VpnRuntimeStore.setState(ConnectionState.ERROR, message)
            releaseResources()
            requestTileUpdate()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val connectedAt = System.currentTimeMillis()
        VpnRuntimeStore.updateTelemetry {
            it.copy(
                state = ConnectionState.CONNECTED,
                activeNodeId = node.id,
                activeNodeLabel = node.name,
                activeProtocolLabel = "${node.protocol.label} / ${node.security.label}",
                connectedSinceEpochMs = connectedAt,
                currentPingMs = node.lastLatencyMs,
                tunAddress = if (settings.tunnelMode == TunnelMode.TUN) "172.19.0.1/30" else "127.0.0.1:${settings.localSocksPort}",
                effectiveDns = settings.primaryDns,
                lastError = null
            )
        }
        promoteForeground("Подключено: ${node.name}", node)
        requestTileUpdate()
        startTelemetryLoop(node, settings, controller)

        // Real URL-test through the running Xray tunnel
        probeJob = serviceScope.launch {
            val delayMs = runCatching {
                controller.measureDelay("https://www.gstatic.com/generate_204").toInt()
            }.getOrNull()
            if (delayMs != null && delayMs > 0) {
                repository.updateNodeLatency(node.id, delayMs)
                VpnRuntimeStore.updateTelemetry { it.copy(currentPingMs = delayMs) }
                VpnRuntimeStore.appendLog(LogLevel.INFO, "PING", "Задержка через туннель: $delayMs мс")
            } else {
                VpnRuntimeStore.appendLog(LogLevel.WARN, "PING", "Не удалось измерить задержку через туннель (проверьте конфиг/сервер)")
            }
        }
    }

    private fun establishTunInterface(node: VpnNode, settings: ClientySettings): ParcelFileDescriptor? {
        val mtu = (node.mtuOverride ?: settings.mtu).coerceIn(1200, 1500)
        val builder = Builder()
            .setSession("Clienty You · ${node.name}")
            .setMtu(mtu)
            .addAddress("172.19.0.1", 30)

        if (settings.ipv6Mode != Ipv6Mode.DISABLED) {
            builder.addAddress("fdfe:dcba:9876::1", 126)
        }

        builder.addRoute("0.0.0.0", 0)
        if (settings.ipv6Mode == Ipv6Mode.DUAL_STACK || settings.ipv6Mode == Ipv6Mode.ONLY_V6) {
            builder.addRoute("::", 0)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (settings.allowLanBypass || settings.routingMode != RoutingMode.GLOBAL)
        ) {
            val excludedCidrs = listOf(
                "10.0.0.0" to 8,
                "192.168.0.0" to 16,
                "169.254.0.0" to 16
            )
            excludedCidrs.forEach { (addr, prefix) ->
                runCatching {
                    builder.excludeRoute(IpPrefix(InetAddress.getByName(addr), prefix))
                }
            }
        }

        // Route public DNS into TUN so Xray's port-53 rule intercepts and handles DNS via proxy
        val dnsIp = extractDnsIp(settings.fallbackDns)
        runCatching { builder.addDnsServer(dnsIp) }
        runCatching { builder.addDnsServer("8.8.8.8") }

        if (!settings.strictKillSwitch) {
            builder.allowBypass()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        when (settings.appSplitMode) {
            AppSplitMode.DISABLED -> {
                runCatching { builder.addDisallowedApplication(packageName) }
            }
            AppSplitMode.EXCLUDE_SELECTED -> {
                runCatching { builder.addDisallowedApplication(packageName) }
                settings.splitAppPackages.forEach { pkg ->
                    runCatching { builder.addDisallowedApplication(pkg) }
                }
            }
            AppSplitMode.INCLUDE_ONLY_SELECTED -> {
                if (settings.splitAppPackages.isEmpty()) {
                    runCatching { builder.addDisallowedApplication(packageName) }
                } else {
                    settings.splitAppPackages.forEach { pkg ->
                        if (pkg != packageName) {
                            runCatching { builder.addAllowedApplication(pkg) }
                        }
                    }
                }
            }
        }

        return runCatching { builder.establish() }.getOrNull()
    }

    private fun startTelemetryLoop(
        node: VpnNode,
        settings: ClientySettings,
        controller: CoreController
    ) {
        telemetryJob?.cancel()
        telemetryJob = serviceScope.launch {
            while (isActive && controller.isRunning) {
                delay(1000)
                val rawStats = runCatching { controller.queryAllOutboundTrafficStats() }.getOrDefault("")
                var deltaRx = 0L
                var deltaTx = 0L
                if (rawStats.isNotBlank()) {
                    rawStats.split(";").forEach { entry ->
                        val parts = entry.split(",")
                        if (parts.size == 3 && parts[0] == "proxy") {
                            val value = parts[2].toLongOrNull() ?: 0L
                            when (parts[1]) {
                                "downlink" -> deltaRx += value
                                "uplink" -> deltaTx += value
                            }
                        }
                    }
                }

                rxBytesCounter += max(0L, deltaRx)
                txBytesCounter += max(0L, deltaTx)

                VpnRuntimeStore.updateTelemetry {
                    it.copy(
                        rxBytesTotal = rxBytesCounter,
                        txBytesTotal = txBytesCounter,
                        rxBytesPerSec = max(0L, deltaRx),
                        txBytesPerSec = max(0L, deltaTx)
                    )
                }

                if (settings.showTrafficInNotification) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            statusText = "${node.protocol.shortCode} · ↓ ${formatBytes(rxBytesCounter)}  ↑ ${formatBytes(txBytesCounter)}",
                            node = node
                        )
                    )
                }
            }
            if (isActive) scheduleRecovery(node, "Ядро Xray неожиданно остановилось")
        }
    }

    private fun scheduleRecovery(node: VpnNode, reason: String) {
        VpnRuntimeStore.appendLog(LogLevel.WARN, "VPN", reason)
        if (recoveryJob?.isActive == true || destroyed) return
        if (recoveryAttempts >= 3) {
            VpnRuntimeStore.setState(ConnectionState.ERROR, reason)
            return
        }
        recoveryAttempts++
        val attempt = recoveryAttempts
        VpnRuntimeStore.setState(ConnectionState.CONNECTING)
        recoveryJob = serviceScope.launch {
            delay(attempt * 2000L)
            commandMutex.withLock {
                if (destroyed || activeNode?.id != node.id || !repository.getWantActive() ||
                    VpnService.prepare(this@ClientyVpnService) != null) return@withLock
                recoveryJob = null
                VpnRuntimeStore.appendLog(LogLevel.INFO, "VPN", "Повторный запуск туннеля, попытка $attempt/3")
                startSafely()
            }
        }
    }

    private fun stopTunnel(stopService: Boolean) {
        VpnRuntimeStore.setState(ConnectionState.DISCONNECTING)
        releaseResources()
        VpnRuntimeStore.updateTelemetry {
            it.copy(
                state = ConnectionState.DISCONNECTED,
                connectedSinceEpochMs = 0L,
                rxBytesPerSec = 0L,
                txBytesPerSec = 0L
            )
        }
        VpnRuntimeStore.appendLog(LogLevel.INFO, "CORE", "Туннель остановлен")
        requestTileUpdate()
        if (stopService) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun releaseResources() {
        networkReconnectJob?.cancel()
        networkReconnectJob = null
        recoveryJob?.cancel()
        recoveryJob = null
        telemetryJob?.cancel()
        telemetryJob = null
        probeJob?.cancel()
        probeJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        runCatching { amneziaTunnel?.stop() }.onFailure {
            VpnRuntimeStore.appendLog(LogLevel.WARN, "AWG", "Ошибка остановки: ${it.localizedMessage}")
        }
        amneziaTunnel = null

        coreController?.let { controller ->
            runCatching {
                if (controller.isRunning) controller.stopLoop()
            }.onFailure { err ->
                VpnRuntimeStore.appendLog(LogLevel.WARN, "XRAY", "Ошибка остановки: ${err.localizedMessage}")
            }
        }
        coreController = null

        activeNode = null

        networkCallback?.let { cb ->
            val cm = getSystemService(ConnectivityManager::class.java)
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        networkCallback = null

        wakeLock?.let { wl ->
            if (wl.isHeld) runCatching { wl.release() }
        }
        wakeLock = null
    }

    private fun acquireWakeLockIfNeeded(settings: ClientySettings) {
        if (!settings.keepCpuAwake) return
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Clienty::TunnelWakeLock").apply {
            setReferenceCounted(false)
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    private fun registerNetworkCallbackIfNeeded(settings: ClientySettings) {
        if (!settings.reconnectOnNetworkChange || networkCallback != null) return
        val cm = getSystemService(ConnectivityManager::class.java)
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        var initialSeen = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!initialSeen) {
                    initialSeen = true
                    return
                }
                VpnRuntimeStore.appendLog(LogLevel.INFO, "NET", "Обнаружена смена базовой сети")
                networkReconnectJob?.cancel()
                val node = activeNode ?: return
                networkReconnectJob = serviceScope.launch {
                    delay(2000)
                    commandMutex.withLock {
                        if (destroyed || activeNode?.id != node.id || !repository.getWantActive() ||
                            VpnService.prepare(this@ClientyVpnService) != null) return@withLock
                        networkReconnectJob = null
                        VpnRuntimeStore.appendLog(LogLevel.INFO, "NET", "Перезапуск туннеля после смены сети")
                        startSafely()
                    }
                }
            }

            override fun onLost(network: Network) {
                VpnRuntimeStore.appendLog(LogLevel.WARN, "NET", "Потеряно базовое сетевое подключение")
            }
        }
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    private fun promoteForeground(statusText: String, node: VpnNode?) {
        val notification = buildNotification(statusText, node)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(statusText: String, node: VpnNode?): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, VpnActionReceiver::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val reconnectIntent = PendingIntent.getBroadcast(
            this,
            2,
            Intent(this, VpnActionReceiver::class.java).apply { action = ACTION_RECONNECT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = node?.let { "Clienty You · ${it.name}" } ?: "Clienty You"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_tunnel)
            .setContentTitle(title)
            .setContentText(statusText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Переподключить", reconnectIntent)
            .addAction(0, "Отключить", disconnectIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_tunnel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_tunnel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun requestTileUpdate() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, ClientyTileService::class.java)
            )
        }
    }

    private fun extractDnsIp(dns: String): String {
        val candidate = dns.trim()
        return if (candidate.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) {
            candidate
        } else {
            "1.1.1.1"
        }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes Б"
        bytes < 1024L * 1024L -> "${bytes / 1024L} КБ"
        bytes < 1024L * 1024L * 1024L -> String.format("%.1f МБ", bytes / (1024.0 * 1024.0))
        else -> String.format("%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    companion object {
        private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val commandMutex = Mutex()
        const val CHANNEL_ID = "clienty_tunnel_channel"
        const val NOTIFICATION_ID = 4107
        const val ACTION_START = "app.clienty.vpn.action.START"
        const val ACTION_STOP = "app.clienty.vpn.action.STOP"
        const val ACTION_RECONNECT = "app.clienty.vpn.action.RECONNECT"

        fun start(context: Context) {
            val intent = Intent(context, ClientyVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ClientyVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun reconnect(context: Context) {
            val intent = Intent(context, ClientyVpnService::class.java).apply {
                action = ACTION_RECONNECT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
