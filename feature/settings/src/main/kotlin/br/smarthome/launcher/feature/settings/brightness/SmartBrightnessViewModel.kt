package br.smarthome.launcher.feature.settings.brightness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.BrightnessEngine
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.BrightnessDecision
import br.smarthome.launcher.model.BrightnessRule
import br.smarthome.launcher.model.SmartBrightnessSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SmartBrightnessViewModel(
    private val settingsRepository: SettingsRepository,
    private val engine: BrightnessEngine,
    homeAssistant: HomeAssistantRepository,
) : ViewModel() {

    val settings: StateFlow<SmartBrightnessSettings> = settingsRepository.settings
        .map { it?.brightness ?: SmartBrightnessSettings() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.settings.value?.brightness ?: SmartBrightnessSettings())

    val decision: StateFlow<BrightnessDecision?> = engine.decision
    val ambientLux: StateFlow<Float?> = engine.ambientLux
    val hasLightSensor: Boolean get() = engine.hasLightSensor
    val entities: StateFlow<Map<String, EntityState>> = homeAssistant.entities

    fun update(transform: (SmartBrightnessSettings) -> SmartBrightnessSettings) {
        viewModelScope.launch { settingsRepository.update { it.copy(brightness = transform(it.brightness)) } }
    }

    fun upsert(rule: BrightnessRule) = update { it.upsert(rule) }
}
