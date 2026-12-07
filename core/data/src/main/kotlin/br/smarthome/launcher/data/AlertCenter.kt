package br.smarthome.launcher.data

import android.content.Context
import android.util.Log
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.obj
import br.smarthome.launcher.ha.string
import br.smarthome.launcher.model.ActiveAlert
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertAction
import br.smarthome.launcher.model.AlertCommand
import br.smarthome.launcher.model.AlertHistory
import br.smarthome.launcher.model.AlertOutcome
import br.smarthome.launcher.model.AlertParser
import br.smarthome.launcher.model.AlertQueue
import br.smarthome.launcher.model.AlertRecord
import br.smarthome.launcher.model.AlertSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Alertas do Home Assistant para esta central. Chegam por dois caminhos (o mesmo alerta pelos
 * dois é mostrado uma vez só, pelo id):
 *
 * - evento `smart_home_launcher_alert` no barramento do HA — não precisa instalar nada, mas o
 *   Home Assistant só deixa assinar eventos personalizados com token de administrador;
 * - entidade de evento criada pela integração "Smart Home Launcher" (HACS) — funciona com
 *   qualquer usuário, porque chega como mudança de estado de entidade.
 *
 * Mantém a fila na tela (prioridade, etiquetas, tempo), o histórico (200 últimos, em disco) e
 * executa os botões. Som e notificação ficam com quem observa [arrivals].
 */
class AlertCenter(
    context: Context,
    private val scope: CoroutineScope,
    private val homeAssistant: HomeAssistantRepository,
    private val settingsRepository: SettingsRepository,
    private val defaultDeviceName: String,
) {
    private val store = jsonDataStore(context, "alerts", AlertHistory.serializer(), AlertHistory(), scope)

    val history: StateFlow<List<AlertRecord>> = store.data.map { it.records }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _active = MutableStateFlow<List<ActiveAlert>>(emptyList())

    /** Alertas na tela, o mais importante primeiro. */
    val active: StateFlow<List<ActiveAlert>> = _active.asStateFlow()

    private val _arrivals = MutableSharedFlow<Alert>(extraBufferCapacity = 16)

    /** Cada alerta novo, no momento em que entra na fila (para tocar som ou notificar). */
    val arrivals: SharedFlow<Alert> = _arrivals

    private val _removed = MutableSharedFlow<String>(extraBufferCapacity = 32)

    /** Ids que saíram da tela (para cancelar a notificação correspondente). */
    val removed: SharedFlow<String> = _removed

    private val mutex = Mutex()
    private val recentIds = object : LinkedHashMap<String, Unit>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?) = size > 200
    }

    private val settings: AlertSettings get() = settingsRepository.settings.value?.alerts ?: AlertSettings()

    val deviceName: String get() = settings.deviceName.ifBlank { defaultDeviceName }

    init {
        scope.launch {
            homeAssistant.events(AlertParser.EVENT_TYPE).collect { event ->
                event.obj("data")?.let { handle(it) }
            }
        }
        scope.launch {
            // Mesmo alerta pela integração: chega também à central pareada (que não é administradora).
            // Repetições entre os caminhos são descartadas pelo id em handle().
            homeAssistant.integrationAlerts().collect { event ->
                event.obj("data")?.let { handle(it) }
            }
        }
        scope.launch {
            // O que já foi visto vem do disco: um alerta antigo não reaparece ao reabrir o app.
            val seen = HashMap(store.data.first().seenEvents)
            homeAssistant.entities.collect { all ->
                for (entity in all.values) {
                    if (!entity.entityId.startsWith("event.") || entity.attributes.string("source") != AlertParser.SOURCE) continue
                    processEventEntity(entity, seen)
                }
            }
        }
        scope.launch {
            _active.collectLatest { queue ->
                val next = AlertQueue.nextExpiry(queue) ?: return@collectLatest
                delay((next - System.currentTimeMillis()).coerceAtLeast(0))
                mutex.withLock {
                    val (rest, gone) = AlertQueue.expire(_active.value, System.currentTimeMillis())
                    _active.value = rest
                    resolve(gone, AlertOutcome.EXPIRED)
                }
            }
        }
    }

    private suspend fun processEventEntity(entity: EntityState, seen: MutableMap<String, String>) {
        val stamp = entity.state
        if (entity.isUnavailable || seen[entity.entityId] == stamp) return
        seen[entity.entityId] = stamp
        store.updateData { it.copy(seenEvents = it.seenEvents + (entity.entityId to stamp)) }
        // Só eventos recentes: depois de horas sem conexão, um alerta velho não deve pular na tela.
        val at = runCatching { OffsetDateTime.parse(stamp).toInstant().toEpochMilli() }.getOrNull() ?: return
        if (System.currentTimeMillis() - at > MAX_EVENT_AGE_MS) return
        handle(entity.attributes)
    }

    private suspend fun handle(data: JsonObject) {
        val now = System.currentTimeMillis()
        when (val cmd = AlertParser.parse(data, now) { UUID.randomUUID().toString() }) {
            null -> Log.w(TAG, "Alerta ignorado: sem título nem mensagem")
            is AlertCommand.Show -> {
                if (!settings.enabled || !cmd.alert.isFor(deviceName)) return
                show(cmd.alert)
            }
            is AlertCommand.Clear -> {
                if (cmd.targets.isNotEmpty() && cmd.targets.none { AlertParser.fold(it) == AlertParser.fold(deviceName) }) return
                mutex.withLock {
                    val (rest, gone) = AlertQueue.clear(_active.value, cmd.tag, cmd.id)
                    _active.value = rest
                    resolve(gone, AlertOutcome.CLEARED)
                }
            }
        }
    }

    private suspend fun show(alert: Alert) = mutex.withLock {
        if (recentIds.put(alert.id, Unit) != null) return@withLock // já chegou pelo outro caminho
        val (queue, replaced) = AlertQueue.add(_active.value, alert, alert.receivedAt, settings.defaultDurationSeconds)
        _active.value = queue
        store.updateData { it.add(alert) }
        resolve(replaced, AlertOutcome.REPLACED)
        _arrivals.tryEmit(alert)
    }

    /** Alerta de exemplo, para ver a aparência escolhida (marcado como teste no histórico). */
    fun showTest() {
        val now = System.currentTimeMillis()
        scope.launch {
            show(
                Alert(
                    id = "teste-$now", title = "Alerta de teste", message = "É assim que os alertas do Home Assistant aparecem nesta central.",
                    icon = "mdi:bell-ring", actions = listOf(AlertAction("Entendi")), receivedAt = now, test = true,
                ),
            )
        }
    }

    fun dismiss(id: String) {
        scope.launch { remove(id, AlertOutcome.DISMISSED, null) }
    }

    /**
     * Executa um botão: chama o serviço (se houver) e fecha o alerta se o botão pedir.
     * Devolve a falha para a tela mostrar — o alerta continua aberto nesse caso.
     */
    suspend fun runAction(alert: Alert, action: AlertAction): Result<Unit> {
        val service = action.service
        if (service != null) {
            val (domain, name) = service.split('.', limit = 2)
            val result = runCatching { homeAssistant.callService(domain, name, action.data ?: JsonObject(emptyMap())) }
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        }
        if (action.dismiss) remove(alert.id, AlertOutcome.ACTION, action.title)
        return Result.success(Unit)
    }

    fun clearHistory() {
        scope.launch { store.updateData { it.copy(records = emptyList()) } }
    }

    private suspend fun remove(id: String, outcome: AlertOutcome, actionTitle: String?) = mutex.withLock {
        val (rest, gone) = AlertQueue.clear(_active.value, tag = null, id = id)
        _active.value = rest
        resolve(gone, outcome, actionTitle)
    }

    /** Chamado com o [mutex] travado. */
    private suspend fun resolve(alerts: List<Alert>, outcome: AlertOutcome, actionTitle: String? = null) {
        if (alerts.isEmpty()) return
        val now = System.currentTimeMillis()
        store.updateData { h -> alerts.fold(h) { acc, a -> acc.resolve(a.id, outcome, now, actionTitle) } }
        alerts.forEach { _removed.tryEmit(it.id) }
    }

    private companion object {
        const val TAG = "Alertas"
        const val MAX_EVENT_AGE_MS = 10 * 60 * 1000L
    }
}
