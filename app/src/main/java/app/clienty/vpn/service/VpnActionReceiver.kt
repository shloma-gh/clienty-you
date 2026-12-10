package app.clienty.vpn.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VpnActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ClientyVpnService.ACTION_STOP -> ClientyVpnService.stop(context)
            ClientyVpnService.ACTION_RECONNECT -> ClientyVpnService.reconnect(context)
        }
    }
}
