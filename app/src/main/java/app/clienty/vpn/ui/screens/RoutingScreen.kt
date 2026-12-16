package app.clienty.vpn.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import app.clienty.vpn.service.RoutingLists
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clienty.vpn.data.model.AppSplitMode
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.DnsMode
import app.clienty.vpn.data.model.RoutingMode
import app.clienty.vpn.data.model.RoutingRule
import app.clienty.vpn.data.model.RuleAction
import app.clienty.vpn.data.model.RuleMatchType
import app.clienty.vpn.service.InstalledAppInfo
import app.clienty.vpn.ui.components.EditorialButton
import app.clienty.vpn.ui.components.EditorialSectionHeader
import app.clienty.vpn.ui.components.HairlineDivider
import app.clienty.vpn.ui.components.SettingToggleRow
import app.clienty.vpn.ui.components.TechnicalTag
import app.clienty.vpn.ui.icons.ClientyIcons
import app.clienty.vpn.ui.theme.LocalClientyPalette

@Composable
fun RoutingScreen(
    settings: ClientySettings,
    installedApps: List<InstalledAppInfo>,
    onLoadApps: () -> Unit,
    onSetRoutingMode: (RoutingMode) -> Unit,
    onSetAppSplitMode: (AppSplitMode) -> Unit,
    onToggleSplitApp: (String) -> Unit,
    onAddRule: (RoutingRule) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSetDnsMode: (DnsMode) -> Unit,
    onUpdateSettings: ((ClientySettings) -> ClientySettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var activeTab by remember { mutableIntStateOf(0) }
    var ruleAction by remember { mutableStateOf(RuleAction.DIRECT) }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        if (activeTab == 1) onLoadApps()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = "ПОЛИТИКА ТРАФИКА",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Маршруты и DNS",
                style = MaterialTheme.typography.displayMedium,
                color = colorScheme.onBackground
            )
        }

        // Material 3 Segmented Button Row
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            listOf("Маршруты", "Программы", "DNS").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (activeTab) {
            0 -> RoutingRulesTab(
                settings = settings,
                onSetRoutingMode = onSetRoutingMode,
                onOpenAddRule = { ruleAction = it; showAddRuleDialog = true },
                onToggleRule = onToggleRule,
                onDeleteRule = onDeleteRule,
                onUpdateSettings = onUpdateSettings
            )
            1 -> AppSplitTunnelTab(
                settings = settings,
                installedApps = installedApps,
                onSetAppSplitMode = onSetAppSplitMode,
                onToggleSplitApp = onToggleSplitApp,
                onUpdateSettings = onUpdateSettings
            )
            else -> DnsFilteringTab(
                settings = settings,
                onSetDnsMode = onSetDnsMode,
                onUpdateSettings = onUpdateSettings
            )
        }
    }

    if (showAddRuleDialog) {
        AddRuleDialog(
            initialAction = ruleAction,
            onDismiss = { showAddRuleDialog = false },
            onAdd = {
                onAddRule(it)
                showAddRuleDialog = false
            }
        )
    }
}

@Composable
private fun RoutingRulesTab(
    settings: ClientySettings,
    onSetRoutingMode: (RoutingMode) -> Unit,
    onOpenAddRule: (RuleAction) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onUpdateSettings: ((ClientySettings) -> ClientySettings) -> Unit
) {
    val palette = LocalClientyPalette.current
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        EditorialSectionHeader(index = "01", title = "Базовая стратегия")

        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column {
                RoutingMode.entries.forEachIndexed { idx, mode ->
                    val selected = settings.routingMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetRoutingMode(mode) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSetRoutingMode(mode) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (idx < RoutingMode.entries.lastIndex) {
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        EditorialSectionHeader(index = "02", title = "Правила маршрутов")
        Text("Первое совпадение имеет приоритет. Переподключите VPN после изменений.",
            modifier = Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(RuleAction.DIRECT to "Напрямую", RuleAction.PROXY to "Прокси", RuleAction.BLOCK to "Блокировать").forEach { (action, title) ->
                Column(modifier = Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colorScheme.onSurface)
                    TextButton(onClick = { onOpenAddRule(action) }) { Text("+ Правило") }
                    settings.customRules.filter { it.action == action }.forEach { rule ->
                        Surface(color = colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(rule.pattern, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                Text(rule.matchType.label, style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                                Text("Приоритет ${settings.customRules.indexOf(rule) + 1}", style = MaterialTheme.typography.labelSmall)
                                Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule.id) })
                                Row {
                                    listOf(-1 to "↑", 1 to "↓").forEach { (delta, label) ->
                                        TextButton(onClick = {
                                            onUpdateSettings { current ->
                                                val list = current.customRules.toMutableList()
                                                val from = list.indexOfFirst { it.id == rule.id }
                                                val to = from + delta
                                                if (from >= 0 && to in list.indices) {
                                                    val item = list.removeAt(from)
                                                    list.add(to, item)
                                                }
                                                current.copy(customRules = list)
                                            }
                                        }) { Text(label) }
                                    }
                                }
                                TextButton(onClick = { onDeleteRule(rule.id) }) { Text("Удалить") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSplitTunnelTab(
    settings: ClientySettings,
    installedApps: List<InstalledAppInfo>,
    onSetAppSplitMode: (AppSplitMode) -> Unit,
    onToggleSplitApp: (String) -> Unit,
    onUpdateSettings: ((ClientySettings) -> ClientySettings) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }

    val filtered = remember(installedApps, query, showSystem) {
        installedApps.filter { app ->
            (showSystem || !app.isSystem) &&
                (query.isBlank() ||
                    app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column {
                AppSplitMode.entries.forEachIndexed { idx, mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetAppSplitMode(mode) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.appSplitMode == mode,
                            onClick = { onSetAppSplitMode(mode) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                    }
                    if (idx < AppSplitMode.entries.lastIndex) {
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        SettingToggleRow(
            title = "Обход системных Push-уведомлений",
            subtitle = "Уменьшает задержку доставки FCM при строгих правилах",
            checked = settings.bypassSystemPush,
            onCheckedChange = { checked -> onUpdateSettings { it.copy(bypassSystemPush = checked) } },
            icon = ClientyIcons.TrafficNotif,
            showDivider = false
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Пакет или название...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilterChip(
                selected = showSystem,
                onClick = { showSystem = !showSystem },
                label = { Text("Системные") },
                shape = RoundedCornerShape(12.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                val checked = app.packageName in settings.splitAppPackages
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSplitApp(app.packageName) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = checked,
                            onCheckedChange = { onToggleSplitApp(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DnsFilteringTab(
    settings: ClientySettings,
    onSetDnsMode: (DnsMode) -> Unit,
    onUpdateSettings: ((ClientySettings) -> ClientySettings) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var primaryInput by remember(settings.primaryDns) { mutableStateOf(settings.primaryDns) }
    var fallbackInput by remember(settings.fallbackDns) { mutableStateOf(settings.fallbackDns) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        EditorialSectionHeader(index = "01", title = "Протокол резолвинга DNS")

        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column {
                DnsMode.entries.forEachIndexed { idx, mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetDnsMode(mode) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.dnsMode == mode,
                            onClick = { onSetDnsMode(mode) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                    }
                    if (idx < DnsMode.entries.lastIndex) {
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = primaryInput,
                onValueChange = { primaryInput = it },
                label = { Text("Основной DNS (через туннель)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = fallbackInput,
                onValueChange = { fallbackInput = it },
                label = { Text("Резервный / Direct DNS") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Quad9" to "https://dns.quad9.net/dns-query",
                    "Cloudflare" to "https://cloudflare-dns.com/dns-query",
                    "AdGuard" to "https://dns.adguard-dns.com/dns-query"
                ).forEach { (label, url) ->
                    FilterChip(
                        selected = primaryInput == url,
                        onClick = {
                            primaryInput = url
                            onUpdateSettings { it.copy(primaryDns = url, dnsMode = DnsMode.DOH) }
                        },
                        label = { Text(label) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
            EditorialButton(
                label = "Сохранить DNS",
                primary = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onUpdateSettings {
                        it.copy(
                            primaryDns = primaryInput.trim(),
                            fallbackDns = fallbackInput.trim()
                        )
                    }
                }
            )
        }

        EditorialSectionHeader(index = "02", title = "Фильтрация и перехват")

        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column {
                SettingToggleRow(
                    title = "Локальный перехват DNS (порт 53)",
                    subtitle = "Направляет системные UDP:53 запросы в шифрованный резолвер",
                    checked = settings.interceptDnsPort53,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(interceptDnsPort53 = v) } },
                    icon = ClientyIcons.Dns
                )
                SettingToggleRow(
                    title = "FakeDNS (пул 198.18.0.0/15)",
                    subtitle = "Мгновенная выдача синтетических IP без задержки удаленного DNS",
                    checked = settings.fakeDnsEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(fakeDnsEnabled = v) } },
                    icon = ClientyIcons.FastOpen
                )
                SettingToggleRow(
                    title = "Блокировка рекламы (GeoSite)",
                    subtitle = "Отбрасывает запросы к рекламным доменам на уровне DNS",
                    checked = settings.adBlockEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(adBlockEnabled = v) } },
                    icon = ClientyIcons.Lock
                )
                SettingToggleRow(
                    title = "Блокировка трекеров и телеметрии",
                    subtitle = "Фильтрация доменов аналитики приложений",
                    checked = settings.trackerBlockEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(trackerBlockEnabled = v) } },
                    icon = ClientyIcons.SniffInspect,
                    showDivider = false
                )
            }
        }
    }
}

@Composable
private fun AddRuleDialog(
    initialAction: RuleAction,
    onDismiss: () -> Unit,
    onAdd: (RoutingRule) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var pattern by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var matchType by remember { mutableStateOf(RuleMatchType.DOMAIN_SUFFIX) }
    var action by remember { mutableStateOf(initialAction) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            matchType = RuleMatchType.LIST; pattern = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Новое правило маршрута",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ТИП СОВПАДЕНИЯ", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RuleMatchType.entries.forEach { t ->
                        FilterChip(selected = matchType == t, onClick = { matchType = t }, label = { Text(t.label) })
                    }
                }
                Text("ДЕЙСТВИЕ", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    RuleAction.entries.forEachIndexed { idx, a ->
                        SegmentedButton(
                            selected = action == a,
                            onClick = { action = a },
                            shape = SegmentedButtonDefaults.itemShape(idx, RuleAction.entries.size),
                            label = { Text(a.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("domain:, geoip:, list: или шаблон") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) }) { Text("Выбрать TXT") }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Комментарий (опционально)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            EditorialButton(
                label = "Добавить",
                primary = true,
                onClick = {
                    if (pattern.isNotBlank()) {
                        onAdd(
                            RoutingLists.parse(pattern, matchType, action).copy(note = note.trim())
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
