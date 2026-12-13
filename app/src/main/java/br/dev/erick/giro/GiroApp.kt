package br.dev.erick.giro

import android.app.Application
import br.dev.erick.giro.config.AppContainer

class GiroApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
