package app.clienty.vpn.service

import app.clienty.vpn.data.model.ConnectionState
import app.clienty.vpn.data.model.LogEntry
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.data.model.TunnelTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object VpnRuntimeStore {
    private val logIdSeq = AtomicLong(1L)
    private val timeFormat get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val _telemetry = MutableStateFlow(TunnelTelemetry())
    val telemetry: StateFlow<TunnelTelemetry> = _telemetry.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(
        listOf(
            LogEntry(
                id = 0L,
                timestamp = timeFormat.format(Date()),
                level = LogLevel.INFO,
                tag = "CORE",
                message = "Инициализация подсистемы Clienty завершена"
            )
        )
    )
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun updateTelemetry(transform: (TunnelTelemetry) -> TunnelTelemetry) {
        _telemetry.update(transform)
    }

    fun setState(state: ConnectionState, error: String? = null) {
        _telemetry.update { it.copy(state = state, lastError = error) }
    }

    fun appendLog(level: LogLevel, tag: String, message: String) {
        val safe = DiagnosticJournal.clean(message)
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = safe
        )
        DiagnosticJournal.write("${entry.timestamp}\t${level.name}\t${DiagnosticJournal.clean(tag)}\t$safe")
        _logs.update { current ->
            (current + entry).takeLast(400)
        }
    }

    fun restoreJournal() {
        val restored = DiagnosticJournal.read().lineSequence().mapNotNull { line ->
            val fields = line.split('\t', limit = 4)
            if (fields.size != 4) return@mapNotNull null
            val level = runCatching { LogLevel.valueOf(fields[1]) }.getOrNull() ?: return@mapNotNull null
            LogEntry(logIdSeq.getAndIncrement(), fields[0], level, fields[2], fields[3])
        }.toList().takeLast(399)
        _logs.value = restored
        appendLog(LogLevel.INFO, "APP", "Приложение запущено, предыдущий журнал восстановлен")
    }

    fun clearLogs() {
        DiagnosticJournal.clear()
        _logs.value = emptyList()
        appendLog(LogLevel.INFO, "CORE", "Журнал очищен")
    }
}
