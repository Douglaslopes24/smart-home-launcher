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
) : WidgetSpec

enum class ClockStyle(val label: String, val analog: Boolean = false) {
    DIGITAL_THIN("Digital fino"),
    DIGITAL_BOLD("Digital forte"),
    DIGITAL_MONO("Digital mono"),
    DIGITAL_STACKED("Digital empilhado"),
    DIGITAL_RING("Digital com anel"),
    ANALOG_CLASSIC("Analógico clássico", analog = true),
    ANALOG_MINIMAL("Analógico minimalista", analog = true),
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
