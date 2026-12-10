package app.clienty.vpn.service

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)

data class DiagnosticProbeResult(
    val host: String,
    val resolvedIp: String?,
    val tcpLatencyMs: Int?,
    val error: String? = null
)

object NetworkDiagnostics {

    suspend fun measureTcpLatency(host: String, port: Int, timeoutMs: Int = 2800): DiagnosticProbeResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val startResolve = System.nanoTime()
                val address = InetAddress.getByName(host)
                val socket = Socket()
                socket.use { sock ->
                    sock.connect(InetSocketAddress(address, port), timeoutMs)
                }
                val elapsedMs = ((System.nanoTime() - startResolve) / 1_000_000L).toInt().coerceAtLeast(1)
                DiagnosticProbeResult(
                    host = host,
                    resolvedIp = address.hostAddress,
                    tcpLatencyMs = elapsedMs
                )
            }.getOrElse { err ->
                DiagnosticProbeResult(
                    host = host,
                    resolvedIp = null,
                    tcpLatencyMs = null,
                    error = err.localizedMessage ?: "Таймаут соединения"
                )
            }
        }

    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        packages
            .filter { it.packageName != context.packageName }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(info.packageName)
                InstalledAppInfo(
                    packageName = info.packageName,
                    label = label,
                    isSystem = isSystem
                )
            }
            .sortedWith(compareBy<InstalledAppInfo> { it.isSystem }.thenBy { it.label.lowercase() })
    }
}
