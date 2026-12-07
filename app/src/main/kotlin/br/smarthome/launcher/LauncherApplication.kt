package br.smarthome.launcher

import android.app.Application
import br.smarthome.launcher.alerts.AlertConnectionService
import br.smarthome.launcher.alerts.AlertNotifier
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class LauncherApplication : Application() {

    /** Dependências do app inteiro, criadas uma vez (injeção manual — sem framework). */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlertNotifier(
            this, container.appScope, container.alertCenter, container.alertSounds,
            container.homeAssistant, container.settingsRepository, container.visible,
        ).start()
        keepConnectionService()
        // Device Owner: mantém as políticas de quiosque iguais às configurações.
        container.appScope.launch {
            container.security.settings.collect { container.kiosk.applyOwnerPolicies(it) }
        }
    }

    /**
     * Liga o serviço de conexão quando o usuário pediu (alertas com o app fechado) e o HA está
     * configurado. O Android só deixa iniciá-lo com a central visível, então tenta de novo
     * sempre que ela volta à tela.
     */
    private fun keepConnectionService() {
        container.appScope.launch {
            combine(container.settingsRepository.settings, container.visible) { s, visible ->
                val wanted = s != null && s.alerts.enabled && s.alerts.backgroundDelivery && s.homeAssistant.isConfigured
                wanted to visible
            }.distinctUntilChanged().collect { (wanted, visible) ->
                when {
                    !wanted -> AlertConnectionService.stop(this@LauncherApplication)
                    visible -> AlertConnectionService.start(this@LauncherApplication)
                }
            }
        }
    }
}
