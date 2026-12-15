package app.clienty.vpn

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.clienty.vpn.data.model.ConnectionState
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.updater.AppUpdateState
import app.clienty.vpn.ui.ClientyViewModel
import app.clienty.vpn.ui.icons.ClientyIcons
import app.clienty.vpn.ui.screens.LogsScreen
import app.clienty.vpn.ui.screens.NodesScreen
import app.clienty.vpn.ui.screens.RoutingScreen
import app.clienty.vpn.ui.screens.SettingsScreen
import app.clienty.vpn.ui.screens.TunnelScreen
import app.clienty.vpn.ui.theme.ClientyTheme
import app.clienty.vpn.ui.theme.IbmPlexSansFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private enum class ClientyDestination(
    val label: String,
    val icon: ImageVector
) {
    TUNNEL("Туннель", ClientyIcons.TunnelSwitch),
    NODES("Узлы", ClientyIcons.Nodes),
    ROUTING("Маршруты", ClientyIcons.Routing),
    SETTINGS("Настройки", ClientyIcons.Settings),
    LOGS("Журнал", ClientyIcons.Logs)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val autoConnectRequested = intent?.getBooleanExtra(EXTRA_AUTO_CONNECT, false) == true

        setContent {
            val viewModel: ClientyViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val nodes by viewModel.nodes.collectAsStateWithLifecycle()
            val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
            val selectedNodeId by viewModel.selectedNodeId.collectAsStateWithLifecycle()
            val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
            val logs by viewModel.logs.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val isPingingAll by viewModel.isPingingAll.collectAsStateWithLifecycle()
            val isRefreshingSubscriptions by viewModel.isRefreshingSubscriptions.collectAsStateWithLifecycle()
            val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()

            var destination by remember { mutableStateOf(ClientyDestination.TUNNEL) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
            var isBatteryUnrestricted by remember {
                mutableStateOf(powerManager.isIgnoringBatteryOptimizations(context.packageName))
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        isBatteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(context.packageName)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            fun requestBatteryUnrestricted() {
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                }.onFailure {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }

            val vpnPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    viewModel.startTunnelNow()
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                // Foreground service runs regardless, permission allows notification visibility on Android 13+
            }

            fun triggerConnectOrToggle() {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val isRunning = telemetry.state == ConnectionState.CONNECTED ||
                    telemetry.state == ConnectionState.CONNECTING
                if (isRunning || settings.tunnelMode == TunnelMode.LOCAL_PROXY) {
                    viewModel.toggleTunnelConnection()
                    return
                }

                val prepareIntent = viewModel.prepareVpnIntent()
                if (prepareIntent != null) {
                    vpnPermissionLauncher.launch(prepareIntent)
                } else {
                    viewModel.startTunnelNow()
                }
            }

            LaunchedEffect(settings.batteryPromptShown, isBatteryUnrestricted) {
                if (!settings.batteryPromptShown && !isBatteryUnrestricted) {
                    viewModel.updateSettings { it.copy(batteryPromptShown = true) }
                    requestBatteryUnrestricted()
                }
            }

            LaunchedEffect(updateState) {
                if (updateState is AppUpdateState.Downloading || updateState is AppUpdateState.ReadyToInstall) {
                    showUpdateDialog = true
                }
            }

            LaunchedEffect(autoConnectRequested) {
                if (autoConnectRequested && telemetry.state == ConnectionState.DISCONNECTED) {
                    triggerConnectOrToggle()
                }
            }

            LaunchedEffect(bannerMessage) {
                if (bannerMessage != null) {
                    delay(3000)
                    viewModel.dismissBanner()
                }
            }

            ClientyTheme(
                themeMode = settings.themeMode,
                accentChoice = settings.accentChoice,
                useDynamicColor = settings.useDynamicColor
            ) {
                val colorScheme = MaterialTheme.colorScheme
                val selectedNode = remember(nodes, selectedNodeId) {
                    nodes.find { it.id == selectedNodeId } ?: nodes.firstOrNull()
                }
                val activeSubscription = remember(selectedNode, subscriptions) {
                    selectedNode?.subscriptionId?.let { subId ->
                        subscriptions.find { it.id == subId }
                    }
                }
                val pinnedNodes = remember(nodes) {
                    nodes.filter { it.isPinned }
                }

                Scaffold(
                    containerColor = colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (destination != ClientyDestination.LOGS) {
                            ClientyMaterialNavigationBar(
                                current = destination,
                                onSelect = { destination = it }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(innerPadding)
                    ) {
                        when (destination) {
                            ClientyDestination.TUNNEL -> TunnelScreen(
                                telemetry = telemetry,
                                selectedNode = selectedNode,
                                activeSubscription = activeSubscription,
                                pinnedNodes = pinnedNodes,
                                settings = settings,
                                isRefreshingSub = isRefreshingSubscriptions,
                                isBatteryUnrestricted = isBatteryUnrestricted,
                                updateState = updateState,
                                onToggleConnection = { triggerConnectOrToggle() },
                                onSelectNode = { viewModel.selectNode(it) },
                                onRefreshActiveSubscription = activeSubscription?.let { sub ->
                                    { viewModel.refreshSubscription(sub) }
                                },
                                onRequestBatteryUnrestricted = { requestBatteryUnrestricted() },
                                onOpenUpdate = { showUpdateDialog = true },
                                onOpenNodes = { destination = ClientyDestination.NODES },
                                onOpenLogs = { destination = ClientyDestination.LOGS },
                                onPingSelected = { selectedNode?.let { viewModel.pingNode(it) } }
                            )
                            ClientyDestination.NODES -> NodesScreen(
                                nodes = nodes,
                                subscriptions = subscriptions,
                                selectedNodeId = selectedNodeId,
                                compactMode = settings.compactNodeList,
                                isPingingAll = isPingingAll,
                                isRefreshingSubscriptions = isRefreshingSubscriptions,
                                onSelectNode = { viewModel.selectNode(it) },
                                onSaveNode = { viewModel.saveNode(it) },
                                onDeleteNode = { viewModel.deleteNode(it) },
                                onTogglePin = { viewModel.togglePinNode(it) },
                                onPingNode = { viewModel.pingNode(it) },
                                onPingAll = { viewModel.pingAllNodes() },
                                onImportText = { viewModel.importFromText(it) },
                                onAddSubscription = { name, url -> viewModel.addAndFetchSubscription(name, url) },
                                onRefreshSubscription = { viewModel.refreshSubscription(it) },
                                onRefreshAllSubscriptions = { viewModel.refreshAllSubscriptions() },
                                onDeleteSubscription = { viewModel.deleteSubscription(it) },
                                onRenameSubscription = { sub, name -> viewModel.renameSubscription(sub, name) },
                                onReadClipboard = { viewModel.readClipboardText() },
                                onCompileConfig = { viewModel.compileNodeConfig(it) },
                                onCopyText = { label, text -> viewModel.copyToClipboard(label, text) }
                            )
                            ClientyDestination.ROUTING -> RoutingScreen(
                                settings = settings,
                                installedApps = installedApps,
                                onLoadApps = { viewModel.loadInstalledAppsIfNeeded() },
                                onSetRoutingMode = { viewModel.setRoutingMode(it) },
                                onSetAppSplitMode = { viewModel.setAppSplitMode(it) },
                                onToggleSplitApp = { viewModel.toggleSplitApp(it) },
                                onAddRule = { viewModel.addRoutingRule(it) },
                                onToggleRule = { viewModel.toggleRoutingRule(it) },
                                onDeleteRule = { viewModel.deleteRoutingRule(it) },
                                onSetDnsMode = { viewModel.setDnsMode(it) },
                                onUpdateSettings = { viewModel.updateSettings(it) }
                            )
                            ClientyDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                updateState = updateState,
                                onCheckUpdate = { viewModel.checkForAppUpdate(silent = false) },
                                onDownloadAndInstall = {
                                    showUpdateDialog = true
                                    viewModel.downloadAndInstallUpdate()
                                },
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onOpenLogs = { destination = ClientyDestination.LOGS },
                                onExportBackup = { viewModel.exportFullBackup() }
                            )
                            ClientyDestination.LOGS -> LogsScreen(
                                logs = logs,
                                onBack = { destination = ClientyDestination.TUNNEL },
                                onClearLogs = { viewModel.clearLogs() },
                                onCopyLogs = { viewModel.copyToClipboard("Журнал Clienty You", it) }
                            )
                        }

                        if (showUpdateDialog) {
                            when (val u = updateState) {
                                is AppUpdateState.Available -> AlertDialog(
                                    onDismissRequest = { showUpdateDialog = false },
                                    shape = RoundedCornerShape(28.dp),
                                    title = { Text("Обновление Clienty You ${u.info.versionTag}") },
                                    text = {
                                        val sizeMb = if (u.info.apkSizeBytes > 0L) {
                                            String.format("%.1f МБ", u.info.apkSizeBytes / (1024.0 * 1024.0))
                                        } else ""
                                        Text(
                                            buildString {
                                                append("Доступна новая версия с GitHub")
                                                if (sizeMb.isNotBlank()) append(" ($sizeMb)")
                                                if (u.info.changelog.isNotBlank()) {
                                                    append("\n\n")
                                                    append(u.info.changelog)
                                                }
                                            }
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { viewModel.downloadAndInstallUpdate() }) {
                                            Text("Скачать и установить")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showUpdateDialog = false }) {
                                            Text("Позже")
                                        }
                                    }
                                )
                                is AppUpdateState.Downloading -> AlertDialog(
                                    onDismissRequest = {},
                                    shape = RoundedCornerShape(28.dp),
                                    title = { Text("Загрузка ${u.info.versionTag}") },
                                    text = {
                                        androidx.compose.foundation.layout.Column {
                                            Text("Скачано ${u.progressPct}%")
                                            androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                                            LinearProgressIndicator(
                                                progress = { u.progressPct / 100f },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    },
                                    confirmButton = {}
                                )
                                is AppUpdateState.ReadyToInstall -> AlertDialog(
                                    onDismissRequest = { showUpdateDialog = false },
                                    shape = RoundedCornerShape(28.dp),
                                    title = { Text("Готово к установке") },
                                    text = { Text("Версия ${u.info.versionTag} загружена с GitHub.") },
                                    confirmButton = {
                                        TextButton(onClick = { viewModel.downloadAndInstallUpdate() }) {
                                            Text("Установить")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showUpdateDialog = false }) {
                                            Text("Закрыть")
                                        }
                                    }
                                )
                                else -> {}
                            }
                        }

                        bannerMessage?.let { msg ->
                            Surface(
                                color = colorScheme.inverseSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .clickable { viewModel.dismissBanner() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.inverseOnSurface
                                    )
                                    Icon(
                                        imageVector = ClientyIcons.Close,
                                        contentDescription = "Закрыть",
                                        tint = colorScheme.inverseOnSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_AUTO_CONNECT = "extra_auto_connect"
    }
}

@Composable
private fun ClientyMaterialNavigationBar(
    current: ClientyDestination,
    onSelect: (ClientyDestination) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val primaryItems = listOf(
        ClientyDestination.TUNNEL,
        ClientyDestination.NODES,
        ClientyDestination.ROUTING,
        ClientyDestination.SETTINGS
    )

    NavigationBar(
        containerColor = colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        primaryItems.forEach { item ->
            val selected = item == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item) },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        fontFamily = IbmPlexSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colorScheme.onSecondaryContainer,
                    selectedTextColor = colorScheme.onSurface,
                    indicatorColor = colorScheme.secondaryContainer,
                    unselectedIconColor = colorScheme.onSurfaceVariant,
                    unselectedTextColor = colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
