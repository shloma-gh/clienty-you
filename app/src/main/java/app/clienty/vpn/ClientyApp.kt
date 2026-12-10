package app.clienty.vpn

import android.app.Application
import app.clienty.vpn.data.repository.ClientyRepository

class ClientyApp : Application() {
    lateinit var repository: ClientyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ClientyRepository(this)
    }
}
