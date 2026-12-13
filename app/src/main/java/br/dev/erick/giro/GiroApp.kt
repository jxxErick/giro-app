package br.dev.erick.giro

import android.app.Application
import br.dev.erick.giro.config.AppContainer
import br.dev.erick.giro.config.NotificationChannels

class GiroApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
    }
}
