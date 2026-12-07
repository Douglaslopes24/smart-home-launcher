package br.smarthome.launcher.feature.settings.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.AlertCenter
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.model.AlertRecord
import br.smarthome.launcher.model.AlertSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlertsViewModel(
    private val settingsRepository: SettingsRepository,
    private val alertCenter: AlertCenter,
    /** Nome usado quando o usuário não dá um (modelo do aparelho). */
    val defaultDeviceName: String,
) : ViewModel() {

    val settings: StateFlow<AlertSettings?> = settingsRepository.settings
        .map { it?.alerts }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.settings.value?.alerts)

    val history: StateFlow<List<AlertRecord>> = alertCenter.history

    fun update(transform: (AlertSettings) -> AlertSettings) {
        viewModelScope.launch { settingsRepository.update { it.copy(alerts = transform(it.alerts)) } }
    }

    fun showTest() = alertCenter.showTest()

    fun clearHistory() = alertCenter.clearHistory()
}
