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
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import br.smarthome.launcher.model.LauncherBehavior
import br.smarthome.launcher.model.Profile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val profile: Profile,
    val behavior: LauncherBehavior,
)

class HomeViewModel(
    layoutRepository: LayoutRepository,
    settingsRepository: SettingsRepository,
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

    val apps: StateFlow<List<AppEntry>> = appsRepository.apps

    fun loadIcon(entry: AppEntry, sizePx: Int): Bitmap? = appsRepository.loadIcon(entry, sizePx)

    fun launch(entry: AppEntry, bounds: Rect?): Boolean = appsRepository.launch(entry, bounds)

    fun openAppInfo(entry: AppEntry) = appsRepository.openAppInfo(entry)

    fun uninstall(entry: AppEntry): Boolean = appsRepository.requestUninstall(entry)
}
