package app.clienty.vpn.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.ConnectionState
import app.clienty.vpn.data.model.SpeedUnit
import app.clienty.vpn.data.model.TunnelMode
import app.clienty.vpn.data.model.TunnelTelemetry
import app.clienty.vpn.data.model.VpnNode
import app.clienty.vpn.ui.components.EditorialButton
import app.clienty.vpn.ui.icons.ClientyIcons
import app.clienty.vpn.ui.theme.LocalClientyPalette
import kotlinx.coroutines.delay

@Composable
fun TunnelScreen(
    telemetry: TunnelTelemetry,
    selectedNode: VpnNode?,
    activeSubscriptionName: String?,
    pinnedNodes: List<VpnNode>,
    settings: ClientySettings,
    onToggleConnection: () -> Unit,
    onSelectNode: (String) -> Unit,
    onOpenNodes: () -> Unit,
    onOpenLogs: () -> Unit,
    onPingSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalClientyPalette.current
    val colorScheme = MaterialTheme.colorScheme
    val isConnected = telemetry.state == ConnectionState.CONNECTED
    val isConnecting = telemetry.state == ConnectionState.CONNECTING

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isConnected, telemetry.connectedSinceEpochMs) {
        while (isConnected && telemetry.connectedSinceEpochMs > 0L) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val durationText = if (isConnected && telemetry.connectedSinceEpochMs > 0L) {
        formatDuration((nowMs - telemetry.connectedSinceEpochMs).coerceAtLeast(0L))
    } else {
        "00:00:00"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ClientyIcons.BrandMark,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Clienty You",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onBackground
                )
            }

            FilledTonalIconButton(
                onClick = onOpenLogs,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = ClientyIcons.Logs,
                    contentDescription = "Журнал",
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Clean Status Headline
        Column(modifier = Modifier.padding(top = 6.dp)) {
            Text(
                text = telemetry.state.label,
                style = MaterialTheme.typography.labelMedium,
                color = when (telemetry.state) {
                    ConnectionState.CONNECTED -> palette.statusConnected
                    ConnectionState.CONNECTING -> colorScheme.primary
                    ConnectionState.ERROR -> colorScheme.error
                    else -> colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (telemetry.state) {
                    ConnectionState.CONNECTED -> "Туннель активен"
                    ConnectionState.CONNECTING -> "Подключение..."
                    ConnectionState.DISCONNECTING -> "Остановка..."
                    ConnectionState.ERROR -> "Сбой подключения"
                    ConnectionState.DISCONNECTED -> "Отключено"
                },
                style = MaterialTheme.typography.displayMedium,
                color = colorScheme.onBackground
            )
            if (!telemetry.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = telemetry.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.error
                )
            }
        }

        // Primary Hero Card
        if (selectedNode == null) {
            Surface(
                color = colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Нет активного профиля",
                        style = MaterialTheme.typography.titleLarge,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Импортируйте ссылку конфигурации или добавьте сервер вручную во вкладке «Узлы».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    EditorialButton(
                        label = "Добавить узел",
                        primary = true,
                        icon = ClientyIcons.Plus,
                        onClick = onOpenNodes
                    )
                }
            }
        } else {
            val cardBg = when {
                isConnected -> colorScheme.primaryContainer
                isConnecting -> colorScheme.surfaceContainerHighest
                else -> colorScheme.primary
            }
            val cardFg = when {
                isConnected -> colorScheme.onPrimaryContainer
                isConnecting -> colorScheme.onSurface
                else -> colorScheme.onPrimary
            }

            Surface(
                color = cardBg,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleConnection)
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = cardFg.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ClientyIcons.TunnelSwitch,
                                    contentDescription = null,
                                    tint = cardFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Surface(
                            color = cardFg.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (isConnected || isConnecting) "Отключить" else "Подключить",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = cardFg,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    val primaryTitle = activeSubscriptionName?.takeIf { it.isNotBlank() }
                        ?: selectedNode.subscriptionName.takeIf { it.isNotBlank() && it != "Локальный профиль" }
                        ?: selectedNode.name
                    val showSeparateNodeLine = primaryTitle != selectedNode.name

                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = cardFg
                    )
                    if (showSeparateNodeLine) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = selectedNode.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = cardFg.copy(alpha = 0.92f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${selectedNode.protocol.label} · ${selectedNode.host}:${selectedNode.port}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cardFg.copy(alpha = 0.78f)
                    )
                }
            }

            // Two Clean Summary Tiles: Session/Traffic & Ping
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isConnected) "СЕССИЯ · $durationText" else "СКОРОСТЬ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "↓ ${formatSpeed(telemetry.rxBytesPerSec, settings.speedUnit)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "↑ ${formatSpeed(telemetry.txBytesPerSec, settings.speedUnit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onPingSelected)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ЗАДЕРЖКА",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = (telemetry.currentPingMs ?: selectedNode.lastLatencyMs)?.let { "$it мс" } ?: "Замерить",
                            style = MaterialTheme.typography.titleLarge,
                            color = colorScheme.primary
                        )
                        Text(
                            text = "Нажмите для теста",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Pinned Switcher (only shown if user actually pinned servers)
            if (pinnedNodes.size > 1) {
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "БЫСТРОЕ ПЕРЕКЛЮЧЕНИЕ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        pinnedNodes.forEach { node ->
                            val active = node.id == selectedNode.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectNode(node.id) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = node.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (active) colorScheme.primary else colorScheme.onSurface
                                )
                                Text(
                                    text = node.lastLatencyMs?.let { "$it мс" } ?: node.protocol.shortCode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Single Concise Summary Line (no 5-row wall of text)
        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenNodes)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.tunnelMode == TunnelMode.TUN) "Режим TUN · MTU ${selectedNode?.mtuOverride ?: settings.mtu}"
                        else "Локальный прокси :${settings.localSocksPort}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${settings.dnsMode.name} · ${settings.routingMode.label}",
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
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format("%02d:%02d:%02d", h, m, s)
}

private fun formatSpeed(bytesPerSec: Long, unit: SpeedUnit): String {
    return when (unit) {
        SpeedUnit.MBPS -> {
            val mbps = (bytesPerSec * 8.0) / 1_000_000.0
            if (mbps < 1.0) String.format("%.0f Кбит/с", (bytesPerSec * 8.0) / 1000.0)
            else String.format("%.1f Мбит/с", mbps)
        }
        SpeedUnit.MB_PER_SEC -> {
            val mbs = bytesPerSec / (1024.0 * 1024.0)
            if (mbs < 1.0) String.format("%.0f КБ/с", bytesPerSec / 1024.0)
            else String.format("%.1f МБ/с", mbs)
        }
    }
}
