package br.smarthome.launcher.data

import br.smarthome.launcher.ha.EntityState
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Textos de estado em português, com unidade e casas decimais adequadas. */
object EntityFormatting {

    private val generic = mapOf(
        "on" to "Ligado", "off" to "Desligado",
        "open" to "Aberto", "closed" to "Fechado", "opening" to "Abrindo", "closing" to "Fechando",
        "locked" to "Trancado", "unlocked" to "Destrancado", "locking" to "Trancando", "unlocking" to "Destrancando", "jammed" to "Travado",
        "home" to "Em casa", "not_home" to "Fora",
        "playing" to "Tocando", "paused" to "Pausado", "idle" to "Ocioso", "standby" to "Em espera", "buffering" to "Carregando",
        "unavailable" to "Indisponível", "unknown" to "Desconhecido",
        "armed_home" to "Armado (em casa)", "armed_away" to "Armado (ausente)", "armed_night" to "Armado (noite)",
        "armed_vacation" to "Armado (férias)", "armed_custom_bypass" to "Armado (personalizado)",
        "disarmed" to "Desarmado", "pending" to "Pendente", "arming" to "Armando", "triggered" to "DISPARADO",
        "recording" to "Gravando", "streaming" to "Transmitindo",
        "above_horizon" to "Dia", "below_horizon" to "Noite",
    )

    val hvacModes = mapOf(
        "off" to "Desligado", "heat" to "Aquecer", "cool" to "Resfriar", "heat_cool" to "Automático (aquecer/resfriar)",
        "auto" to "Automático", "dry" to "Desumidificar", "fan_only" to "Ventilar",
    )

    val hvacActions = mapOf(
        "off" to "Desligado", "heating" to "Aquecendo", "cooling" to "Resfriando", "drying" to "Desumidificando",
        "idle" to "Em espera", "fan" to "Ventilando", "preheating" to "Pré-aquecendo", "defrosting" to "Degelando",
    )

    private val climateOptions = mapOf(
        "auto" to "Automático", "low" to "Baixo", "medium" to "Médio", "middle" to "Médio", "high" to "Alto",
        "focus" to "Foco", "diffuse" to "Difuso", "quiet" to "Silencioso", "silent" to "Silencioso", "turbo" to "Turbo",
        "on" to "Ligado", "off" to "Desligado", "both" to "Ambos", "vertical" to "Vertical", "horizontal" to "Horizontal",
        "none" to "Nenhum", "eco" to "Econômico", "away" to "Ausente", "boost" to "Turbo", "comfort" to "Conforto",
        "home" to "Em casa", "sleep" to "Dormir", "activity" to "Atividade",
    )

    /** Modos de ventilador, oscilação e predefinições: traduz os comuns, mantém os do fabricante. */
    fun climateOption(value: String): String =
        climateOptions[value.lowercase(Locale.ROOT)] ?: value.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.getDefault()) }

    val weatherConditions = mapOf(
        "clear-night" to "Céu limpo", "cloudy" to "Nublado", "exceptional" to "Excepcional", "fog" to "Neblina",
        "hail" to "Granizo", "lightning" to "Tempestade", "lightning-rainy" to "Tempestade com chuva", "partlycloudy" to "Parcialmente nublado",
        "pouring" to "Chuva forte", "rainy" to "Chuva", "snowy" to "Neve", "snowy-rainy" to "Chuva e neve",
        "sunny" to "Ensolarado", "windy" to "Ventando", "windy-variant" to "Ventando e nublado",
    )

    private val binaryByClass = mapOf(
        "door" to ("Aberta" to "Fechada"), "garage_door" to ("Aberto" to "Fechado"), "window" to ("Aberta" to "Fechada"),
        "opening" to ("Aberto" to "Fechado"), "motion" to ("Movimento" to "Sem movimento"), "occupancy" to ("Ocupado" to "Livre"),
        "presence" to ("Presente" to "Ausente"), "moisture" to ("Molhado" to "Seco"), "smoke" to ("Fumaça!" to "Normal"),
        "gas" to ("Gás!" to "Normal"), "problem" to ("Problema" to "OK"), "safety" to ("Inseguro" to "Seguro"),
        "connectivity" to ("Conectado" to "Desconectado"), "plug" to ("Conectado" to "Desconectado"),
        "battery" to ("Bateria baixa" to "Bateria OK"), "lock" to ("Destrancado" to "Trancado"), "vibration" to ("Vibração" to "Parado"),
        "sound" to ("Som" to "Silêncio"), "light" to ("Claro" to "Escuro"), "running" to ("Em funcionamento" to "Parado"),
        "tamper" to ("Violado" to "OK"), "heat" to ("Quente" to "Normal"), "cold" to ("Frio" to "Normal"),
    )

    fun state(entity: EntityState): String {
        if (entity.domain == "binary_sensor") {
            binaryByClass[entity.deviceClass]?.let { (on, off) ->
                return when (entity.state) { "on" -> on; "off" -> off; else -> generic[entity.state] ?: entity.state }
            }
        }
        if (entity.domain == "climate") hvacModes[entity.state]?.let { return it }
        if (entity.domain == "weather") weatherConditions[entity.state]?.let { return it }
        generic[entity.state]?.let { return it }
        val number = entity.state.toDoubleOrNull()
        if (number != null) return number(number, entity.unit)
        return entity.state.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    /** Valor de sensor com casas decimais escolhidas pelo usuário (null = automático). */
    fun sensor(entity: EntityState, decimals: Int?): String {
        val number = entity.state.toDoubleOrNull() ?: return state(entity)
        return number(number, entity.unit, decimals)
    }

    fun number(value: Double, unit: String?, precision: Int? = null): String {
        val decimals = precision ?: when {
            value % 1.0 == 0.0 -> 0
            kotlin.math.abs(value) >= 100 -> 0
            else -> 1
        }
        val pattern = if (decimals <= 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        val text = DecimalFormat(pattern, DecimalFormatSymbols(Locale.getDefault())).format(value)
        return if (unit.isNullOrBlank()) text else if (unit == "%" || unit.startsWith("°")) "$text$unit" else "$text $unit"
    }
}
