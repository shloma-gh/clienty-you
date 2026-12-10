package app.clienty.vpn.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import app.clienty.vpn.data.model.LogLevel
import app.clienty.vpn.data.repository.ClientyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = ClientyRepository(context.applicationContext)
                val settings = repo.getSettingsSnapshot()
                val shouldStart = settings.autoConnectOnBoot || repo.getWantActive()
                if (shouldStart && VpnService.prepare(context) == null) {
                    VpnRuntimeStore.appendLog(
                        LogLevel.INFO,
                        "BOOT",
                        "Автоматический запуск фонового туннеля ($action)"
                    )
                    ClientyVpnService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
