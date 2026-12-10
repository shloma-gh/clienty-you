package app.clienty.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.clienty.vpn.data.model.LogEntry
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.ui.icons.ClientyIcons
import app.clienty.vpn.ui.theme.LocalClientyPalette

@Composable
fun LogsScreen(
    logs: List<LogEntry>,
    onBack: () -> Unit,
    onClearLogs: () -> Unit,
    onCopyLogs: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalClientyPalette.current
    val colorScheme = MaterialTheme.colorScheme
    var filterLevel by remember { mutableStateOf<LogLevel?>(null) }

    val filteredLogs = remember(logs, filterLevel) {
        val list = if (filterLevel == null) logs else logs.filter { it.level == filterLevel }
        list.asReversed()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onBack)
            ) {
                FilledTonalIconButton(
                    onClick = onBack,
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
                    text = "Журнал ядра",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colorScheme.onBackground
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = {
                        val text = logs.joinToString("\n") {
                            "${it.timestamp} [${it.level.label}/${it.tag}] ${it.message}"
                        }
                        onCopyLogs(text)
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ClientyIcons.Copy,
                        contentDescription = "Копировать журнал",
                        modifier = Modifier.size(16.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = onClearLogs,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ClientyIcons.Trash,
                        contentDescription = "Очистить журнал",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(null to "Все (${logs.size})", LogLevel.INFO to "INFO", LogLevel.WARN to "WARN", LogLevel.DEBUG to "DEBUG")
                .forEach { (level, title) ->
                    FilterChip(
                        selected = filterLevel == level,
                        onClick = { filterLevel = level },
                        label = { Text(title) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredLogs, key = { it.id }) { entry ->
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${entry.timestamp} · ${entry.tag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = entry.level.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (entry.level) {
                                    LogLevel.WARN -> palette.statusWarning
                                    LogLevel.DEBUG -> colorScheme.onSurfaceVariant
                                    LogLevel.INFO -> colorScheme.primary
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
