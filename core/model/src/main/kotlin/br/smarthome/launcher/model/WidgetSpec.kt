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
