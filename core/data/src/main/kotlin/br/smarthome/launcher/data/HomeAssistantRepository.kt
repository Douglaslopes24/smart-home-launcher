package br.smarthome.launcher.data

import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.Forecasts
import br.smarthome.launcher.ha.HaClientConfig
import br.smarthome.launcher.ha.HaConnection
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.HaProbe
import br.smarthome.launcher.ha.HaProbeResult
import br.smarthome.launcher.ha.HaRegistry
import br.smarthome.launcher.ha.HaSubscription
import br.smarthome.launcher.ha.HaUrl
import br.smarthome.launcher.model.HomeAssistantSettings
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient

/**
 * Ponte entre as configurações do usuário e a conexão com o Home Assistant:
 * escolhe o endereço conforme a rede, entrega o token do cofre e reconecta quando a rede volta.
 */
class HomeAssistantRepository(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val secrets: SecretStore,
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        // Ping de WebSocket: detecta conexão morta (Wi-Fi caiu sem avisar) em até ~40 s.
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val connection = HaConnection(httpClient, scope)
    private val token = MutableStateFlow<String?>(null)
    private val tokenLoaded = MutableStateFlow(false)

    val state: StateFlow<HaConnectionState> = connection.state
    val entities: StateFlow<Map<String, EntityState>> = connection.entities
    val hasToken: StateFlow<Boolean> = token.map { !it.isNullOrBlank() }.stateIn(scope, SharingStarted.Eagerly, false)

    val settings: StateFlow<HomeAssistantSettings?> = settingsRepository.settings
        .map { it?.homeAssistant }
        .stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            token.value = secrets.get(TOKEN_KEY)
            tokenLoaded.value = true
        }
        scope.launch {
            combine(
                settings.filterNotNull(),
                token,
                tokenLoaded,
                networkMonitor.status.map { it.isLocalCapable }.distinctUntilChanged(),
            ) { ha, t, loaded, localCapable -> if (loaded) buildConfig(ha, t, localCapable) else null }
                .distinctUntilChanged()
                .collect { connection.configure(it) }
        }
        scope.launch {
            // A rede voltou: não espera o próximo intervalo de reconexão.
            networkMonitor.status.map { it.connected }.distinctUntilChanged().drop(1).collect { connected ->
                if (connected) connection.reconnectNow()
            }
        }
    }

    fun entity(entityId: String): Flow<EntityState?> = entities.map { it[entityId] }.distinctUntilChanged()

    fun reconnectNow() = connection.reconnectNow()

    suspend fun saveServer(localUrl: String, remoteUrl: String, preferLocalOnWifi: Boolean, newToken: String?) {
        if (!newToken.isNullOrBlank()) {
            withContext(Dispatchers.IO) { secrets.put(TOKEN_KEY, newToken.trim()) }
            token.value = newToken.trim()
        }
        settingsRepository.update {
            it.copy(
                homeAssistant = it.homeAssistant.copy(
                    localUrl = HaUrl.normalize(localUrl) ?: "",
                    remoteUrl = HaUrl.normalize(remoteUrl) ?: "",
                    preferLocalOnWifi = preferLocalOnWifi,
                ),
            )
        }
        connection.reconnectNow()
    }

    /** Desconecta e apaga endereço e token deste aparelho. */
    suspend fun forgetServer() {
        withContext(Dispatchers.IO) { secrets.put(TOKEN_KEY, null) }
        token.value = null
        settingsRepository.update { it.copy(homeAssistant = it.homeAssistant.copy(localUrl = "", remoteUrl = "")) }
    }

    suspend fun setSelectedEntities(ids: Set<String>) {
        settingsRepository.update { it.copy(homeAssistant = it.homeAssistant.copy(selectedEntities = ids)) }
    }

    /** Testa sem afetar a conexão atual. Sem [tokenOverride], usa o token salvo. */
    suspend fun test(url: String, tokenOverride: String?): HaProbeResult =
        HaProbe.probe(httpClient, url, tokenOverride?.takeIf { it.isNotBlank() } ?: token.value.orEmpty())

    suspend fun fetchRegistry(): HaRegistry = connection.fetchRegistry()

    suspend fun callService(
        domain: String,
        service: String,
        data: JsonObject = JsonObject(emptyMap()),
        entityIds: List<String> = emptyList(),
        returnResponse: Boolean = false,
    ): JsonElement? = connection.callService(domain, service, data, entityIds, returnResponse)

    suspend fun request(payload: JsonObject): JsonElement? = connection.request(payload)

    fun subscribe(payload: JsonObject, onEvent: (JsonObject) -> Unit): HaSubscription = connection.subscribe(payload, onEvent)

    fun events(eventType: String): Flow<JsonObject> = connection.events(eventType)

    /**
     * Previsão do tempo (`weather/subscribe_forecast`, HA 2023.9+). A assinatura é refeita
     * sozinha a cada reconexão. Em versões antigas, cai para o atributo `forecast` da entidade.
     */
    fun forecast(entityId: String, type: String): Flow<List<Forecast>> = callbackFlow {
        val sub = connection.subscribe(
            buildJsonObject {
                put("type", "weather/subscribe_forecast")
                put("entity_id", entityId)
                put("forecast_type", type)
            },
        ) { event -> trySend(Forecasts.parse(event)) }
        awaitClose { sub.close() }
    }

    /** Token atual, para requisições HTTP autenticadas (imagens de câmera, etc.). */
    fun currentToken(): String? = token.value

    /** Endereço da sessão conectada (para montar URLs de imagens). */
    fun connectedBaseUrl(): String? = (state.value as? HaConnectionState.Connected)?.url

    private fun buildConfig(ha: HomeAssistantSettings, token: String?, localCapable: Boolean): HaClientConfig? {
        if (token.isNullOrBlank()) return null
        val local = HaUrl.normalize(ha.localUrl)
        val remote = HaUrl.normalize(ha.remoteUrl)
        val urls = when {
            local != null && remote != null ->
                if (localCapable && ha.preferLocalOnWifi) listOf(local, remote) else listOf(remote, local)
            else -> listOfNotNull(local, remote)
        }
        return if (urls.isEmpty()) null else HaClientConfig(urls, token)
    }

    private companion object {
        const val TOKEN_KEY = "ha_token"
    }
}
