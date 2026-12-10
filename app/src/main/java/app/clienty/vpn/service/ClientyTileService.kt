package app.clienty.vpn.service

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.clienty.vpn.MainActivity
import app.clienty.vpn.data.model.ConnectionState

class ClientyTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val currentState = VpnRuntimeStore.telemetry.value.state
        if (currentState == ConnectionState.CONNECTED || currentState == ConnectionState.CONNECTING) {
            ClientyVpnService.stop(this)
        } else {
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent != null) {
                val activityIntent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(MainActivity.EXTRA_AUTO_CONNECT, true)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startActivityAndCollapse(
                        android.app.PendingIntent.getActivity(
                            this,
                            101,
                            activityIntent,
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(activityIntent)
                }
            } else {
                ClientyVpnService.start(this)
            }
        }
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val telemetry = VpnRuntimeStore.telemetry.value
        tile.state = when (telemetry.state) {
            ConnectionState.CONNECTED, ConnectionState.CONNECTING -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (telemetry.state) {
                ConnectionState.CONNECTED -> telemetry.activeProtocolLabel
                ConnectionState.CONNECTING -> "Подключение..."
                else -> "Отключен"
            }
        }
        tile.updateTile()
    }
}
