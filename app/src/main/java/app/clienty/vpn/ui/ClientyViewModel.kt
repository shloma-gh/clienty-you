package app.clienty.vpn.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.clienty.vpn.BuildConfig
import app.clienty.vpn.data.model.AccentChoice
import app.clienty.vpn.data.model.AppSplitMode
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.ConnectionState
import app.clienty.vpn.data.model.DnsMode
import app.clienty.vpn.data.model.Ipv6Mode
import app.clienty.vpn.data.model.LogEntry
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.data.model.RoutingMode
import app.clienty.vpn.data.model.RoutingRule
import app.clienty.vpn.data.model.SpeedUnit
import app.clienty.vpn.data.model.ThemeMode
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.model.TunnelTelemetry
import app.clienty.vpn.data.model.VpnNode
import app.clienty.vpn.data.model.VpnSubscription
import app.clienty.vpn.data.parser.SubscriptionFetcher
import app.clienty.vpn.data.parser.UriConfigParser
import app.clienty.vpn.data.repository.ClientyRepository
import app.clienty.vpn.data.updater.AppUpdateState
import app.clienty.vpn.data.updater.AppUpdater
import app.clienty.vpn.service.ClientyVpnService
import app.clienty.vpn.service.CoreConfigCompiler
import app.clienty.vpn.service.InstalledAppInfo
import app.clienty.vpn.service.NetworkDiagnostics
import app.clienty.vpn.service.VpnRuntimeStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ClientyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClientyRepository(application.applicationContext)

    val nodes: StateFlow<List<VpnNode>> = repository.nodesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<VpnSubscription>> = repository.subscriptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedNodeId: StateFlow<String> = repository.selectedNodeIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val settings: StateFlow<ClientySettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ClientySettings())

    val telemetry: StateFlow<TunnelTelemetry> = VpnRuntimeStore.telemetry
    val logs: StateFlow<List<LogEntry>> = VpnRuntimeStore.logs

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isPingingAll = MutableStateFlow(false)
    val isPingingAll: StateFlow<Boolean> = _isPingingAll.asStateFlow()

    private val _isRefreshingSubscriptions = MutableStateFlow(false)
    val isRefreshingSubscriptions: StateFlow<Boolean> = _isRefreshingSubscriptions.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = repository.getSettingsSnapshot()
            if (prefs.autoUpdateSubscriptions && prefs.subscriptionIntervalHours > 0) {
                refreshDueSubscriptions(prefs.subscriptionIntervalHours)
            }
            if (prefs.autoCheckAppUpdates) {
                checkForAppUpdate(silent = true)
            }
            while (isActive) {
                delay(30 * 60_000L)
                val latestPrefs = repository.getSettingsSnapshot()
                if (latestPrefs.autoUpdateSubscriptions && latestPrefs.subscriptionIntervalHours > 0) {
                    refreshDueSubscriptions(latestPrefs.subscriptionIntervalHours)
                }
            }
        }
    }

    private suspend fun refreshDueSubscriptions(intervalHours: Int) {
        val now = System.currentTimeMillis()
        val maxAgeMs = intervalHours.coerceAtLeast(1) * 3_600_000L
        val subs = repository.subscriptionsFlow.first()
        subs.filter { now - it.lastUpdatedEpochMs > maxAgeMs }.forEach { sub ->
            refreshSubscriptionInternal(sub, silent = true)
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_updateState.value is AppUpdateState.Checking || _updateState.value is AppUpdateState.Downloading) return
        viewModelScope.launch {
            if (!silent) _updateState.value = AppUpdateState.Checking
            AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME).onSuccess { info ->
                if (info != null) {
                    _updateState.value = AppUpdateState.Available(info)
                } else {
                    _updateState.value = if (silent) AppUpdateState.Idle else AppUpdateState.UpToDate
                    if (!silent) _bannerMessage.value = "Установлена новейшая версия (v${BuildConfig.VERSION_NAME})"
                }
            }.onFailure { err ->
                if (silent) {
                    _updateState.value = AppUpdateState.Idle
                } else {
                    val msg = err.localizedMessage ?: "Не удалось проверить обновления"
                    _updateState.value = AppUpdateState.Error(msg)
                    _bannerMessage.value = msg
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val cur = _updateState.value
        val info = when (cur) {
            is AppUpdateState.Available -> cur.info
            is AppUpdateState.ReadyToInstall -> {
                val opened = AppUpdater.launchInstaller(getApplication(), cur.apkFile)
                if (!opened) _bannerMessage.value = "Разрешите установку обновлений и нажмите снова"
                return
            }
            else -> return
        }
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(info, 0)
            AppUpdater.downloadApk(getApplication(), info) { pct ->
                _updateState.value = AppUpdateState.Downloading(info, pct)
            }.onSuccess { file ->
                _updateState.value = AppUpdateState.ReadyToInstall(info, file)
                val opened = AppUpdater.launchInstaller(getApplication(), file)
                if (!opened) {
                    _bannerMessage.value = "Разрешите установку для Clienty You и нажмите «Установить»"
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Ошибка скачивания обновления"
                _updateState.value = AppUpdateState.Error(msg)
                _bannerMessage.value = msg
            }
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value !is AppUpdateState.Downloading) {
            _updateState.value = AppUpdateState.Idle
        }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun prepareVpnIntent(): android.content.Intent? {
        return VpnService.prepare(getApplication())
    }

    fun toggleTunnelConnection() {
        val currentState = telemetry.value.state
        val ctx = getApplication<Application>()
        if (currentState == ConnectionState.CONNECTED || currentState == ConnectionState.CONNECTING) {
            ClientyVpnService.stop(ctx)
        } else {
            ClientyVpnService.start(ctx)
        }
    }

    fun startTunnelNow() {
        ClientyVpnService.start(getApplication())
    }

    fun reconnectTunnel() {
        ClientyVpnService.reconnect(getApplication())
    }

    fun selectNode(nodeId: String) {
        viewModelScope.launch {
            repository.selectNode(nodeId)
            val state = telemetry.value.state
            if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
                ClientyVpnService.reconnect(getApplication())
            }
        }
    }

    fun saveNode(node: VpnNode) {
        viewModelScope.launch {
            repository.upsertNode(node)
            repository.selectNode(node.id)
            _bannerMessage.value = "Профиль «${node.name}» сохранен"
        }
    }

    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            repository.deleteNode(nodeId)
            _bannerMessage.value = "Узел удален"
        }
    }

    fun togglePinNode(nodeId: String) {
        viewModelScope.launch {
            repository.togglePinNode(nodeId)
        }
    }

    fun importFromText(rawText: String): Int {
        val trimmed = rawText.trim()
        if ((trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)) &&
            !trimmed.contains('\n')
        ) {
            addAndFetchSubscription(name = "", url = trimmed)
            return 1
        }
        val parsed = UriConfigParser.parseBatch(rawText)
        if (parsed.isEmpty()) {
            _bannerMessage.value = "Не найдено поддерживаемых URI или WireGuard INI"
            return 0
        }
        viewModelScope.launch {
            repository.addNodes(parsed)
            VpnRuntimeStore.appendLog(
                LogLevel.INFO,
                "IMPORT",
                "Импортировано профилей: ${parsed.size}"
            )
            _bannerMessage.value = "Импортировано профилей: ${parsed.size}"
        }
        return parsed.size
    }

    fun addAndFetchSubscription(name: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        viewModelScope.launch {
            _isRefreshingSubscriptions.value = true
            val result = SubscriptionFetcher.fetch(cleanUrl, getApplication())
            if (result.error != null) {
                VpnRuntimeStore.appendLog(LogLevel.WARN, "SUB", "Ошибка подписки: ${result.error}")
                _bannerMessage.value = result.error
            } else {
                val resolvedName = name.trim().ifBlank {
                    result.suggestedName ?: java.net.URI(cleanUrl).host ?: "Подписка"
                }
                val sub = VpnSubscription(
                    name = resolvedName,
                    url = cleanUrl,
                    lastUpdatedEpochMs = System.currentTimeMillis(),
                    nodeCount = result.nodes.size,
                    uploadBytes = result.uploadBytes,
                    downloadBytes = result.downloadBytes,
                    totalBytes = result.totalBytes,
                    expireEpochSec = result.expireEpochSec
                )
                repository.replaceNodesForSubscription(sub, result.nodes)
                VpnRuntimeStore.appendLog(
                    LogLevel.INFO,
                    "SUB",
                    "Подписка «$resolvedName»: загружено узлов ${result.nodes.size}"
                )
                _bannerMessage.value = "Подписка «$resolvedName»: узлов ${result.nodes.size}"
            }
            _isRefreshingSubscriptions.value = false
        }
    }

    fun refreshSubscription(subscription: VpnSubscription) {
        viewModelScope.launch {
            _isRefreshingSubscriptions.value = true
            refreshSubscriptionInternal(subscription, silent = false)
            _isRefreshingSubscriptions.value = false
        }
    }

    fun refreshAllSubscriptions() {
        val list = subscriptions.value
        if (list.isEmpty() || _isRefreshingSubscriptions.value) return
        viewModelScope.launch {
            _isRefreshingSubscriptions.value = true
            list.forEach { sub -> refreshSubscriptionInternal(sub, silent = true) }
            _isRefreshingSubscriptions.value = false
            _bannerMessage.value = "Подписки обновлены (${list.size})"
        }
    }

    fun renameSubscription(sub: VpnSubscription, name: String) {
        viewModelScope.launch {
            repository.upsertSubscription(sub.copy(name = name))
            repository.renameSubscriptionNodes(sub.id, name)
        }
    }

    fun deleteSubscription(subscriptionId: String) {
        viewModelScope.launch {
            repository.deleteSubscription(subscriptionId)
            _bannerMessage.value = "Подписка и её узлы удалены"
        }
    }

    private suspend fun refreshSubscriptionInternal(sub: VpnSubscription, silent: Boolean) {
        val result = SubscriptionFetcher.fetch(sub.url, getApplication())
        if (result.error != null) {
            repository.upsertSubscription(sub.copy(lastError = result.error))
            VpnRuntimeStore.appendLog(LogLevel.WARN, "SUB", "${sub.name}: ${result.error}")
            if (!silent) _bannerMessage.value = "${sub.name}: ${result.error}"
        } else {
            val resolvedName = if (sub.name.isBlank() || sub.name == "Подписка") {
                result.suggestedName ?: sub.name.ifBlank { "Подписка" }
            } else {
                sub.name
            }
            val updatedSub = sub.copy(
                name = resolvedName,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                nodeCount = result.nodes.size,
                uploadBytes = result.uploadBytes ?: sub.uploadBytes,
                downloadBytes = result.downloadBytes ?: sub.downloadBytes,
                totalBytes = result.totalBytes ?: sub.totalBytes,
                expireEpochSec = result.expireEpochSec ?: sub.expireEpochSec,
                lastError = null
            )
            repository.replaceNodesForSubscription(updatedSub, result.nodes)
            VpnRuntimeStore.appendLog(
                LogLevel.INFO,
                "SUB",
                "Обновлена «${updatedSub.name}»: узлов ${result.nodes.size}"
            )
            if (!silent) _bannerMessage.value = "Обновлено узлов: ${result.nodes.size}"
        }
    }

    fun readClipboardText(): String {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(getApplication()).toString()
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        _bannerMessage.value = "$label скопирован в буфер"
    }

    fun compileNodeConfig(node: VpnNode): String {
        if (node.wireGuardConfig.isNotBlank()) return node.wireGuardConfig
        return CoreConfigCompiler.compile(node, settings.value)
    }

    fun pingNode(node: VpnNode) {
        viewModelScope.launch {
            val res = NetworkDiagnostics.measureTcpLatency(node.host, node.port)
            repository.updateNodeLatency(node.id, res.tcpLatencyMs)
            VpnRuntimeStore.appendLog(
                if (res.tcpLatencyMs != null) LogLevel.INFO else LogLevel.WARN,
                "PING",
                if (res.tcpLatencyMs != null) {
                    "${node.host}:${node.port} -> ${res.tcpLatencyMs} мс (${res.resolvedIp})"
                } else {
                    "${node.host}:${node.port} -> ${res.error}"
                }
            )
        }
    }

    fun pingAllNodes() {
        val currentNodes = nodes.value
        if (currentNodes.isEmpty() || _isPingingAll.value) return
        viewModelScope.launch {
            _isPingingAll.value = true
            currentNodes.map { node ->
                async {
                    val res = NetworkDiagnostics.measureTcpLatency(node.host, node.port, timeoutMs = 2000)
                    repository.updateNodeLatency(node.id, res.tcpLatencyMs)
                }
            }.awaitAll()
            _isPingingAll.value = false
            _bannerMessage.value = "Проверка задержки узлов завершена"
        }
    }

    fun loadInstalledAppsIfNeeded() {
        if (_installedApps.value.isNotEmpty()) return
        viewModelScope.launch {
            _installedApps.value = NetworkDiagnostics.loadInstalledApps(getApplication())
        }
    }

    fun updateSettings(transform: (ClientySettings) -> ClientySettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    fun toggleSplitApp(packageName: String) {
        updateSettings { cur ->
            val next = cur.splitAppPackages.toMutableSet()
            if (!next.add(packageName)) {
                next.remove(packageName)
            }
            cur.copy(splitAppPackages = next)
        }
    }

    fun addRoutingRule(rule: RoutingRule) {
        updateSettings { cur ->
            cur.copy(customRules = listOf(rule) + cur.customRules)
        }
    }

    fun toggleRoutingRule(ruleId: String) {
        updateSettings { cur ->
            cur.copy(
                customRules = cur.customRules.map {
                    if (it.id == ruleId) it.copy(enabled = !it.enabled) else it
                }
            )
        }
    }

    fun deleteRoutingRule(ruleId: String) {
        updateSettings { cur ->
            cur.copy(customRules = cur.customRules.filterNot { it.id == ruleId })
        }
    }

    fun exportFullBackup() {
        viewModelScope.launch {
            val backup = repository.exportFullBackupJson()
            copyToClipboard("Резервная копия JSON", backup)
        }
    }

    fun clearLogs() {
        VpnRuntimeStore.clearLogs()
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setAccentChoice(choice: AccentChoice) = updateSettings { it.copy(accentChoice = choice) }
    fun setSpeedUnit(unit: SpeedUnit) = updateSettings { it.copy(speedUnit = unit) }
    fun setTunnelMode(mode: TunnelMode) = updateSettings { it.copy(tunnelMode = mode) }
    fun setIpv6Mode(mode: Ipv6Mode) = updateSettings { it.copy(ipv6Mode = mode) }
    fun setDnsMode(mode: DnsMode) = updateSettings { it.copy(dnsMode = mode) }
    fun setRoutingMode(mode: RoutingMode) = updateSettings { it.copy(routingMode = mode) }
    fun setAppSplitMode(mode: AppSplitMode) = updateSettings { it.copy(appSplitMode = mode) }
}
