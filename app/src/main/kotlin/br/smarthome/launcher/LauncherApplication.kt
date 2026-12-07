package br.smarthome.launcher

import android.app.Application

class LauncherApplication : Application() {

    /** Dependências do app inteiro, criadas uma vez (injeção manual — sem framework). */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
