package br.smarthome.launcher.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.text.Normalizer

enum class AlertPriority(val label: String) {
    LOW("Baixa"),
    NORMAL("Normal"),
    HIGH("Alta"),
    CRITICAL("Crítica"),
}

enum class AlertStyle(val label: String) {
    BANNER("Faixa"),
    CARD("Cartão"),
    FULLSCREEN("Tela cheia"),
}

enum class AlertAnimation(val label: String) {
    SLIDE("Deslizar"),
    FADE("Esmaecer"),
    SCALE("Expandir"),
    PULSE("Pulsar"),
}

enum class AlertSound(val label: String) {
    DEFAULT("Padrão"),
    ALARM("Alarme"),
    NONE("Nenhum"),
}

enum class AlertPosition(val label: String) {
    TOP("Topo"),
    CENTER("Centro"),
    BOTTOM("Base"),
}

/** Botão de um alerta: chama um serviço do HA, abre algo na central e/ou fecha o alerta. */
@Serializable
data class AlertAction(
    val title: String,
    /** "dominio.servico", ex.: "cover.open_cover". */
    val service: String? = null,
    val data: JsonObject? = null,
    /** O mesmo formato de [Alert.open]. */
    val open: String? = null,
    val dismiss: Boolean = true,
)

/** Alerta vindo do Home Assistant (ou o de teste, criado nas configurações). */
@Serializable
data class Alert(
    val id: String,
    val title: String = "",
    val message: String = "",
    /** "mdi:motion-sensor", "door", "doorbell"… (a central escolhe o ícone mais próximo). */
    val icon: String? = null,
    /** Caminho no HA ("/api/camera_proxy/camera.x", "/local/foto.jpg") ou URL completa. */
    val image: String? = null,
    /** Câmera mostrada no alerta (imagem atualizada enquanto ele estiver na tela). */
    val camera: String? = null,
    val sound: AlertSound? = null,
    val priority: AlertPriority = AlertPriority.NORMAL,
    /** Segundos na tela; 0 = até alguém fechar; null = padrão das configurações. */
    val durationSeconds: Int? = null,
    val style: AlertStyle? = null,
    val animation: AlertAnimation? = null,
    /** ARGB. */
    val color: Long? = null,
    val actions: List<AlertAction> = emptyList(),
    /** Abrir junto com o alerta: "light.sala" (controles), "camera.x", "page:2", "panel:quick", "panel:shortcuts". */
    val open: String? = null,
    /** Alertas com a mesma etiqueta se substituem (e podem ser apagados juntos). */
    val tag: String? = null,
    /** Nomes das centrais que devem mostrar; vazio = todas. */
    val targets: List<String> = emptyList(),
    val receivedAt: Long = 0,
    val test: Boolean = false,
) {
    /** Para esta central? Compara sem diferenciar maiúsculas e acentos. */
    fun isFor(deviceName: String): Boolean =
        targets.isEmpty() || targets.any { AlertParser.fold(it) == AlertParser.fold(deviceName) }
}

/** O que chegou do Home Assistant: mostrar um alerta ou apagar alertas. */
sealed interface AlertCommand {
    data class Show(val alert: Alert) : AlertCommand
    data class Clear(val tag: String?, val id: String?, val targets: List<String>) : AlertCommand
}

/**
 * Lê os dados de um alerta com tolerância (números como texto, nomes em português ou inglês,
 * com ou sem acento) e limites (texto, quantidade de botões), para uma automação mal escrita
 * não derrubar nem inundar a tela.
 */
object AlertParser {
    const val EVENT_TYPE = "smart_home_launcher_alert"
    const val SOURCE = "smart_home_launcher"
    private const val MAX_TITLE = 120
    private const val MAX_MESSAGE = 1000
    private const val MAX_ACTIONS = 4

    fun parse(data: JsonObject, receivedAt: Long, newId: () -> String): AlertCommand? {
        val targets = stringList(data["targets"] ?: data["target"])
        if (bool(data["clear"]) == true || fold(text(data["event_type"]) ?: "") == "clear") {
            val tag = text(data["tag"])
            val id = text(data["id"])
            return if (tag == null && id == null) null else AlertCommand.Clear(tag, id, targets)
        }
        val title = text(data["title"])?.take(MAX_TITLE).orEmpty()
        val message = text(data["message"])?.take(MAX_MESSAGE).orEmpty()
        if (title.isBlank() && message.isBlank()) return null
        val actions = (data["actions"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.mapNotNull(::action).take(MAX_ACTIONS)
        return AlertCommand.Show(
            Alert(
                id = text(data["id"]) ?: newId(),
                title = title,
                message = message,
                icon = text(data["icon"]),
                image = text(data["image"]),
                camera = text(data["camera"])?.takeIf { it.startsWith("camera.") },
                sound = sound(text(data["sound"])),
                priority = priority(text(data["priority"])) ?: AlertPriority.NORMAL,
                durationSeconds = number(data["duration"])?.toInt()?.coerceIn(0, 3600),
                style = style(text(data["style"])),
                animation = animation(text(data["animation"])),
                color = color(text(data["color"])),
                actions = actions,
                open = text(data["open"]),
                tag = text(data["tag"]),
                targets = targets,
                receivedAt = receivedAt,
            ),
        )
    }

    private fun action(o: JsonObject): AlertAction? {
        val title = text(o["title"])?.take(40) ?: return null
        val service = text(o["service"] ?: o["action"])?.takeIf { it.count { c -> c == '.' } == 1 }
        val open = text(o["open"])
        val dismiss = bool(o["dismiss"]) ?: true
        return AlertAction(title, service, o["data"] as? JsonObject, open, dismiss || (service == null && open == null))
    }

    fun priority(v: String?): AlertPriority? = if (v == null) null else when (fold(v)) {
        "low", "baixa", "info" -> AlertPriority.LOW
        "normal", "media", "default", "padrao" -> AlertPriority.NORMAL
        "high", "alta", "importante", "warning" -> AlertPriority.HIGH
        "critical", "critica", "urgent", "urgente", "emergencia" -> AlertPriority.CRITICAL
        else -> null
    }

    fun style(v: String?): AlertStyle? = if (v == null) null else when (fold(v)) {
        "banner", "faixa" -> AlertStyle.BANNER
        "card", "cartao" -> AlertStyle.CARD
        "fullscreen", "full", "tela_cheia", "tela cheia" -> AlertStyle.FULLSCREEN
        else -> null
    }

    fun animation(v: String?): AlertAnimation? = if (v == null) null else when (fold(v)) {
        "slide", "deslizar" -> AlertAnimation.SLIDE
        "fade", "esmaecer" -> AlertAnimation.FADE
        "scale", "zoom", "expandir" -> AlertAnimation.SCALE
        "pulse", "pulsar" -> AlertAnimation.PULSE
        else -> null
    }

    fun sound(v: String?): AlertSound? = if (v == null) null else when (fold(v)) {
        "default", "padrao", "true", "sim" -> AlertSound.DEFAULT
        "alarm", "alarme", "siren", "sirene" -> AlertSound.ALARM
        "none", "nenhum", "silent", "silencioso", "false", "nao" -> AlertSound.NONE
        else -> null
    }

    /** "#RRGGBB" ou "#AARRGGBB". */
    fun color(v: String?): Long? {
        val hex = v?.trim()?.removePrefix("#") ?: return null
        val value = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> 0xFF000000L or value
            8 -> value
            else -> null
        }
    }

    /** Minúsculas, sem acento e sem espaços nas pontas. */
    fun fold(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    private fun text(e: JsonElement?): String? =
        (e as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf { it.isNotEmpty() }

    private fun bool(e: JsonElement?): Boolean? = (e as? JsonPrimitive)?.let {
        it.booleanOrNull ?: when (fold(it.content)) { "sim", "yes", "1" -> true; "nao", "no", "0" -> false; else -> null }
    }

    private fun number(e: JsonElement?): Double? = (e as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.trim().toDoubleOrNull() }

    private fun stringList(e: JsonElement?): List<String> = when (e) {
        is JsonArray -> e.mapNotNull { text(it) }
        is JsonPrimitive -> text(e)?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        else -> emptyList()
    }
}

/** Alerta na tela e quando ele sai sozinho (null = só fechando). */
data class ActiveAlert(val alert: Alert, val expiresAt: Long?)

/** Regras da fila de alertas na tela. Funções puras, testadas na JVM. */
object AlertQueue {
    const val MAX_ACTIVE = 10

    fun durationSeconds(alert: Alert, defaultSeconds: Int): Int =
        alert.durationSeconds ?: if (alert.priority == AlertPriority.CRITICAL) 0 else defaultSeconds

    /**
     * Acrescenta (ou substitui: mesmo id ou mesma etiqueta) e ordena: maior prioridade primeiro,
     * depois o mais novo. Devolve a fila e os alertas que saíram por substituição.
     */
    fun add(queue: List<ActiveAlert>, alert: Alert, now: Long, defaultSeconds: Int): Pair<List<ActiveAlert>, List<Alert>> {
        val replaced = queue.filter { it.alert.id == alert.id || (alert.tag != null && it.alert.tag == alert.tag) }
        val seconds = durationSeconds(alert, defaultSeconds)
        val entry = ActiveAlert(alert, if (seconds > 0) now + seconds * 1000L else null)
        val sorted = (queue - replaced.toSet() + entry)
            .sortedWith(compareByDescending<ActiveAlert> { it.alert.priority }.thenByDescending { it.alert.receivedAt })
        val kept = sorted.take(MAX_ACTIVE)
        return kept to (replaced.map { it.alert } + (sorted - kept.toSet()).map { it.alert })
    }

    fun clear(queue: List<ActiveAlert>, tag: String?, id: String?): Pair<List<ActiveAlert>, List<Alert>> {
        val removed = queue.filter { (id != null && it.alert.id == id) || (tag != null && it.alert.tag == tag) }
        return (queue - removed.toSet()) to removed.map { it.alert }
    }

    fun expire(queue: List<ActiveAlert>, now: Long): Pair<List<ActiveAlert>, List<Alert>> {
        val gone = queue.filter { it.expiresAt != null && it.expiresAt <= now }
        return (queue - gone.toSet()) to gone.map { it.alert }
    }

    fun nextExpiry(queue: List<ActiveAlert>): Long? = queue.mapNotNull { it.expiresAt }.minOrNull()
}

enum class AlertOutcome(val label: String) {
    DISMISSED("Fechado"),
    ACTION("Botão"),
    EXPIRED("Tempo esgotado"),
    REPLACED("Substituído"),
    CLEARED("Apagado pelo Home Assistant"),
}

@Serializable
data class AlertRecord(
    val alert: Alert,
    val outcome: AlertOutcome? = null,
    val actionTitle: String? = null,
    val handledAt: Long? = null,
)

/** Histórico (mais novo primeiro) e o último evento visto de cada entidade de alertas. */
@Serializable
data class AlertHistory(
    val records: List<AlertRecord> = emptyList(),
    val seenEvents: Map<String, String> = emptyMap(),
) {
    fun add(alert: Alert, max: Int = MAX_RECORDS): AlertHistory =
        copy(records = (listOf(AlertRecord(alert)) + records.filterNot { it.alert.id == alert.id }).take(max))

    fun resolve(id: String, outcome: AlertOutcome, at: Long, actionTitle: String? = null): AlertHistory =
        copy(records = records.map { if (it.alert.id == id && it.outcome == null) it.copy(outcome = outcome, actionTitle = actionTitle, handledAt = at) else it })

    companion object {
        const val MAX_RECORDS = 200
    }
}

/** Preferências dos alertas (aparência e entrega). */
@Serializable
data class AlertSettings(
    val enabled: Boolean = true,
    /** Nome desta central, para alertas com "targets". Vazio = nome do aparelho. */
    val deviceName: String = "",
    /** Mantém a conexão com o app fechado (serviço em primeiro plano, com notificação fixa). */
    val backgroundDelivery: Boolean = false,
    val defaultStyle: AlertStyle = AlertStyle.CARD,
    val position: AlertPosition = AlertPosition.TOP,
    val animation: AlertAnimation = AlertAnimation.SLIDE,
    val defaultDurationSeconds: Int = 20,
    val sounds: Boolean = true,
    /** Críticos sempre em tela cheia, qualquer que seja o estilo pedido. */
    val criticalFullScreen: Boolean = true,
) {
    fun styleFor(alert: Alert): AlertStyle =
        if (criticalFullScreen && alert.priority == AlertPriority.CRITICAL) AlertStyle.FULLSCREEN else alert.style ?: defaultStyle

    fun soundFor(alert: Alert): AlertSound = when {
        !sounds -> AlertSound.NONE
        alert.sound != null -> alert.sound
        alert.priority == AlertPriority.CRITICAL -> AlertSound.ALARM
        alert.priority == AlertPriority.LOW -> AlertSound.NONE
        else -> AlertSound.DEFAULT
    }
}
