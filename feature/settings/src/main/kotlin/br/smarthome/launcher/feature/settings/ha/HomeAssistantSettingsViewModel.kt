package br.smarthome.launcher.feature.settings.ha

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.HaDiscovery
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.HaDiscoveredServer
import br.smarthome.launcher.ha.HaErrors
import br.smarthome.launcher.ha.HaException
import br.smarthome.launcher.ha.HaPairingResult
import br.smarthome.launcher.ha.HaProbeResult
import br.smarthome.launcher.ha.HaRegistry
import br.smarthome.launcher.ha.HaUrl
import br.smarthome.launcher.model.HomeAssistantSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RegistryState {
    data object Idle : RegistryState
    data object Loading : RegistryState
    data class Loaded(val registry: HaRegistry) : RegistryState
    data class Failed(val message: String) : RegistryState
}

class HomeAssistantSettingsViewModel(
    private val repository: HomeAssistantRepository,
    discovery: HaDiscovery,
    /** Nome usado quando o campo "Nome desta central" fica vazio (modelo do aparelho). */
    val defaultCentralName: String,
) : ViewModel() {

    val settings: StateFlow<HomeAssistantSettings?> = repository.settings
    val connection: StateFlow<HaConnectionState> = repository.state
    val hasToken: StateFlow<Boolean> = repository.hasToken
    val entities: StateFlow<Map<String, EntityState>> = repository.entities

    private val _testResult = MutableStateFlow<HaProbeResult?>(null)
    val testResult: StateFlow<HaProbeResult?> = _testResult.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    /** Servidores anunciados na rede; a busca só roda enquanto a tela está aberta. */
    val discovered: StateFlow<List<HaDiscoveredServer>> =
        discovery.servers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val centralName: StateFlow<String?> = repository.centralName

    private val _pairing = MutableStateFlow(false)
    val pairing: StateFlow<Boolean> = _pairing.asStateFlow()

    private val _pairingFeedback = MutableStateFlow<PairingFeedback?>(null)
    val pairingFeedback: StateFlow<PairingFeedback?> = _pairingFeedback.asStateFlow()

    private val _registry = MutableStateFlow<RegistryState>(RegistryState.Idle)
    val registry: StateFlow<RegistryState> = _registry.asStateFlow()

    /** Testa o primeiro endereço preenchido (local, senão remoto) com o token digitado ou o salvo. */
    fun test(localUrl: String, remoteUrl: String, token: String) {
        val url = listOf(localUrl, remoteUrl).firstOrNull { HaUrl.normalize(it) != null }
        if (url == null) {
            _testResult.value = HaProbeResult(false, "Informe um endereço válido")
            return
        }
        viewModelScope.launch {
            _testing.value = true
            _testResult.value = null
            _testResult.value = repository.test(url, token)
            _testing.value = false
        }
    }

    fun pair(address: String, code: String, name: String, onPaired: () -> Unit) {
        if (_pairing.value) return
        viewModelScope.launch {
            _pairing.value = true
            _pairingFeedback.value = null
            val result = repository.pairWithIntegration(address, code, name, defaultCentralName)
            _pairingFeedback.value = when (result) {
                is HaPairingResult.Paired -> {
                    onPaired()
                    PairingFeedback(
                        true,
                        buildString {
                            append("Pareada")
                            result.grant.locationName?.let { append(" com \"$it\"") }
                            append(". Endereços e acesso salvos; conectando…")
                        },
                    )
                }
                is HaPairingResult.Failed -> PairingFeedback(false, result.message)
            }
            _pairing.value = false
        }
    }

    fun save(localUrl: String, remoteUrl: String, preferLocal: Boolean, token: String) {
        viewModelScope.launch {
            repository.saveServer(localUrl, remoteUrl, preferLocal, token.takeIf { it.isNotBlank() })
            _testResult.value = null
        }
    }

    fun forget() {
        viewModelScope.launch {
            repository.forgetServer()
            _testResult.value = null
            _registry.value = RegistryState.Idle
        }
    }

    fun reconnect() = repository.reconnectNow()

    fun loadRegistry() {
        if (_registry.value is RegistryState.Loading) return
        viewModelScope.launch {
            _registry.value = RegistryState.Loading
            _registry.value = try {
                RegistryState.Loaded(repository.fetchRegistry())
            } catch (e: HaException.CommandFailed) {
                RegistryState.Failed(
                    if (e.code == "unauthorized") {
                        "Áreas indisponíveis para este usuário: atualize a integração Smart Home Launcher (0.2.0+) ou use um token de administrador"
                    } else {
                        "Não foi possível ler as áreas: ${e.message}"
                    },
                )
            } catch (e: Exception) {
                RegistryState.Failed(HaErrors.describe(e))
            }
        }
    }

    fun toggleSelected(entityId: String) {
        val current = settings.value?.selectedEntities ?: return
        setSelected(if (entityId in current) current - entityId else current + entityId)
    }

    fun setSelected(ids: Set<String>) {
        viewModelScope.launch { repository.setSelectedEntities(ids) }
    }
}
