package br.smarthome.launcher.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * O que um widget é e como se comporta. Cada subtipo tem um nome estável em JSON
 * (`@SerialName`) — nunca renomeie um já publicado, ou os layouts salvos deixam de abrir.
 */
@Serializable
sealed interface WidgetSpec {
    /** Entidades do Home Assistant usadas pelo widget (vazio para widgets locais). */
    val entityIds: List<String> get() = emptyList()
}

@Serializable
@SerialName("clock")
data class ClockSpec(
    val style: ClockStyle = ClockStyle.DIGITAL_THIN,
    val hourFormat: HourFormat = HourFormat.SYSTEM,
    val showSeconds: Boolean = false,
    val showDate: Boolean = false,
    val animated: Boolean = true,
    val dateStyle: DateStyle = DateStyle.LONG,
    /** Tempo ao lado da hora (ícone da condição e temperatura); null = sem. */
    val weatherEntityId: String? = null,
    /** "Bom dia", "Boa tarde"… acima da hora. */
    val greeting: Boolean = false,
    val alignment: TextAlignment = TextAlignment.CENTER,
) : WidgetSpec {
    override val entityIds: List<String> get() = listOfNotNull(weatherEntityId)
}

enum class ClockStyle(val label: String, val analog: Boolean = false) {
    DIGITAL_THIN("Digital fino"),
    DIGITAL_BOLD("Digital forte"),
    DIGITAL_MONO("Digital mono"),
    DIGITAL_STACKED("Digital empilhado"),
    DIGITAL_RING("Digital com anel"),
    DIGITAL_GLOW("Neon"),
    DIGITAL_SPLIT("Hora e minuto em cores"),
    ANALOG_CLASSIC("Analógico clássico", analog = true),
    ANALOG_MINIMAL("Analógico minimalista", analog = true),
}

/** Como a data é escrita. */
enum class DateStyle(val label: String) {
    LONG("Segunda-feira, 8 de dezembro"),
    SHORT("Seg., 8 de dez."),
    NUMERIC("08/12/2026"),
}

enum class HourFormat(val label: String) { SYSTEM("Do sistema"), H24("24 horas"), H12("12 horas") }

@Serializable
@SerialName("date")
data class DateSpec(
    val showWeekday: Boolean = true,
    val showYear: Boolean = false,
    val layout: DateLayout = DateLayout.INLINE,
) : WidgetSpec

enum class DateLayout(val label: String) { INLINE("Em linha"), STACKED("Empilhada") }

/** Estado real da rede do aparelho (e, com o Home Assistant configurado, da conexão com ele). */
@Serializable
@SerialName("connectivity")
data class ConnectivitySpec(
    val showNetwork: Boolean = true,
    val showHomeAssistant: Boolean = true,
) : WidgetSpec

/** Rótulo livre, útil para organizar a tela ("Sala", "Segurança"...). */
@Serializable
@SerialName("text")
data class TextSpec(
    val text: String = "Texto",
    val alignment: TextAlignment = TextAlignment.START,
) : WidgetSpec

enum class TextAlignment(val label: String) { START("Esquerda"), CENTER("Centro"), END("Direita") }

// --------------------------------------------------------------------- widgets do Home Assistant

/** Widget ligado a uma entidade do Home Assistant. */
@Serializable
sealed interface EntityWidgetSpec : WidgetSpec {
    val entityId: String

    /** Nome exibido; null = o nome da entidade no Home Assistant. */
    val title: String?

    override val entityIds: List<String> get() = listOf(entityId)

    fun withEntity(entityId: String): EntityWidgetSpec
    fun withTitle(title: String?): EntityWidgetSpec
}

/** Qualquer sensor (temperatura, umidade, energia…) ou sensor binário (porta, movimento…). */
@Serializable
@SerialName("sensor")
data class SensorSpec(
    override val entityId: String,
    override val title: String? = null,
    val showIcon: Boolean = true,
    /** Casas decimais; null = automático. */
    val decimals: Int? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

enum class ForecastMode(val label: String) { NONE("Sem previsão"), DAILY("Por dia"), HOURLY("Por hora") }

@Serializable
@SerialName("weather")
data class WeatherSpec(
    override val entityId: String,
    override val title: String? = null,
    val forecast: ForecastMode = ForecastMode.DAILY,
    val forecastCount: Int = 5,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

@Serializable
@SerialName("light")
data class LightSpec(
    override val entityId: String,
    override val title: String? = null,
    val showBrightness: Boolean = true,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

@Serializable
@SerialName("climate")
data class ClimateSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

/** Liga/desliga: interruptores, tomadas, ventiladores, automações, auxiliares booleanos. */
@Serializable
@SerialName("toggle")
data class ToggleSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

/** Um toque executa: cenas, scripts e botões. */
@Serializable
@SerialName("action")
data class ActionSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

@Serializable
@SerialName("cover")
data class CoverSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

@Serializable
@SerialName("media")
data class MediaSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

@Serializable
@SerialName("alarm")
data class AlarmSpec(
    override val entityId: String,
    override val title: String? = null,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)
}

enum class CameraFit(val label: String) { CROP("Preencher"), FIT("Mostrar inteira") }

/** Como a imagem da câmera chega. */
enum class CameraStream(val label: String, val description: String) {
    REALTIME("Tempo real", "Vídeo WebRTC direto da câmera, sem atraso. Sem suporte, usa imagens ao vivo."),
    MJPEG("Imagens ao vivo", "MJPEG pelo Home Assistant: funciona com qualquer câmera, com leve atraso."),
    SNAPSHOT("Foto periódica", "Uma imagem a cada poucos segundos: o mais leve."),
}

/** Câmera do HA: tempo real (WebRTC), imagens ao vivo (MJPEG) ou foto a cada [refreshSeconds]. */
@Serializable
@SerialName("camera")
data class CameraSpec(
    override val entityId: String,
    override val title: String? = null,
    /** Legado (layouts antigos): false = foto periódica. O modo atual está em [mode]. */
    val live: Boolean = true,
    val refreshSeconds: Int = 10,
    val fit: CameraFit = CameraFit.CROP,
    val showName: Boolean = true,
    val stream: CameraStream = CameraStream.REALTIME,
) : EntityWidgetSpec {
    override fun withEntity(entityId: String) = copy(entityId = entityId)
    override fun withTitle(title: String?) = copy(title = title)

    val mode: CameraStream get() = if (!live) CameraStream.SNAPSHOT else stream

    fun withMode(mode: CameraStream) = copy(live = mode != CameraStream.SNAPSHOT, stream = mode)
}

// --------------------------------------------------------------------- apps escolhidos

/** Atalhos para os apps que o usuário escolheu, numa grade que se ajusta ao tamanho do widget. */
@Serializable
@SerialName("apps")
data class AppsSpec(
    val apps: List<AppShortcut> = emptyList(),
    val showLabels: Boolean = true,
    /** 0 = automático (ícones do maior tamanho que couber). */
    val columns: Int = 0,
) : WidgetSpec {
    /** O mesmo app não entra duas vezes. */
    fun add(app: AppShortcut) = if (apps.any { it.sameTarget(app) }) this else copy(apps = apps + app)

    fun remove(id: String) = copy(apps = apps.filterNot { it.id == id })

    fun move(id: String, delta: Int): AppsSpec {
        val from = apps.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, apps.lastIndex)
        if (to == from) return this
        return copy(apps = apps.toMutableList().apply { add(to, removeAt(from)) })
    }
}

/** Grade dos ícones: colunas × linhas com as maiores células possíveis para [count] apps. */
object AppGrid {
    fun columns(count: Int, width: Float, height: Float, requested: Int = 0): Int {
        if (count <= 0) return 1
        if (requested > 0) return requested.coerceIn(1, count)
        var best = 1
        var bestCell = 0f
        for (cols in 1..count) {
            val rows = (count + cols - 1) / cols
            val cell = minOf(width / cols, height / rows)
            if (cell > bestCell + 0.01f) {
                bestCell = cell
                best = cols
            }
        }
        return best
    }
}

// --------------------------------------------------------------------- cartão combinado

/** Vários itens num cartão só: relógio, data, tempo, saudação, entidades e texto. */
@Serializable
@SerialName("stack")
data class StackSpec(
    val items: List<StackItem> = listOf(StackItem.Clock("relogio"), StackItem.Date("data")),
    val arrangement: StackArrangement = StackArrangement.VERTICAL,
    val alignment: TextAlignment = TextAlignment.START,
    /** Ícone à esquerda de data, tempo e entidades. */
    val showIcons: Boolean = true,
) : WidgetSpec {
    override val entityIds: List<String> get() = items.mapNotNull { it.entityId }

    fun add(item: StackItem) = copy(items = items + item)

    fun remove(id: String) = copy(items = items.filterNot { it.id == id })

    fun replace(item: StackItem) = copy(items = items.map { if (it.id == item.id) item else it })

    fun move(id: String, delta: Int): StackSpec {
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, items.lastIndex)
        if (to == from) return this
        return copy(items = items.toMutableList().apply { add(to, removeAt(from)) })
    }
}

enum class StackArrangement(val label: String) { VERTICAL("Um embaixo do outro"), HORIZONTAL("Lado a lado") }

/** Espaço que o item ocupa no cartão, relativo aos outros. */
enum class ItemSize(val label: String, val weight: Float) { SMALL("Pequeno", 1f), MEDIUM("Médio", 1.6f), LARGE("Grande", 3f) }

@Serializable
sealed interface StackItem {
    val id: String
    val size: ItemSize
    val entityId: String? get() = null
    val label: String

    fun withSize(size: ItemSize): StackItem

    @Serializable
    @SerialName("clock")
    data class Clock(
        override val id: String,
        override val size: ItemSize = ItemSize.LARGE,
        val hourFormat: HourFormat = HourFormat.SYSTEM,
        val showSeconds: Boolean = false,
        val bold: Boolean = false,
    ) : StackItem {
        override val label get() = "Relógio"
        override fun withSize(size: ItemSize) = copy(size = size)
    }

    @Serializable
    @SerialName("date")
    data class Date(
        override val id: String,
        override val size: ItemSize = ItemSize.MEDIUM,
        val style: DateStyle = DateStyle.LONG,
    ) : StackItem {
        override val label get() = "Data"
        override fun withSize(size: ItemSize) = copy(size = size)
    }

    @Serializable
    @SerialName("greeting")
    data class Greeting(
        override val id: String,
        override val size: ItemSize = ItemSize.SMALL,
        /** "Bom dia, [name]". Vazio = só a saudação. */
        val name: String = "",
    ) : StackItem {
        override val label get() = "Saudação"
        override fun withSize(size: ItemSize) = copy(size = size)
    }

    @Serializable
    @SerialName("weather")
    data class Weather(
        override val id: String,
        override val entityId: String,
        override val size: ItemSize = ItemSize.MEDIUM,
        val showCondition: Boolean = true,
        val showHumidity: Boolean = false,
    ) : StackItem {
        override val label get() = "Tempo"
        override fun withSize(size: ItemSize) = copy(size = size)
    }

    @Serializable
    @SerialName("entity")
    data class Entity(
        override val id: String,
        override val entityId: String,
        override val size: ItemSize = ItemSize.SMALL,
        val title: String? = null,
        /** Chave do catálogo de ícones; null = o da entidade. */
        val icon: String? = null,
        val showName: Boolean = true,
    ) : StackItem {
        override val label get() = "Entidade"
        override fun withSize(size: ItemSize) = copy(size = size)
    }

    @Serializable
    @SerialName("text")
    data class Text(
        override val id: String,
        override val size: ItemSize = ItemSize.SMALL,
        val text: String = "Texto",
    ) : StackItem {
        override val label get() = "Texto"
        override fun withSize(size: ItemSize) = copy(size = size)
    }
}
