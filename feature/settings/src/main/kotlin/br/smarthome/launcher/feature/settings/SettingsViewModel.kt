package br.smarthome.launcher.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.model.AppSettings
import br.smarthome.launcher.model.LauncherBehavior
import br.smarthome.launcher.model.OledProtection
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.ThemeSettings
import br.smarthome.launcher.model.updateActiveProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val layoutRepository: LayoutRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val theme: StateFlow<ThemeSettings?> = layoutRepository.document
        .map { it?.activeProfile?.theme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, layoutRepository.document.value?.activeProfile?.theme)

    val settings: StateFlow<AppSettings?> = settingsRepository.settings

    fun updateTheme(transform: (ThemeSettings) -> ThemeSettings) {
        viewModelScope.launch {
            layoutRepository.update { doc -> doc.updateActiveProfile { it.copy(theme = transform(it.theme)) } }
        }
    }

    fun updateLauncher(transform: (LauncherBehavior) -> LauncherBehavior) {
        viewModelScope.launch { settingsRepository.update { it.copy(launcher = transform(it.launcher)) } }
    }

    fun updateOled(transform: (OledProtection) -> OledProtection) {
        viewModelScope.launch { settingsRepository.update { it.copy(oled = transform(it.oled)) } }
    }

    fun updateSideHandle(transform: (SideHandleSettings) -> SideHandleSettings) {
        viewModelScope.launch { settingsRepository.update { it.copy(sideHandle = transform(it.sideHandle)) } }
    }
}
