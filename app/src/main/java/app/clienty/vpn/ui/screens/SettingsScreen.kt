package app.clienty.vpn.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.clienty.vpn.BuildConfig
import app.clienty.vpn.data.DeviceIdentity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import app.clienty.vpn.data.model.AccentChoice
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.Ipv6Mode
import app.clienty.vpn.data.model.SpeedUnit
import app.clienty.vpn.data.model.ThemeMode
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.updater.AppUpdateState
import app.clienty.vpn.ui.components.EditorialButton
import app.clienty.vpn.ui.components.SettingToggleRow
import app.clienty.vpn.ui.components.SettingValueRow
import app.clienty.vpn.ui.icons.ClientyIcons

private enum class SettingsCategory(val title: String) {
    ROOT("Настройки"),
    TUNNEL("Фон и работа туннеля"),
    UPDATES("Подписки и обновления"),
    NETWORK("Сеть и обход блокировок"),
    APPEARANCE("Внешний вид")
}

@Composable
fun SettingsScreen(
    settings: ClientySettings,
    updateState: AppUpdateState,
    onCheckUpdate: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onUpdateSettings: ((ClientySettings) -> ClientySettings) -> Unit,
    onOpenLogs: () -> Unit,
    onExportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var currentCategory by remember { mutableStateOf(SettingsCategory.ROOT) }

    var showTunnelModeDialog by remember { mutableStateOf(false) }
    var showSubIntervalDialog by remember { mutableStateOf(false) }
    var showMtuDialog by remember { mutableStateOf(false) }
    var showIpv6Dialog by remember { mutableStateOf(false) }
    var showFragmentDialog by remember { mutableStateOf(false) }
    var showMuxDialog by remember { mutableStateOf(false) }
    var showPortsDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (currentCategory == SettingsCategory.ROOT) {
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.displayMedium,
                color = colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            SettingValueRow(
                title = "ID устройства (HWID)",
                value = DeviceIdentity.hwid(context).take(16) + "…",
                subtitle = "Передаётся серверу подписки для учёта лимита устройств. Нажмите, чтобы скопировать.",
                onClick = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("HWID", DeviceIdentity.hwid(context)))
                }
            )

            SettingsCategoryCard(
                icon = ClientyIcons.TunnelSwitch,
                title = "Фон и работа туннеля",
                summary = buildString {
                    append(settings.tunnelMode.label)
                    if (settings.autoConnectOnBoot) append(" · Автозапуск")
                    if (settings.strictKillSwitch) append(" · Блокировка без VPN")
                },
                onClick = { currentCategory = SettingsCategory.TUNNEL }
            )

            SettingsCategoryCard(
                icon = ClientyIcons.Refresh,
                title = "Подписки и обновления",
                summary = buildString {
                    append(
                        if (settings.autoUpdateSubscriptions) "Подписки: каждые ${settings.subscriptionIntervalHours} ч."
                        else "Автообновление подписок выкл."
                    )
                    append(" · v${BuildConfig.VERSION_NAME}")
                },
                onClick = { currentCategory = SettingsCategory.UPDATES }
            )

            SettingsCategoryCard(
                icon = ClientyIcons.Protocol,
                title = "Сеть и обход блокировок",
                summary = buildString {
                    append("MTU ${settings.mtu} · ${settings.ipv6Mode.label}")
                    if (settings.tlsFragmentEnabled) append(" · Обход DPI")
                    if (settings.muxEnabled) append(" · Mux")
                },
                onClick = { currentCategory = SettingsCategory.NETWORK }
            )

            SettingsCategoryCard(
                icon = ClientyIcons.Settings,
                title = "Внешний вид",
                summary = buildString {
                    append(if (settings.useDynamicColor) "Material You" else settings.accentChoice.label)
                    append(" · ${settings.themeMode.label}")
                },
                onClick = { currentCategory = SettingsCategory.APPEARANCE }
            )

            SettingsCategoryCard(
                icon = ClientyIcons.Logs,
                title = "Журнал работы",
                summary = "События подключения, проверки задержки и ошибки",
                onClick = onOpenLogs
            )

            SettingsCategoryCard(
                icon = ClientyIcons.Export,
                title = "Резервная копия",
                summary = "Скопировать все серверы и настройки в буфер (JSON)",
                onClick = onExportBackup
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { currentCategory = SettingsCategory.ROOT },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ClientyIcons.ArrowBack,
                        contentDescription = "Назад",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = currentCategory.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = colorScheme.onBackground
                )
            }

            Surface(
                color = colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    when (currentCategory) {
                        SettingsCategory.TUNNEL -> {
                            val context = LocalContext.current
                            val powerManager = remember(context) {
                                context.getSystemService(PowerManager::class.java)
                            }
                            var isBatteryIgnored by remember {
                                mutableStateOf(powerManager.isIgnoringBatteryOptimizations(context.packageName))
                            }
                            SettingValueRow(
                                title = "Фоновая работа (без ограничений батареи)",
                                subtitle = "Запрещает системе выгружать VPN после блокировки экрана",
                                value = if (isBatteryIgnored) "Разрешено" else "Включить",
                                onClick = {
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
                                    isBatteryIgnored = powerManager.isIgnoringBatteryOptimizations(context.packageName)
                                },
                                icon = ClientyIcons.CpuWake
                            )
                            SettingValueRow(
                                title = "Режим перехвата трафика",
                                subtitle = settings.tunnelMode.summary,
                                value = settings.tunnelMode.label,
                                onClick = { showTunnelModeDialog = true },
                                icon = ClientyIcons.TunnelSwitch
                            )
                            SettingToggleRow(
                                title = "Включать после перезагрузки",
                                subtitle = "Автоматически запускает VPN при старте телефона",
                                checked = settings.autoConnectOnBoot,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(autoConnectOnBoot = v) } },
                                icon = ClientyIcons.BootStart
                            )
                            SettingToggleRow(
                                title = "Переподключать при смене сети",
                                subtitle = "Быстрый переход между Wi-Fi и мобильным интернетом",
                                checked = settings.reconnectOnNetworkChange,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(reconnectOnNetworkChange = v) } },
                                icon = ClientyIcons.NetworkSwitch
                            )
                            SettingToggleRow(
                                title = "Не усыплять в фоне",
                                subtitle = "Мешает системе остановить VPN при выключенном экране",
                                checked = settings.keepCpuAwake,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(keepCpuAwake = v) } },
                                icon = ClientyIcons.CpuWake
                            )
                            SettingToggleRow(
                                title = "Блокировать сеть без VPN",
                                subtitle = "Не пускает приложения в интернет при обрыве туннеля (Kill Switch)",
                                checked = settings.strictKillSwitch,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(strictKillSwitch = v) } },
                                icon = ClientyIcons.Lock
                            )
                            SettingToggleRow(
                                title = "Домашняя сеть напрямую",
                                subtitle = "Роутер, принтеры и адреса 192.168.x работают без VPN",
                                checked = settings.allowLanBypass,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(allowLanBypass = v) } },
                                icon = ClientyIcons.LanBypass
                            )
                            SettingToggleRow(
                                title = "Скорость в шторке уведомлений",
                                subtitle = "Показывать скачанный и отдаваемый трафик в уведомлении",
                                checked = settings.showTrafficInNotification,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showTrafficInNotification = v) } },
                                icon = ClientyIcons.TrafficNotif
                            )
                            SettingValueRow(
                                title = "Порты локального прокси",
                                subtitle = "Локальные SOCKS5 и HTTP порты на 127.0.0.1",
                                value = "${settings.localSocksPort} / ${settings.localHttpPort}",
                                onClick = { showPortsDialog = true },
                                icon = ClientyIcons.ProxyPort,
                                showDivider = false
                            )
                        }

                        SettingsCategory.UPDATES -> {
                            SettingToggleRow(
                                title = "Автообновление подписок",
                                subtitle = if (settings.autoUpdateSubscriptions) {
                                    "Включено — списки серверов обновляются каждые ${settings.subscriptionIntervalHours} ч."
                                } else {
                                    "Отключено — обновление только вручную"
                                },
                                checked = settings.autoUpdateSubscriptions,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(autoUpdateSubscriptions = v) } },
                                icon = ClientyIcons.Refresh
                            )
                            SettingValueRow(
                                title = "Интервал автообновления подписок",
                                subtitle = "Выберите период проверки или отключите",
                                value = if (settings.autoUpdateSubscriptions) "Каждые ${settings.subscriptionIntervalHours} ч." else "Отключено",
                                onClick = { showSubIntervalDialog = true },
                                icon = ClientyIcons.TimerSync
                            )
                            SettingToggleRow(
                                title = "Автопроверка обновлений программы",
                                subtitle = "Проверяет новые версии Clienty You на GitHub",
                                checked = settings.autoCheckAppUpdates,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(autoCheckAppUpdates = v) } },
                                icon = ClientyIcons.BootStart
                            )
                            val updateValueLabel = when (updateState) {
                                is AppUpdateState.Checking -> "Проверка..."
                                is AppUpdateState.Available -> "Скачать ${updateState.info.versionTag}"
                                is AppUpdateState.Downloading -> "Загрузка ${updateState.progressPct}%"
                                is AppUpdateState.ReadyToInstall -> "Установить"
                                is AppUpdateState.UpToDate -> "Актуальная (v${BuildConfig.VERSION_NAME})"
                                is AppUpdateState.Error -> "Повторить"
                                AppUpdateState.Idle -> "Проверить (v${BuildConfig.VERSION_NAME})"
                            }
                            SettingValueRow(
                                title = "Обновление Clienty You (GitHub)",
                                subtitle = "Скачивает новейший APK прямо из релизов GitHub",
                                value = updateValueLabel,
                                onClick = {
                                    when (updateState) {
                                        is AppUpdateState.Available,
                                        is AppUpdateState.ReadyToInstall -> onDownloadAndInstall()
                                        else -> onCheckUpdate()
                                    }
                                },
                                icon = ClientyIcons.Refresh,
                                showDivider = false
                            )
                        }

                        SettingsCategory.NETWORK -> {
                            SettingValueRow(
                                title = "Размер пакета (MTU)",
                                subtitle = "Рекомендуется 1280–1420 при нестабильной мобильной сети",
                                value = "${settings.mtu}",
                                onClick = { showMtuDialog = true },
                                icon = ClientyIcons.MtuFrame
                            )
                            SettingValueRow(
                                title = "Поддержка IPv6",
                                value = settings.ipv6Mode.label,
                                onClick = { showIpv6Dialog = true },
                                icon = ClientyIcons.Ipv6Stack
                            )
                            SettingToggleRow(
                                title = "Обход DPI (дробление TLS)",
                                subtitle = "Делит первый пакет HTTPS (${settings.tlsFragmentLength} байт · ${settings.tlsFragmentInterval} мс)",
                                checked = settings.tlsFragmentEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(tlsFragmentEnabled = v) } },
                                icon = ClientyIcons.TlsFragment
                            )
                            if (settings.tlsFragmentEnabled) {
                                SettingValueRow(
                                    title = "Параметры дробления TLS",
                                    value = "${settings.tlsFragmentLength} / ${settings.tlsFragmentInterval}",
                                    onClick = { showFragmentDialog = true },
                                    icon = ClientyIcons.TlsFragment
                                )
                            }
                            SettingToggleRow(
                                title = "Объединение соединений (Mux)",
                                subtitle = "${settings.muxProtocol} · до ${settings.muxMaxStreams} общих потоков",
                                checked = settings.muxEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(muxEnabled = v) } },
                                icon = ClientyIcons.MuxStreams
                            )
                            if (settings.muxEnabled) {
                                SettingValueRow(
                                    title = "Параметры объединения потоков",
                                    value = "${settings.muxProtocol} (${settings.muxMaxStreams})",
                                    onClick = { showMuxDialog = true },
                                    icon = ClientyIcons.MuxStreams
                                )
                            }
                            SettingToggleRow(
                                title = "Ускоренный старт TCP (Fast Open)",
                                subtitle = "Уменьшает задержку при открытии соединений",
                                checked = settings.tcpFastOpen,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(tcpFastOpen = v) } },
                                icon = ClientyIcons.FastOpen
                            )
                            SettingToggleRow(
                                title = "Распознавание сайтов (Sniffing)",
                                subtitle = "Нужно для правил по доменам и блокировки рекламы",
                                checked = settings.sniffingEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(sniffingEnabled = v) } },
                                icon = ClientyIcons.SniffInspect,
                                showDivider = false
                            )
                        }

                        SettingsCategory.APPEARANCE -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                SettingToggleRow(
                                    title = "Цвета системы (Material You)",
                                    subtitle = "Автоматически подбирает оттенки под обои Android",
                                    checked = settings.useDynamicColor,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(useDynamicColor = v) } },
                                    icon = ClientyIcons.PaletteTheme
                                )
                            }
                            SettingValueRow(
                                title = "Тема оформления",
                                value = settings.themeMode.label,
                                onClick = { showThemeDialog = true },
                                icon = ClientyIcons.PaletteTheme
                            )
                            if (!settings.useDynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                SettingValueRow(
                                    title = "Цвет акцента",
                                    value = settings.accentChoice.label,
                                    onClick = { showAccentDialog = true },
                                    icon = ClientyIcons.Edit
                                )
                            }
                            SettingValueRow(
                                title = "Единицы скорости",
                                value = settings.speedUnit.label,
                                onClick = {
                                    val next = if (settings.speedUnit == SpeedUnit.MBPS) SpeedUnit.MB_PER_SEC else SpeedUnit.MBPS
                                    onUpdateSettings { it.copy(speedUnit = next) }
                                },
                                icon = ClientyIcons.SpeedUnitIcon
                            )
                            SettingToggleRow(
                                title = "Компактный список узлов",
                                subtitle = "Меньше вертикальных отступов в списке серверов",
                                checked = settings.compactNodeList,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(compactNodeList = v) } },
                                icon = ClientyIcons.ListCompact,
                                showDivider = false
                            )
                        }

                        SettingsCategory.ROOT -> {}
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showSubIntervalDialog) {
        OptionChoiceDialog(
            title = "Интервал обновления подписок",
            options = listOf(
                "Каждый час" to 1,
                "Каждые 3 часа" to 3,
                "Каждые 6 часов" to 6,
                "Каждые 12 часов" to 12,
                "Раз в сутки (24 ч)" to 24,
                "Отключено" to 0
            ),
            selected = if (settings.autoUpdateSubscriptions) settings.subscriptionIntervalHours else 0,
            onSelect = { hours ->
                onUpdateSettings {
                    if (hours <= 0) it.copy(autoUpdateSubscriptions = false)
                    else it.copy(autoUpdateSubscriptions = true, subscriptionIntervalHours = hours)
                }
                showSubIntervalDialog = false
            },
            onDismiss = { showSubIntervalDialog = false }
        )
    }

    if (showTunnelModeDialog) {
        OptionChoiceDialog(
            title = "Режим работы",
            options = TunnelMode.entries.map { it.label to it },
            selected = settings.tunnelMode,
            onSelect = { mode ->
                onUpdateSettings { it.copy(tunnelMode = mode) }
                showTunnelModeDialog = false
            },
            onDismiss = { showTunnelModeDialog = false }
        )
    }

    if (showIpv6Dialog) {
        OptionChoiceDialog(
            title = "Стек IPv6",
            options = Ipv6Mode.entries.map { it.label to it },
            selected = settings.ipv6Mode,
            onSelect = { mode ->
                onUpdateSettings { it.copy(ipv6Mode = mode) }
                showIpv6Dialog = false
            },
            onDismiss = { showIpv6Dialog = false }
        )
    }

    if (showThemeDialog) {
        OptionChoiceDialog(
            title = "Режим темы",
            options = ThemeMode.entries.map { it.label to it },
            selected = settings.themeMode,
            onSelect = { mode ->
                onUpdateSettings { it.copy(themeMode = mode) }
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAccentDialog) {
        OptionChoiceDialog(
            title = "Акцентный цвет",
            options = AccentChoice.entries.map { it.label to it },
            selected = settings.accentChoice,
            onSelect = { choice ->
                onUpdateSettings { it.copy(accentChoice = choice) }
                showAccentDialog = false
            },
            onDismiss = { showAccentDialog = false }
        )
    }

    if (showMtuDialog) {
        NumberInputDialog(
            title = "MTU интерфейса (1200–1500)",
            initial = settings.mtu.toString(),
            presets = listOf("1280", "1380", "1400", "1420", "1500"),
            onConfirm = { raw ->
                val mtu = raw.toIntOrNull()?.coerceIn(1200, 1500) ?: 1400
                onUpdateSettings { it.copy(mtu = mtu) }
                showMtuDialog = false
            },
            onDismiss = { showMtuDialog = false }
        )
    }

    if (showPortsDialog) {
        DualFieldDialog(
            title = "Локальные порты",
            labelA = "SOCKS5 порт",
            initialA = settings.localSocksPort.toString(),
            labelB = "HTTP порт",
            initialB = settings.localHttpPort.toString(),
            numeric = true,
            onConfirm = { a, b ->
                onUpdateSettings {
                    it.copy(
                        localSocksPort = a.toIntOrNull()?.coerceIn(1024, 65535) ?: 10808,
                        localHttpPort = b.toIntOrNull()?.coerceIn(1024, 65535) ?: 10809
                    )
                }
                showPortsDialog = false
            },
            onDismiss = { showPortsDialog = false }
        )
    }

    if (showFragmentDialog) {
        DualFieldDialog(
            title = "TLS ClientHello Fragment",
            labelA = "Длина фрагмента (байт)",
            initialA = settings.tlsFragmentLength,
            labelB = "Интервал (мс)",
            initialB = settings.tlsFragmentInterval,
            numeric = false,
            onConfirm = { a, b ->
                onUpdateSettings {
                    it.copy(
                        tlsFragmentLength = a.ifBlank { "10-30" },
                        tlsFragmentInterval = b.ifBlank { "10-20" }
                    )
                }
                showFragmentDialog = false
            },
            onDismiss = { showFragmentDialog = false }
        )
    }

    if (showMuxDialog) {
        DualFieldDialog(
            title = "Sing-Mux параметры",
            labelA = "Протокол (h2mux / smux / yamux)",
            initialA = settings.muxProtocol,
            labelB = "Макс. потоков",
            initialB = settings.muxMaxStreams.toString(),
            numeric = false,
            onConfirm = { a, b ->
                onUpdateSettings {
                    it.copy(
                        muxProtocol = a.ifBlank { "h2mux" },
                        muxMaxStreams = b.toIntOrNull()?.coerceIn(1, 64) ?: 8
                    )
                }
                showMuxDialog = false
            },
            onDismiss = { showMuxDialog = false }
        )
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = ClientyIcons.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun <T> OptionChoiceDialog(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (label, value) ->
                    val isSelected = value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = isSelected, onClick = { onSelect(value) })
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

@Composable
private fun NumberInputDialog(
    title: String,
    initial: String,
    presets: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p ->
                        FilterChip(
                            selected = text == p,
                            onClick = { text = p },
                            label = { Text(p) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            EditorialButton(label = "Применить", primary = true, onClick = { onConfirm(text) })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun DualFieldDialog(
    title: String,
    labelA: String,
    initialA: String,
    labelB: String,
    initialB: String,
    numeric: Boolean,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var valA by remember { mutableStateOf(initialA) }
    var valB by remember { mutableStateOf(initialB) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = valA,
                    onValueChange = { valA = if (numeric) it.filter(Char::isDigit) else it },
                    label = { Text(labelA) },
                    keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = valB,
                    onValueChange = { valB = if (numeric) it.filter(Char::isDigit) else it },
                    label = { Text(labelB) },
                    keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            EditorialButton(label = "Сохранить", primary = true, onClick = { onConfirm(valA, valB) })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
