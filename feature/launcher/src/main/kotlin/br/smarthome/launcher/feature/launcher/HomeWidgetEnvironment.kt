package br.smarthome.launcher.feature.launcher

import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Liga os widgets da tela inicial ao ViewModel e à navegação. */
internal class HomeWidgetEnvironment(
    private val viewModel: HomeViewModel,
    private val openHaSettings: () -> Unit,
) : WidgetEnvironment {
    override val network: StateFlow<NetworkStatus> get() = viewModel.network
    override val haState: StateFlow<HaConnectionState> get() = viewModel.haState
    override fun entity(entityId: String): Flow<EntityState?> = viewModel.entity(entityId)
    override fun reconnectHomeAssistant() = viewModel.reconnectHomeAssistant()
    override fun openHomeAssistantSettings() = openHaSettings()
}
