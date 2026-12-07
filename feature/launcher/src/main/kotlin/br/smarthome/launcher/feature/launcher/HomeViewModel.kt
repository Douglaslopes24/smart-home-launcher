package br.smarthome.launcher.feature.launcher

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.InstalledAppsRepository
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.NetworkMonitor
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.HaException
import br.smarthome.launcher.model.LauncherBehavior
import br.smarthome.launcher.model.Profile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

data class HomeUiState(
    val profile: Profile,
    val behavior: LauncherBehavior,
)

class HomeViewModel(
    layoutRepository: LayoutRepository,
    private val settingsRepository: SettingsRepository,
    networkMonitor: NetworkMonitor,
    private val appsRepository: InstalledAppsRepository,
    private val homeAssistant: HomeAssistantRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState?> = combine(
        layoutRepository.document.filterNotNull(),
        settingsRepository.settings.filterNotNull(),
    ) { doc, settings -> HomeUiState(doc.activeProfile, settings.launcher) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val network: StateFlow<NetworkStatus> = networkMonitor.status
    val haState: StateFlow<HaConnectionState> = homeAssistant.state

    fun entity(entityId: String): Flow<EntityState?> = homeAssistant.entity(entityId)

    fun reconnectHomeAssistant() = homeAssistant.reconnectNow()

    val entities: StateFlow<Map<String, EntityState>> = homeAssistant.entities

    val selectedEntities: StateFlow<Set<String>> = settingsRepository.settings
        .map { it?.homeAssistant?.selectedEntities ?: emptySet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Avisos curtos para a tela (falha ao acionar um dispositivo, por exemplo). */
    val messages: SharedFlow<String> = _messages

    fun callService(domain: String, service: String, entityId: String, data: JsonObject) {
        viewModelScope.launch {
            try {
                homeAssistant.callService(domain, service, data, listOf(entityId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val name = homeAssistant.entities.value[entityId]?.friendlyName ?: entityId
                val reason = when (e) {
                    is HaException.NotConnected -> "sem conexão com o Home Assistant"
                    is HaException.Timeout -> "o Home Assistant não respondeu"
                    is HaException.CommandFailed -> e.message ?: e.code
                    else -> e.message ?: e::class.simpleName.orEmpty()
                }
                _messages.tryEmit("Não foi possível acionar $name: $reason")
            }
        }
    }

    fun forecast(entityId: String, type: String): Flow<List<Forecast>> = homeAssistant.forecast(entityId, type)

    val apps: StateFlow<List<AppEntry>> = appsRepository.apps

    fun loadIcon(entry: AppEntry, sizePx: Int): Bitmap? = appsRepository.loadIcon(entry, sizePx)

    fun launch(entry: AppEntry, bounds: Rect?): Boolean = appsRepository.launch(entry, bounds)

    fun openAppInfo(entry: AppEntry) = appsRepository.openAppInfo(entry)

    fun uninstall(entry: AppEntry): Boolean = appsRepository.requestUninstall(entry)
}
