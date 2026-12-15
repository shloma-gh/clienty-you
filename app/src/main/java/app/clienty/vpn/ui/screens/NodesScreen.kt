@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.clienty.vpn.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.clienty.vpn.data.parser.AmneziaConfigParser
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.clienty.vpn.data.model.ProtocolType
import app.clienty.vpn.data.model.SecurityLayer
import app.clienty.vpn.data.model.TransportType
import app.clienty.vpn.data.model.VpnNode
import app.clienty.vpn.data.model.VpnSubscription
import app.clienty.vpn.data.parser.UriConfigParser
import app.clienty.vpn.ui.components.EditorialButton
import app.clienty.vpn.ui.components.HairlineDivider
import app.clienty.vpn.ui.icons.ClientyIcons
import app.clienty.vpn.ui.theme.LocalClientyPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class NodeFolderGroup(
    val key: String,
    val title: String,
    val subscription: VpnSubscription?,
    val nodes: List<VpnNode>
)

@Composable
fun NodesScreen(
    nodes: List<VpnNode>,
    subscriptions: List<VpnSubscription>,
    selectedNodeId: String,
    compactMode: Boolean,
    isPingingAll: Boolean,
    isRefreshingSubscriptions: Boolean,
    onSelectNode: (String) -> Unit,
    onSaveNode: (VpnNode) -> Unit,
    onDeleteNode: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onPingNode: (VpnNode) -> Unit,
    onPingAll: () -> Unit,
    onImportText: (String) -> Int,
    onAddSubscription: (String, String) -> Unit,
    onRefreshSubscription: (VpnSubscription) -> Unit,
    onRefreshAllSubscriptions: () -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onRenameSubscription: (VpnSubscription, String) -> Unit,
    onReadClipboard: () -> String,
    onCompileConfig: (VpnNode) -> String,
    onCopyText: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalClientyPalette.current
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    var protocolFilter by remember { mutableStateOf<ProtocolType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNode by remember { mutableStateOf<VpnNode?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSubscriptionsDialog by remember { mutableStateOf(false) }
    var inspectingNode by remember { mutableStateOf<VpnNode?>(null) }
    var menuNode by remember { mutableStateOf<VpnNode?>(null) }
    var menuSub by remember { mutableStateOf<VpnSubscription?>(null) }
    var renameSub by remember { mutableStateOf<VpnSubscription?>(null) }
    var deleteSub by remember { mutableStateOf<VpnSubscription?>(null) }

    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

    val availableProtocols = remember(nodes) {
        nodes.map { it.protocol }.distinct()
    }

    val filteredNodes = remember(nodes, protocolFilter, searchQuery) {
        nodes.filter { node ->
            val matchesProtocol = protocolFilter == null || node.protocol == protocolFilter
            val matchesQuery = searchQuery.isBlank() ||
                node.name.contains(searchQuery, ignoreCase = true) ||
                node.host.contains(searchQuery, ignoreCase = true) ||
                node.countryCode.contains(searchQuery, ignoreCase = true) ||
                node.subscriptionName.contains(searchQuery, ignoreCase = true)
            matchesProtocol && matchesQuery
        }
    }

    val folders = remember(filteredNodes, subscriptions) {
        val subById = subscriptions.associateBy { it.id }
        val result = mutableListOf<NodeFolderGroup>()

        subscriptions.forEach { sub ->
            val subNodes = filteredNodes.filter { it.subscriptionId == sub.id }
            if (subNodes.isNotEmpty() || (searchQuery.isBlank() && protocolFilter == null)) {
                result.add(
                    NodeFolderGroup(
                        key = "sub:${sub.id}",
                        title = sub.name.ifBlank { "Подписка" },
                        subscription = sub,
                        nodes = subNodes
                    )
                )
            }
        }

        val knownSubIds = subById.keys
        val localNodes = filteredNodes.filter { it.subscriptionId == null || it.subscriptionId !in knownSubIds }
        if (localNodes.isNotEmpty()) {
            result.add(
                NodeFolderGroup(
                    key = "local",
                    title = "Локальные профили",
                    subscription = null,
                    nodes = localNodes
                )
            )
        }
        result
    }

    fun openVpnBot() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/vpnarbuzbot")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Узлы",
                    style = MaterialTheme.typography.displayMedium,
                    color = colorScheme.onBackground
                )
                if (nodes.isNotEmpty() || subscriptions.isNotEmpty()) {
                    Text(
                        text = "Подписок: ${subscriptions.size} · Узлов: ${nodes.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.clickable { showSubscriptionsDialog = true }
                ) {
                    Text(
                        text = "Добавить URL",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = { showImportDialog = true },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ClientyIcons.Clipboard,
                        contentDescription = "Импорт URI",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledIconButton(
                    onClick = {
                        editingNode = VpnNode(
                            id = UUID.randomUUID().toString(),
                            name = "Новый узел",
                            countryCode = "DE",
                            city = "",
                            host = "",
                            port = 443,
                            protocol = ProtocolType.VLESS,
                            security = SecurityLayer.REALITY
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = ClientyIcons.Plus,
                        contentDescription = "Создать профиль",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (nodes.isEmpty() && subscriptions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Список узлов пуст",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Добавьте подписку или отдельный профиль. Поддерживаются VLESS, XHTTP, mKCP, VMess, Trojan, Shadowsocks 2022, Hysteria 2 (+Salamander), WireGuard, WARP и MASQUE.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        EditorialButton(
                            label = "Добавить подписку (URL)",
                            primary = true,
                            icon = ClientyIcons.Clipboard,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { showSubscriptionsDialog = true }
                        )
                        EditorialButton(
                            label = "Вставить ссылку / буфер",
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { showImportDialog = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                BuyVpnBotBanner(
                    onBuyClick = ::openVpnBot,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        } else {
            if (nodes.size > 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Поиск...") },
                        leadingIcon = {
                            Icon(
                                imageVector = ClientyIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        color = colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .clickable(enabled = !isPingingAll, onClick = onPingAll)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = ClientyIcons.Ping,
                                contentDescription = "Пинг",
                                tint = if (isPingingAll) colorScheme.primary else colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPingingAll) "..." else "Пинг",
                                style = MaterialTheme.typography.labelLarge,
                                color = colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            if (availableProtocols.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = protocolFilter == null,
                        onClick = { protocolFilter = null },
                        label = { Text("Все") },
                        shape = RoundedCornerShape(12.dp)
                    )
                    availableProtocols.forEach { protocol ->
                        FilterChip(
                            selected = protocolFilter == protocol,
                            onClick = { protocolFilter = protocol },
                            label = { Text(protocol.shortCode) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                folders.forEach { folder ->
                    item(key = folder.key) {
                        val isExpanded = expandedFolders[folder.key] ?: true
                        SubscriptionFolderBlock(
                            folder = folder,
                            isExpanded = isExpanded,
                            selectedNodeId = selectedNodeId,
                            compactMode = compactMode,
                            isRefreshing = isRefreshingSubscriptions,
                            statusConnectedColor = palette.statusConnected,
                            statusWarningColor = palette.statusWarning,
                            onToggleExpand = { expandedFolders[folder.key] = !isExpanded },
                            onRefreshSub = { sub -> onRefreshSubscription(sub) },
                            onSubMenu = { menuSub = it },
                            onSelectNode = onSelectNode,
                            onPingNode = onPingNode,
                            onOpenMenu = { menuNode = it }
                        )
                    }
                }

                item(key = "buy_vpn_footer") {
                    BuyVpnBotBanner(
                        onBuyClick = ::openVpnBot,
                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                    )
                }
            }
        }
    }

    menuSub?.let { sub ->
        AlertDialog(
            onDismissRequest = { menuSub = null },
            title = { Text(sub.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NodeActionItem(label = "Обновить подписку", onClick = {
                        menuSub = null
                        if (!isRefreshingSubscriptions) onRefreshSubscription(sub)
                    })
                    NodeActionItem(label = "Копировать URL", onClick = {
                        onCopyText("URL подписки", sub.url)
                        menuSub = null
                    })
                    NodeActionItem(label = "Переименовать", onClick = { renameSub = sub; menuSub = null })
                    NodeActionItem(label = "Удалить подписку", isDestructive = true, onClick = { deleteSub = sub; menuSub = null })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { menuSub = null }) { Text("Закрыть") } }
        )
    }
    renameSub?.let { sub ->
        var name by remember(sub.id) { mutableStateOf(sub.name) }
        AlertDialog(
            onDismissRequest = { renameSub = null },
            title = { Text("Название подписки") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                if (name.isNotBlank()) { onRenameSubscription(sub, name.trim()); renameSub = null }
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { renameSub = null }) { Text("Отмена") } }
        )
    }
    deleteSub?.let { sub ->
        AlertDialog(
            onDismissRequest = { deleteSub = null },
            title = { Text("Удалить подписку?") },
            text = { Text("«${sub.name}» и её узлы будут удалены.") },
            confirmButton = { TextButton(onClick = { onDeleteSubscription(sub.id); deleteSub = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleteSub = null }) { Text("Отмена") } }
        )
    }
    menuNode?.let { node ->
        AlertDialog(
            onDismissRequest = { menuNode = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NodeActionItem(
                        label = if (node.isPinned) "Открепить с главного экрана" else "Закрепить на главном экране",
                        onClick = {
                            onTogglePin(node.id)
                            menuNode = null
                        }
                    )
                    NodeActionItem(
                        label = "Проверить задержку (TCP Ping)",
                        onClick = {
                            onPingNode(node)
                            menuNode = null
                        }
                    )
                    NodeActionItem(
                        label = "Редактировать параметры",
                        onClick = {
                            editingNode = node
                            menuNode = null
                        }
                    )
                    NodeActionItem(
                        label = "Просмотр JSON и URI ссылки",
                        onClick = {
                            inspectingNode = node
                            menuNode = null
                        }
                    )
                    NodeActionItem(
                        label = "Копировать профиль",
                        onClick = {
                            onCopyText("Профиль", UriConfigParser.exportToUri(node))
                            menuNode = null
                        }
                    )
                    NodeActionItem(
                        label = "Удалить профиль",
                        isDestructive = true,
                        onClick = {
                            onDeleteNode(node.id)
                            menuNode = null
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { menuNode = null }) {
                    Text("Закрыть")
                }
            }
        )
    }

    if (showImportDialog) {
        ImportUriDialog(
            initialClipboard = onReadClipboard(),
            onDismiss = { showImportDialog = false },
            onImportUri = { text ->
                val count = onImportText(text)
                if (count > 0) showImportDialog = false
            },
            onAddSubscription = { name, url ->
                onAddSubscription(name, url)
                showImportDialog = false
            }
        )
    }

    if (showSubscriptionsDialog) {
        SubscriptionsDialog(
            subscriptions = emptyList(),
            isRefreshing = isRefreshingSubscriptions,
            initialClipboardUrl = onReadClipboard().let {
                val t = it.trim()
                if (t.startsWith("https://", true) || t.startsWith("http://", true)) t else ""
            },
            onAddSubscription = onAddSubscription,
            onRefreshOne = onRefreshSubscription,
            onRefreshAll = onRefreshAllSubscriptions,
            onDelete = onDeleteSubscription,
            onDismiss = { showSubscriptionsDialog = false }
        )
    }

    editingNode?.let { draft ->
        NodeEditorDialog(
            initial = draft,
            onDismiss = { editingNode = null },
            onSave = { updated ->
                onSaveNode(updated)
                editingNode = null
            }
        )
    }

    inspectingNode?.let { node ->
        NodeConfigInspectDialog(
            node = node,
            compiledJson = onCompileConfig(node),
            exportedUri = UriConfigParser.exportToUri(node),
            onCopy = onCopyText,
            onDismiss = { inspectingNode = null }
        )
    }
}

@Composable
private fun SubscriptionFolderBlock(
    folder: NodeFolderGroup,
    isExpanded: Boolean,
    selectedNodeId: String,
    compactMode: Boolean,
    isRefreshing: Boolean,
    statusConnectedColor: androidx.compose.ui.graphics.Color,
    statusWarningColor: androidx.compose.ui.graphics.Color,
    onToggleExpand: () -> Unit,
    onRefreshSub: (VpnSubscription) -> Unit,
    onSubMenu: (VpnSubscription) -> Unit,
    onSelectNode: (String) -> Unit,
    onPingNode: (VpnNode) -> Unit,
    onOpenMenu: (VpnNode) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val sub = folder.subscription

    Surface(
        color = colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Folder Header with Subscription Title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = onToggleExpand, onLongClick = { if (sub != null) onSubMenu(sub) })
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ClientyIcons.Folder,
                            contentDescription = null,
                            tint = colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colorScheme.onSurface
                    )
                    val quotaText = if (sub?.totalBytes != null && sub.totalBytes > 0L) {
                        val used = (sub.uploadBytes ?: 0L) + (sub.downloadBytes ?: 0L)
                        " · ${formatSubBytes(used)} / ${formatSubBytes(sub.totalBytes)}"
                    } else {
                        ""
                    }
                    Text(
                        text = "Серверов: ${folder.nodes.size}$quotaText",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                if (sub != null) {
                    Surface(
                        color = colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable(enabled = !isRefreshing) { onRefreshSub(sub) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = ClientyIcons.Refresh,
                                contentDescription = "Обновить подписку",
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRefreshing) "..." else "Обновить",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Text(
                    text = if (isExpanded) "Скрыть" else "Открыть",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.primary
                )
            }

            if (isExpanded && folder.nodes.isNotEmpty()) {
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folder.nodes.forEach { node ->
                        val isSelected = node.id == selectedNodeId
                        Surface(
                            color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = if (isSelected) BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(onClick = { onSelectNode(node.id) }, onLongClick = { onOpenMenu(node) })
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 14.dp,
                                        vertical = if (compactMode) 10.dp else 13.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (isSelected) colorScheme.primary else colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = node.countryCode,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = node.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${node.protocol.label} · ${node.host}:${node.port}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = node.lastLatencyMs?.let { "$it мс" } ?: "Пинг",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            node.lastLatencyMs == null -> colorScheme.primary
                                            node.lastLatencyMs < 80 -> statusConnectedColor
                                            node.lastLatencyMs < 180 -> statusWarningColor
                                            else -> colorScheme.error
                                        },
                                        modifier = Modifier.clickable { onPingNode(node) }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Опции",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.clickable { onOpenMenu(node) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyVpnBotBanner(
    onBuyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Нет VPN?",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Купи в t.me/vpnarbuzbot",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            EditorialButton(
                label = "Купить",
                primary = true,
                icon = ClientyIcons.ExternalLink,
                height = 40.dp,
                onClick = onBuyClick
            )
        }
    }
}

@Composable
private fun NodeActionItem(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (isDestructive) colorScheme.error else colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun ImportUriDialog(
    initialClipboard: String,
    onDismiss: () -> Unit,
    onImportUri: (String) -> Unit,
    onAddSubscription: (String, String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val trimmedClip = remember(initialClipboard) { initialClipboard.trim() }
    val looksLikeUrl = remember(trimmedClip) {
        (trimmedClip.startsWith("https://", true) || trimmedClip.startsWith("http://", true)) &&
            !trimmedClip.contains('\n')
    }
    var mode by remember { mutableStateOf(if (looksLikeUrl) 1 else 0) }
    var input by remember { mutableStateOf(initialClipboard) }
    var subName by remember { mutableStateOf("") }
    var subUrl by remember { mutableStateOf(if (looksLikeUrl) trimmedClip else "") }
    val context = LocalContext.current
    var fileError by remember { mutableStateOf<String?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)!!.use { stream ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = stream.read(buf)
                        if (n < 0) break
                        require(out.size() + n <= 2 * 1024 * 1024) { "Файл слишком большой (максимум 2 МБ)" }
                        out.write(buf, 0, n)
                    }
                    val bytes = out.toByteArray()
                    if (bytes.size > 6 && (bytes[4].toInt() and 15) == 8 && bytes[0] == 0.toByte())
                        "vpn://" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
                    else out.toString("UTF-8").removePrefix("\uFEFF")
                }
            }.onSuccess { input = it; mode = 0; fileError = null }
                .onFailure { fileError = it.localizedMessage ?: "Не удалось прочитать файл" }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Импорт профилей",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        label = { Text("Ключ / INI", maxLines = 1) }
                    )
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        label = { Text("URL подписки", maxLines = 1) }
                    )
                }

                if (mode == 0) {
                    TextButton(onClick = { filePicker.launch(arrayOf("*/*")) }) { Text("Открыть файл .conf / .vpn / .json") }
                    fileError?.let { Text(it, color = colorScheme.error) }
                    Text(
                        text = "Amnezia vpn://, AmneziaWG / WireGuard .conf, VLESS, VMess, Trojan, Shadowsocks, Hysteria 2, WARP или Base64.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = subName,
                        onValueChange = { subName = it },
                        label = { Text("Название (подхватится само, если пусто)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subUrl,
                        onValueChange = { subUrl = it },
                        label = { Text("URL подписки (https://...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            EditorialButton(
                label = if (mode == 0) "Импорт" else "Загрузить",
                primary = true,
                onClick = {
                    if (mode == 0) onImportUri(input)
                    else if (subUrl.isNotBlank()) onAddSubscription(subName, subUrl)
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

@Composable
private fun SubscriptionsDialog(
    subscriptions: List<VpnSubscription>,
    isRefreshing: Boolean,
    initialClipboardUrl: String,
    onAddSubscription: (String, String) -> Unit,
    onRefreshOne: (VpnSubscription) -> Unit,
    onRefreshAll: () -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf(initialClipboardUrl) }
    val dateFormat = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Добавить подписку",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colorScheme.onSurface
                )
                if (subscriptions.isNotEmpty()) {
                    Text(
                        text = if (isRefreshing) "Обновление..." else "Обновить все",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.primary,
                        modifier = Modifier.clickable(enabled = !isRefreshing, onClick = onRefreshAll)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Название (подхватится само)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newUrl,
                            onValueChange = { newUrl = it },
                            label = { Text("URL (https://...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        EditorialButton(
                            label = if (isRefreshing) "Загрузка..." else "Добавить и загрузить",
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (!isRefreshing && newUrl.isNotBlank()) {
                                    onAddSubscription(newName, newUrl)
                                    newName = ""
                                    newUrl = ""
                                }
                            }
                        )
                    }
                }

                if (subscriptions.isEmpty()) {
                    Text(
                        text = "Подписок пока нет. Если название не заполнено, оно автоматически подтянется из заголовков подписки.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    subscriptions.forEach { sub ->
                        Surface(
                            color = colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = "Узлов: ${sub.nodeCount} · Обновлено: ${
                                        if (sub.lastUpdatedEpochMs > 0L) dateFormat.format(Date(sub.lastUpdatedEpochMs))
                                        else "—"
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                val usedBytes = (sub.uploadBytes ?: 0L) + (sub.downloadBytes ?: 0L)
                                if (sub.totalBytes != null && sub.totalBytes > 0L) {
                                    Text(
                                        text = "Трафик: ${formatSubBytes(usedBytes)} / ${formatSubBytes(sub.totalBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.primary
                                    )
                                }
                                if (!sub.lastError.isNullOrBlank()) {
                                    Text(
                                        text = sub.lastError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.error
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Обновить",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.primary,
                                        modifier = Modifier.clickable(enabled = !isRefreshing) {
                                            onRefreshOne(sub)
                                        }
                                    )
                                    Text(
                                        text = "Удалить",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.error,
                                        modifier = Modifier.clickable { onDelete(sub.id) }
                                    )
                                }
                            }
                        }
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

private fun formatSubBytes(bytes: Long): String = when {
    bytes < 1024L * 1024L -> "${bytes / 1024L} КБ"
    bytes < 1024L * 1024L * 1024L -> String.format("%.1f МБ", bytes / (1024.0 * 1024.0))
    else -> String.format("%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0))
}

@Composable
private fun NodeEditorDialog(
    initial: VpnNode,
    onDismiss: () -> Unit,
    onSave: (VpnNode) -> Unit
) {
    if (initial.wireGuardConfig.isNotBlank()) {
        var text by remember { mutableStateOf(initial.wireGuardConfig) }
        var title by remember { mutableStateOf(initial.name) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(onDismissRequest = onDismiss,
            title = { Text("Профиль Amnezia / WireGuard") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") })
                OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 6, maxLines = 14)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton(onClick = {
                val parsed = AmneziaConfigParser.parse(text).singleOrNull()
                if (parsed == null) error = "Некорректный конфиг AmneziaWG / WireGuard"
                else onSave(parsed.copy(id = initial.id, name = title.ifBlank { parsed.name },
                    subscriptionId = initial.subscriptionId, subscriptionName = initial.subscriptionName, isPinned = initial.isPinned))
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
        )
        return
    }
    val colorScheme = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initial.name) }
    var host by remember { mutableStateOf(initial.host) }
    var portStr by remember { mutableStateOf(initial.port.toString()) }
    var country by remember { mutableStateOf(initial.countryCode) }
    var protocol by remember { mutableStateOf(initial.protocol) }
    var transport by remember { mutableStateOf(initial.transport) }
    var security by remember { mutableStateOf(initial.security) }
    var credential by remember { mutableStateOf(initial.credential) }
    var username by remember { mutableStateOf(initial.username) }
    var sni by remember { mutableStateOf(initial.sni) }
    var publicKey by remember { mutableStateOf(initial.publicKey) }
    var shortId by remember { mutableStateOf(initial.shortId) }
    var path by remember { mutableStateOf(initial.path) }
    var flow by remember { mutableStateOf(initial.flow) }
    var fingerprint by remember { mutableStateOf(initial.fingerprint) }
    var upMbps by remember { mutableStateOf(initial.upMbps.toString()) }
    var downMbps by remember { mutableStateOf(initial.downMbps.toString()) }
    var awgJc by remember { mutableStateOf(initial.awgJunkCount.toString()) }
    var mtuOverride by remember { mutableStateOf(initial.mtuOverride?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Редактор профиля",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ПРОТОКОЛ", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProtocolType.entries.filter { it != ProtocolType.AMNEZIAWG }.forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = {
                                protocol = p
                                if (portStr == initial.port.toString() && host.isBlank()) {
                                    portStr = p.defaultPort.toString()
                                }
                            },
                            label = { Text(p.shortCode) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Сервер") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.65f)
                    )
                    OutlinedTextField(
                        value = portStr,
                        onValueChange = { portStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Порт") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.35f)
                    )
                }

                Text("ТРАНСПОРТ", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransportType.entries.forEach { t ->
                        FilterChip(
                            selected = transport == t,
                            onClick = { transport = t },
                            label = { Text(t.label) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Text("ЗАЩИТА", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SecurityLayer.entries.forEach { s ->
                        FilterChip(
                            selected = security == s,
                            onClick = { security = s },
                            label = { Text(s.label) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = credential,
                    onValueChange = { credential = it },
                    label = {
                        Text(
                            when (protocol) {
                                ProtocolType.VLESS, ProtocolType.VMESS -> "UUID"
                                ProtocolType.WIREGUARD -> "Private Key"
                                else -> "Пароль / Ключ"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (protocol in listOf(ProtocolType.TUIC, ProtocolType.SSH, ProtocolType.SOCKS5, ProtocolType.HTTP, ProtocolType.OPENVPN)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(if (protocol == ProtocolType.TUIC) "TUIC UUID" else "Логин") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = sni,
                    onValueChange = { sni = it },
                    label = { Text("SNI / Server Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (security == SecurityLayer.REALITY ||
                    protocol == ProtocolType.WIREGUARD ||
                    protocol == ProtocolType.WARP ||
                    protocol == ProtocolType.MASQUE
                ) {
                    OutlinedTextField(
                        value = publicKey,
                        onValueChange = { publicKey = it },
                        label = {
                            Text(
                                if (protocol == ProtocolType.WIREGUARD || protocol == ProtocolType.WARP || protocol == ProtocolType.MASQUE)
                                    "Peer Public Key"
                                else "Reality Public Key (pbk)"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (security == SecurityLayer.REALITY || protocol == ProtocolType.WARP) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shortId,
                            onValueChange = { shortId = it },
                            label = { Text(if (protocol == ProtocolType.WARP) "WARP Reserved (напр. 0,0,0)" else "Short ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (security == SecurityLayer.REALITY) {
                            OutlinedTextField(
                                value = flow,
                                onValueChange = { flow = it },
                                label = { Text("Flow") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (transport in listOf(TransportType.WS, TransportType.GRPC, TransportType.HTTP_UPGRADE, TransportType.SPLIT_HTTP)) {
                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it },
                        label = { Text(if (transport == TransportType.GRPC) "gRPC ServiceName" else "Путь (Path)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (protocol == ProtocolType.HYSTERIA2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = upMbps,
                            onValueChange = { upMbps = it.filter(Char::isDigit) },
                            label = { Text("Up Мбит/с") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = downMbps,
                            onValueChange = { downMbps = it.filter(Char::isDigit) },
                            label = { Text("Down Мбит/с") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it.uppercase().take(2) },
                        label = { Text("Страна") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.38f)
                    )
                    OutlinedTextField(
                        value = fingerprint,
                        onValueChange = { fingerprint = it },
                        label = { Text("uTLS Fingerprint") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.62f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mtuOverride,
                        onValueChange = { mtuOverride = it.filter(Char::isDigit) },
                        label = { Text("MTU") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (protocol == ProtocolType.WIREGUARD) {
                        OutlinedTextField(
                            value = awgJc,
                            onValueChange = { awgJc = it.filter(Char::isDigit) },
                            label = { Text("AWG Jc") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            EditorialButton(
                label = "Сохранить",
                primary = true,
                onClick = {
                    if (host.isNotBlank()) {
                        onSave(
                            initial.copy(
                                name = name.ifBlank { "$host:${portStr.ifBlank { "443" }}" },
                                countryCode = country.ifBlank { "XX" },
                                host = host.trim(),
                                port = portStr.toIntOrNull() ?: protocol.defaultPort,
                                protocol = protocol,
                                transport = transport,
                                security = security,
                                credential = credential.trim(),
                                username = username.trim(),
                                sni = sni.trim(),
                                publicKey = publicKey.trim(),
                                shortId = shortId.trim(),
                                path = path.trim(),
                                flow = flow.trim(),
                                fingerprint = fingerprint.trim(),
                                upMbps = upMbps.toIntOrNull() ?: 50,
                                downMbps = downMbps.toIntOrNull() ?: 200,
                                awgJunkCount = awgJc.toIntOrNull() ?: 0,
                                mtuOverride = mtuOverride.toIntOrNull()
                            )
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

@Composable
private fun NodeConfigInspectDialog(
    node: VpnNode,
    compiledJson: String,
    exportedUri: String,
    onCopy: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var showJson by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Конфиг · ${node.protocol.shortCode}",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showJson,
                        onClick = { showJson = true },
                        label = { Text("JSON") },
                        shape = RoundedCornerShape(12.dp)
                    )
                    FilterChip(
                        selected = !showJson,
                        onClick = { showJson = false },
                        label = { Text("URI") },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = if (showJson) compiledJson else exportedUri,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            EditorialButton(
                label = "Копировать",
                primary = true,
                icon = ClientyIcons.Copy,
                onClick = {
                    onCopy(
                        if (showJson) "JSON конфиг" else "URI ссылка",
                        if (showJson) compiledJson else exportedUri
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}
