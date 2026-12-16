package app.clienty.vpn

import android.app.Application
import app.clienty.vpn.data.repository.ClientyRepository
import app.clienty.vpn.service.DiagnosticJournal
import app.clienty.vpn.service.VpnRuntimeStore

class ClientyApp : Application() {
    lateinit var repository: ClientyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        DiagnosticJournal.initialize(this)
        VpnRuntimeStore.restoreJournal()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            DiagnosticJournal.write("${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date())}\tWARN\tCRASH\t${error.javaClass.name}: ${error.message}")
            previousHandler?.uncaughtException(thread, error)
        }
        VpnRuntimeStore.appendLog(app.clienty.vpn.data.model.LogLevel.INFO, "APP", "Android ${android.os.Build.VERSION.RELEASE}, SDK ${android.os.Build.VERSION.SDK_INT}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val manager = getSystemService(android.app.ActivityManager::class.java)
                manager.getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull()?.let { exit ->
                    VpnRuntimeStore.appendLog(app.clienty.vpn.data.model.LogLevel.INFO, "EXIT", "Предыдущее завершение процесса: reason=${exit.reason}, status=${exit.status}, time=${java.util.Date(exit.timestamp)}, ${exit.description.orEmpty()}")
                }
            }
        }
        repository = ClientyRepository(this)
    }
}
