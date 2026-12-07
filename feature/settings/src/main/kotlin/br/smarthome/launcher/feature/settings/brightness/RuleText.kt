package br.smarthome.launcher.feature.settings.brightness

import br.smarthome.launcher.designsystem.hhmm
import br.smarthome.launcher.model.BrightnessAction
import br.smarthome.launcher.model.BrightnessCondition
import br.smarthome.launcher.model.BrightnessRule
import java.text.NumberFormat

private fun num(v: Double): String = NumberFormat.getNumberInstance().format(v)

private fun stateLabel(state: String) = when (state.lowercase()) {
    "on" -> "ligado"
    "off" -> "desligado"
    else -> state
}

fun describe(condition: BrightnessCondition, name: (String) -> String): String = when (condition) {
    is BrightnessCondition.Time -> "das ${hhmm(condition.startMinute)} às ${hhmm(condition.endMinute)}"
    is BrightnessCondition.EntityIs -> "${name(condition.entityId)}: ${stateLabel(condition.state)}"
    is BrightnessCondition.EntityValue -> listOfNotNull(
        condition.above?.let { "acima de ${num(it)}" },
        condition.below?.let { "abaixo de ${num(it)}" },
    ).joinToString(" e ").let { "${name(condition.entityId)} $it".trim() }
    is BrightnessCondition.Ambient -> listOfNotNull(
        condition.aboveLux?.let { "acima de ${num(it.toDouble())} lx" },
        condition.belowLux?.let { "abaixo de ${num(it.toDouble())} lx" },
    ).joinToString(" e ").let { "luz ambiente $it".trim() }
    is BrightnessCondition.BatteryLow -> "bateria abaixo de ${condition.belowPercent}%" + if (condition.onlyUnplugged) " (fora da tomada)" else ""
    BrightnessCondition.PowerSave -> "economia de energia ligada"
}

fun describe(action: BrightnessAction): String = when (action) {
    is BrightnessAction.Level -> "brilho ${action.percent}%"
    is BrightnessAction.FollowAmbient -> "seguir a luz ambiente (${action.minPercent}–${action.maxPercent}%)"
    is BrightnessAction.Night -> "modo noturno a ${action.percent}%"
    BrightnessAction.Dark -> "tela escura"
}

/** "Das 22:00 às 06:00 e Luz do quarto: desligado → brilho 10%". */
fun describe(rule: BrightnessRule, name: (String) -> String): String {
    val conditions = if (rule.conditions.isEmpty()) "Sempre" else rule.conditions.joinToString(" e ") { describe(it, name) }
        .replaceFirstChar { it.uppercase() }
    return "$conditions → ${describe(rule.action)}"
}
