package br.smarthome.launcher.ha

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.random.Random

/** Endereços em ordem de preferência + token de acesso. */
data class HaClientConfig(val urls: List<String>, val token: String) {
    override fun toString() = "HaClientConfig(urls=$urls, token=***)"
}

fun interface HaSubscription {
    fun close()
}

/**
 * Conexão própria com o Home Assistant pela WebSocket API.
 *
 * - Mantém uma única sessão viva e reconecta sozinha (recuo exponencial com variação aleatória).
 * - Espelha o estado de todas as entidades em [entities] via `subscribe_entities`
 *   (com retorno automático a `get_states` + `state_changed` em versões antigas do HA).
 * - Assinaturas feitas por [subscribe] sobrevivem a quedas: são refeitas a cada nova sessão.
 * - Comandos ([request], [callService]) falham rápido quando não há conexão, em vez de ficar
 *   pendurados — a interface mostra o erro na hora.
 */
class HaConnection(
    private val httpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val backoff: (attempt: Int) -> Long = ::defaultBackoff,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow<HaConnectionState>(HaConnectionState.NotConfigured)
    val state: StateFlow<HaConnectionState> = _state.asStateFlow()

    private val _entities = MutableStateFlow<Map<String, EntityState>>(emptyMap())
    val entities: StateFlow<Map<String, EntityState>> = _entities.asStateFlow()

    private val config = MutableStateFlow<HaClientConfig?>(null)
    private val wakeUp = Channel<Unit>(Channel.CONFLATED)
    private val subscriptions = CopyOnWriteArrayList<PersistentSubscription>()

    @Volatile
    private var session: Session? = null
    private var loopJob: Job? = null

    /** Define (ou remove, com null) o servidor. Uma configuração nova derruba a sessão atual. */
    fun configure(newConfig: HaClientConfig?) {
        val normalized = newConfig?.takeIf { it.urls.isNotEmpty() && it.token.isNotBlank() }
        config.value = normalized
        if (loopJob == null) loopJob = scope.launch { runLoop() }
    }

    /** Tenta conectar agora, sem esperar o próximo intervalo (rede voltou, usuário pediu). */
    fun reconnectNow() {
        wakeUp.trySend(Unit)
    }

    val isConnected: Boolean get() = session != null

    // ---------------------------------------------------------------- comandos

    /** Envia um comando e devolve `result`. Lança [HaException] em falha. */
    suspend fun request(payload: JsonObject, timeoutMs: Long = DEFAULT_TIMEOUT_MS): JsonElement? {
        val s = session ?: throw HaException.NotConnected()
        return s.command(payload, handler = null, timeoutMs = timeoutMs)
    }

    suspend fun request(type: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): JsonElement? =
        request(buildJsonObject { put("type", type) }, timeoutMs)

    suspend fun callService(
        domain: String,
        service: String,
        data: JsonObject = JsonObject(emptyMap()),
        entityIds: List<String> = emptyList(),
        returnResponse: Boolean = false,
    ): JsonElement? = request(
        buildJsonObject {
            put("type", "call_service")
            put("domain", domain)
            put("service", service)
            put("service_data", data)
            if (entityIds.isNotEmpty()) putJsonObject("target") { putJsonArray("entity_id") { entityIds.forEach { add(JsonPrimitive(it)) } } }
            if (returnResponse) put("return_response", true)
        },
    )

    suspend fun fireEvent(eventType: String, data: JsonObject = JsonObject(emptyMap())): JsonElement? = request(
        buildJsonObject {
            put("type", "fire_event")
            put("event_type", eventType)
            put("event_data", data)
        },
    )

    suspend fun fetchRegistry(): HaRegistry {
        // Com a integração Smart Home Launcher (0.2.0+) vem tudo num comando só, também para o
        // usuário próprio da central; sem ela, os comandos padrão do HA.
        val viaIntegration = try {
            request(INTEGRATION_REGISTRY) as? JsonObject
        } catch (_: HaException.CommandFailed) {
            null
        }
        if (viaIntegration != null) {
            return parseRegistry(viaIntegration.array("areas"), viaIntegration.array("devices"), viaIntegration.array("entities"))
        }
        return parseRegistry(
            request("config/area_registry/list") as? JsonArray,
            request("config/device_registry/list") as? JsonArray,
            request("config/entity_registry/list") as? JsonArray,
        )
    }

    private fun parseRegistry(areaList: JsonArray?, deviceList: JsonArray?, entityList: JsonArray?): HaRegistry {
        val areas = areaList.orEmpty().mapNotNull { it.asObjectOrNull() }.map {
            HaArea(it.string("area_id") ?: "", it.string("name") ?: "", it.string("icon"))
        }
        val devices = deviceList.orEmpty().mapNotNull { it.asObjectOrNull() }.map {
            HaDevice(
                id = it.string("id") ?: "",
                name = it.string("name_by_user") ?: it.string("name") ?: "",
                areaId = it.string("area_id"),
                manufacturer = it.string("manufacturer"),
                model = it.string("model"),
            )
        }
        val entities = entityList.orEmpty().mapNotNull { it.asObjectOrNull() }.map {
            HaEntityEntry(
                entityId = it.string("entity_id") ?: "",
                name = it.string("name"),
                originalName = it.string("original_name"),
                deviceId = it.string("device_id"),
                areaId = it.string("area_id"),
                platform = it.string("platform"),
                hidden = it.string("hidden_by") != null,
                disabled = it.string("disabled_by") != null,
                entityCategory = it.string("entity_category"),
            )
        }
        return HaRegistry(areas, devices, entities)
    }

    /**
     * Assinatura persistente: [payload] é a mensagem de assinatura sem `id`
     * (ex.: `{"type":"subscribe_events","event_type":"meu_evento"}`). Refeita a cada reconexão.
     */
    fun subscribe(payload: JsonObject, onEvent: (JsonObject) -> Unit): HaSubscription {
        val sub = PersistentSubscription(payload, onEvent)
        subscriptions += sub
        session?.let { s -> s.scope.launch { s.activate(sub) } }
        return HaSubscription {
            subscriptions -= sub
            val s = session
            val id = sub.activeId
            if (s != null && id != null) {
                s.handlers.remove(id)
                s.scope.launch {
                    runCatching {
                        s.command(buildJsonObject { put("type", "unsubscribe_events"); put("subscription", id) }, null, DEFAULT_TIMEOUT_MS)
                    }
                }
            }
        }
    }

    /**
     * Assinatura de uma vez só, que **não** é refeita ao reconectar (ex.: uma sessão WebRTC,
     * cuja oferta não vale de novo). Os eventos chegam em [onEvent] até [HaSubscription.close]
     * ou até a conexão cair. Falha (exceção) se o HA recusar o comando.
     */
    suspend fun subscribeOnce(payload: JsonObject, onEvent: (JsonObject) -> Unit): HaSubscription {
        val s = session ?: throw HaException.NotConnected()
        var id: Int? = null
        s.command(payload, handler = { event ->
            try {
                onEvent(event)
            } catch (_: Exception) {
                // Um consumidor com defeito não pode derrubar a conexão.
            }
        }, timeoutMs = DEFAULT_TIMEOUT_MS, onId = { id = it })
        return HaSubscription {
            val subId = id ?: return@HaSubscription
            s.handlers.remove(subId)
            if (session === s) {
                s.scope.launch {
                    runCatching {
                        s.command(buildJsonObject { put("type", "unsubscribe_events"); put("subscription", subId) }, null, DEFAULT_TIMEOUT_MS)
                    }
                }
            }
        }
    }

    fun events(eventType: String): Flow<JsonObject> =
        subscription(buildJsonObject { put("type", "subscribe_events"); put("event_type", eventType) })

    /** [subscribe] como Flow: assina enquanto alguém coleta. */
    fun subscription(payload: JsonObject): Flow<JsonObject> = callbackFlow {
        val sub = subscribe(payload) { trySend(it) }
        awaitClose { sub.close() }
    }

    // ---------------------------------------------------------------- ciclo de conexão

    private suspend fun runLoop() {
        config.collectLatest { cfg ->
            if (cfg == null) {
                _state.value = HaConnectionState.NotConfigured
                _entities.value = emptyMap()
                return@collectLatest
            }
            var attempt = 0
            while (true) {
                var lastError = "Sem conexão"
                var authFailed: String? = null
                for (url in cfg.urls) {
                    _state.value = HaConnectionState.Connecting(url, attempt)
                    val end = runSession(url, cfg.token)
                    when (end) {
                        is SessionEnd.AuthInvalid -> authFailed = end.message
                        is SessionEnd.Closed -> {
                            lastError = end.reason
                            if (end.wasConnected) attempt = 0
                        }
                    }
                    if (authFailed != null || (end as? SessionEnd.Closed)?.wasConnected == true) break
                }
                if (authFailed != null) {
                    _state.value = HaConnectionState.AuthFailed(authFailed)
                    wakeUp.receive() // só tenta de novo quando pedirem
                    attempt = 0
                    continue
                }
                val delayMs = backoff(attempt++)
                _state.value = HaConnectionState.Disconnected(lastError, clock() + delayMs)
                withTimeoutOrNull(delayMs) { wakeUp.receive() }
            }
        }
    }

    private sealed interface SessionEnd {
        data class AuthInvalid(val message: String) : SessionEnd
        data class Closed(val reason: String, val wasConnected: Boolean) : SessionEnd
    }

    private sealed interface Incoming {
        data class Text(val text: String) : Incoming
        data class Closed(val reason: String) : Incoming
    }

    private suspend fun runSession(baseUrl: String, token: String): SessionEnd {
        // Descarta um "acordar" antigo para não pular o próximo intervalo de espera.
        wakeUp.tryReceive()
        val incoming = Channel<Incoming>(Channel.UNLIMITED)
        val request = try {
            Request.Builder().url(HaUrl.websocket(baseUrl)).build()
        } catch (e: IllegalArgumentException) {
            return SessionEnd.Closed("Endereço inválido: $baseUrl", wasConnected = false)
        }
        val ws = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                incoming.trySend(Incoming.Text(text))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                incoming.trySend(Incoming.Closed(reason.ifBlank { "O servidor encerrou a conexão" }))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                incoming.trySend(Incoming.Closed(reason.ifBlank { "Conexão encerrada" }))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code?.takeIf { it != 101 }
                incoming.trySend(Incoming.Closed(HaErrors.describe(t, code)))
            }
        })
        val sessionScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        val s = Session(ws, sessionScope)
        var connected = false
        try {
            val auth = withTimeoutOrNull(AUTH_TIMEOUT_MS) { authenticate(ws, incoming, token) }
                ?: return SessionEnd.Closed("O servidor não concluiu a autenticação a tempo", false)
            when (auth) {
                is AuthOutcome.Invalid -> return SessionEnd.AuthInvalid(auth.message)
                is AuthOutcome.Failed -> return SessionEnd.Closed(auth.reason, false)
                is AuthOutcome.Ok -> {
                    connected = true
                    session = s
                    _state.value = HaConnectionState.Connected(baseUrl, auth.version)
                    // Permite ao HA agrupar várias mensagens num quadro só (menos overhead).
                    sessionScope.launch {
                        runCatching {
                            s.command(buildJsonObject { put("type", "supported_features"); putJsonObject("features") { put("coalesce_messages", 1) } }, null, DEFAULT_TIMEOUT_MS)
                        }
                    }
                    sessionScope.launch { startEntitySync(s) }
                    subscriptions.forEach { sub -> sessionScope.launch { s.activate(sub) } }
                }
            }
            for (msg in incoming) {
                when (msg) {
                    is Incoming.Text -> parseFrame(msg.text).forEach { s.dispatch(it) }
                    is Incoming.Closed -> return SessionEnd.Closed(msg.reason, connected)
                }
            }
            return SessionEnd.Closed("Conexão encerrada", connected)
        } finally {
            if (session === s) session = null
            s.failAll()
            sessionScope.cancel()
            ws.cancel()
        }
    }

    private sealed interface AuthOutcome {
        data class Ok(val version: String?) : AuthOutcome
        data class Invalid(val message: String) : AuthOutcome
        data class Failed(val reason: String) : AuthOutcome
    }

    private suspend fun authenticate(ws: WebSocket, incoming: Channel<Incoming>, token: String): AuthOutcome {
        while (true) {
            when (val msg = incoming.receive()) {
                is Incoming.Closed -> return AuthOutcome.Failed(msg.reason)
                is Incoming.Text -> for (obj in parseFrame(msg.text)) {
                    when (obj.string("type")) {
                        "auth_required" -> ws.send(buildJsonObject { put("type", "auth"); put("access_token", token) }.toString())
                        "auth_ok" -> return AuthOutcome.Ok(obj.string("ha_version"))
                        "auth_invalid" -> return AuthOutcome.Invalid(
                            obj.string("message")?.let { "Token recusado: $it" } ?: "Token recusado pelo Home Assistant",
                        )
                    }
                }
            }
        }
    }

    private suspend fun startEntitySync(s: Session) {
        var first = true
        try {
            s.command(buildJsonObject { put("type", "subscribe_entities") }, handler = { event ->
                _entities.update { CompressedStates.apply(it, event, replace = first) }
                first = false
            }, timeoutMs = LONG_TIMEOUT_MS)
        } catch (e: HaException.CommandFailed) {
            if (e.code != "unknown_command") throw e
            // Home Assistant anterior a 2022.4: estados completos + evento state_changed.
            s.command(buildJsonObject { put("type", "subscribe_events"); put("event_type", "state_changed") }, handler = { event ->
                _entities.update { CompressedStates.applyStateChanged(it, event) }
            }, timeoutMs = DEFAULT_TIMEOUT_MS)
            val states = s.command(buildJsonObject { put("type", "get_states") }, null, LONG_TIMEOUT_MS)
            if (states is JsonArray) _entities.value = CompressedStates.parseFullList(states)
        }
    }

    private fun parseFrame(text: String): List<JsonObject> = try {
        when (val element = json.parseToJsonElement(text)) {
            is JsonObject -> listOf(element)
            is JsonArray -> element.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }
    } catch (e: Exception) {
        emptyList()
    }

    // ---------------------------------------------------------------- sessão

    private class PersistentSubscription(val payload: JsonObject, val onEvent: (JsonObject) -> Unit) {
        @Volatile
        var activeId: Int? = null
    }

    private inner class Session(private val ws: WebSocket, val scope: CoroutineScope) {
        private val ids = AtomicInteger(0)
        private val pending = ConcurrentHashMap<Int, CompletableDeferred<JsonObject>>()
        val handlers = ConcurrentHashMap<Int, (JsonObject) -> Unit>()

        suspend fun command(
            payload: JsonObject,
            handler: ((JsonObject) -> Unit)?,
            timeoutMs: Long,
            onId: ((Int) -> Unit)? = null,
        ): JsonElement? {
            val id = ids.incrementAndGet()
            onId?.invoke(id)
            val deferred = CompletableDeferred<JsonObject>()
            pending[id] = deferred
            if (handler != null) handlers[id] = handler
            val message = JsonObject(payload + ("id" to JsonPrimitive(id)))
            if (!ws.send(message.toString())) {
                pending.remove(id)
                handlers.remove(id)
                throw HaException.NotConnected()
            }
            val response = try {
                withTimeout(timeoutMs) { deferred.await() }
            } catch (e: TimeoutCancellationException) {
                pending.remove(id)
                handlers.remove(id)
                throw HaException.Timeout()
            }
            if (response.boolean("success") == false) {
                handlers.remove(id)
                val error = response.obj("error")
                throw HaException.CommandFailed(
                    error?.string("code") ?: "unknown_error",
                    error?.string("message") ?: "O Home Assistant recusou o comando",
                )
            }
            return response["result"]
        }

        suspend fun activate(sub: PersistentSubscription) {
            val ok = runCatching {
                command(sub.payload, handler = { event ->
                    try {
                        sub.onEvent(event)
                    } catch (_: Exception) {
                        // Um consumidor com defeito não pode derrubar a conexão.
                    }
                }, timeoutMs = DEFAULT_TIMEOUT_MS, onId = { sub.activeId = it })
            }.isSuccess
            if (!ok) sub.activeId = null
        }

        fun dispatch(message: JsonObject) {
            val id = message.int("id") ?: return
            when (message.string("type")) {
                "result", "pong" -> pending.remove(id)?.complete(message)
                "event" -> message.obj("event")?.let { event -> handlers[id]?.invoke(event) }
            }
        }

        fun failAll() {
            pending.values.forEach { it.completeExceptionally(HaException.NotConnected()) }
            pending.clear()
            handlers.clear()
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 15_000L
        const val LONG_TIMEOUT_MS = 60_000L
        const val AUTH_TIMEOUT_MS = 15_000L

        /** Comandos da integração Smart Home Launcher (HACS, 0.2.0+). */
        const val INTEGRATION_REGISTRY = "smart_home_launcher/registry"
        const val INTEGRATION_SUBSCRIBE_ALERTS = "smart_home_launcher/subscribe_alerts"

        /** 1 s, 2 s, 4 s… até 30 s, com ±20% para vários painéis não reconectarem juntos. */
        fun defaultBackoff(attempt: Int): Long {
            val base = min(30_000L, 1_000L shl min(attempt, 5))
            return (base * Random.nextDouble(0.8, 1.2)).toLong()
        }
    }
}
