package br.smarthome.launcher.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.log10

/** Condição de uma regra de brilho. Todas as condições de uma regra precisam valer. */
@Serializable
sealed interface BrightnessCondition {

    /** Intervalo do dia; fim antes do início atravessa a meia-noite. */
    @Serializable
    @SerialName("time")
    data class Time(val startMinute: Int, val endMinute: Int) : BrightnessCondition

    /** Entidade do HA num estado ("on", "off"…). */
    @Serializable
    @SerialName("entity_state")
    data class EntityIs(val entityId: String, val state: String = "on") : BrightnessCondition

    /** Valor numérico de um sensor do HA (lux, temperatura…). */
    @Serializable
    @SerialName("entity_value")
    data class EntityValue(val entityId: String, val above: Double? = null, val below: Double? = null) : BrightnessCondition

    /** Sensor de luz do próprio aparelho, em lux. */
    @Serializable
    @SerialName("ambient")
    data class Ambient(val aboveLux: Float? = null, val belowLux: Float? = null) : BrightnessCondition

    @Serializable
    @SerialName("battery")
    data class BatteryLow(val belowPercent: Int = 20, val onlyUnplugged: Boolean = true) : BrightnessCondition

    /** Economia de energia do Android ligada. */
    @Serializable
    @SerialName("power_save")
    data object PowerSave : BrightnessCondition
}

/** O que a regra faz enquanto vale. */
@Serializable
sealed interface BrightnessAction {

    @Serializable
    @SerialName("level")
    data class Level(val percent: Int) : BrightnessAction

    /** Acompanha o sensor de luz entre [minPercent] e [maxPercent]. */
    @Serializable
    @SerialName("follow_ambient")
    data class FollowAmbient(val minPercent: Int = 5, val maxPercent: Int = 100) : BrightnessAction

    /** Modo noturno da central (preto absoluto) com este brilho. */
    @Serializable
    @SerialName("night")
    data class Night(val percent: Int = 8) : BrightnessAction

    /** Tela escura: preta e no brilho mínimo; um toque acende por alguns segundos. */
    @Serializable
    @SerialName("dark")
    data object Dark : BrightnessAction
}

@Serializable
data class BrightnessRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    /** Vazia = sempre (útil como última regra, "padrão"). */
    val conditions: List<BrightnessCondition> = emptyList(),
    val action: BrightnessAction = BrightnessAction.Level(50),
) {
    /** Entidades do HA de que a regra depende. */
    val entityIds: Set<String>
        get() = conditions.mapNotNullTo(HashSet()) {
            when (it) {
                is BrightnessCondition.EntityIs -> it.entityId
                is BrightnessCondition.EntityValue -> it.entityId
                else -> null
            }
        }

    val usesAmbient: Boolean
        get() = action is BrightnessAction.FollowAmbient || conditions.any { it is BrightnessCondition.Ambient }
}

@Serializable
data class SmartBrightnessSettings(
    val enabled: Boolean = true,
    /** Em ordem: a primeira que vale ganha. */
    val rules: List<BrightnessRule> = emptyList(),
    /** Quanto tempo a tela escura fica acesa depois de um toque. */
    val darkWakeSeconds: Int = 30,
) {
    fun moveRule(id: String, delta: Int): SmartBrightnessSettings {
        val from = rules.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, rules.lastIndex)
        if (to == from) return this
        return copy(rules = rules.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun upsert(rule: BrightnessRule) =
        copy(rules = if (rules.any { it.id == rule.id }) rules.map { if (it.id == rule.id) rule else it } else rules + rule)

    fun remove(id: String) = copy(rules = rules.filterNot { it.id == id })

    val entityIds: Set<String> get() = rules.filter { it.enabled }.flatMapTo(HashSet()) { it.entityIds }
    val usesAmbient: Boolean get() = enabled && rules.any { it.enabled && it.usesAmbient }
}

/** O que as regras sabem do mundo no momento. */
data class BrightnessInputs(
    val minuteOfDay: Int,
    /** Estado de cada entidade usada (entity_id → estado do HA). */
    val entityStates: Map<String, String> = emptyMap(),
    /** null = aparelho sem sensor de luz (ou ainda sem leitura). */
    val ambientLux: Float? = null,
    val batteryPercent: Int? = null,
    val charging: Boolean = false,
    val powerSave: Boolean = false,
)

/** Resultado: a regra que vale e o efeito dela (brilho 0..1; null = não muda o brilho). */
data class BrightnessDecision(val rule: BrightnessRule, val level: Float?, val night: Boolean, val dark: Boolean)

/** O que a janela da central deve usar, juntando brilho manual, modo noturno e regras. */
data class EffectiveDisplay(val windowBrightness: Float?, val nightMode: Boolean, val dark: Boolean, val ruleName: String?)

object BrightnessRules {

    fun matches(condition: BrightnessCondition, inputs: BrightnessInputs): Boolean = when (condition) {
        is BrightnessCondition.Time -> TimedWallpaper(id = "", startMinute = condition.startMinute, endMinute = condition.endMinute, wallpaper = Wallpaper())
            .covers(inputs.minuteOfDay)
        is BrightnessCondition.EntityIs -> inputs.entityStates[condition.entityId]?.equals(condition.state, ignoreCase = true) == true
        is BrightnessCondition.EntityValue -> {
            val value = inputs.entityStates[condition.entityId]?.toDoubleOrNull()
            value != null && (condition.above == null || value > condition.above) && (condition.below == null || value < condition.below)
        }
        is BrightnessCondition.Ambient -> {
            val lux = inputs.ambientLux
            lux != null && (condition.aboveLux == null || lux > condition.aboveLux) && (condition.belowLux == null || lux < condition.belowLux)
        }
        is BrightnessCondition.BatteryLow -> {
            val pct = inputs.batteryPercent
            pct != null && pct < condition.belowPercent && !(condition.onlyUnplugged && inputs.charging)
        }
        BrightnessCondition.PowerSave -> inputs.powerSave
    }

    /** Primeira regra ligada cujas condições valem todas; null se nenhuma. */
    fun evaluate(settings: SmartBrightnessSettings, inputs: BrightnessInputs): BrightnessDecision? {
        if (!settings.enabled) return null
        val rule = settings.rules.firstOrNull { r -> r.enabled && r.conditions.all { matches(it, inputs) } } ?: return null
        return when (val a = rule.action) {
            is BrightnessAction.Level -> BrightnessDecision(rule, a.percent / 100f, night = false, dark = false)
            is BrightnessAction.FollowAmbient -> BrightnessDecision(
                rule, inputs.ambientLux?.let { ambientLevel(it, a.minPercent, a.maxPercent) }, night = false, dark = false,
            )
            is BrightnessAction.Night -> BrightnessDecision(rule, a.percent / 100f, night = true, dark = false)
            BrightnessAction.Dark -> BrightnessDecision(rule, DisplaySettings.MIN_BRIGHTNESS, night = false, dark = true)
        }
    }

    /**
     * Brilho a partir da luz ambiente, em escala logarítmica (o olho percebe assim): escuro total
     * → [minPercent]; 1000 lx (sala bem iluminada, perto da janela) ou mais → [maxPercent].
     */
    fun ambientLevel(lux: Float, minPercent: Int, maxPercent: Int): Float {
        val lo = minPercent.coerceIn(1, 100) / 100f
        val hi = maxPercent.coerceIn(1, 100) / 100f
        val fraction = (log10(lux.coerceAtLeast(0f) + 1f) / log10(1001f)).coerceIn(0f, 1f)
        return (lo + (hi - lo) * fraction).coerceIn(DisplaySettings.MIN_BRIGHTNESS, 1f)
    }

    /**
     * Junta tudo, nesta ordem: modo noturno ligado à mão > regra (tela escura só enquanto não foi
     * acordada; ajuste manual feito durante a regra) > brilho manual.
     */
    fun effective(display: DisplaySettings, decision: BrightnessDecision?, awake: Boolean, manualOverride: Float?): EffectiveDisplay {
        if (display.nightMode) return EffectiveDisplay(display.windowBrightness, nightMode = true, dark = false, ruleName = null)
        if (decision == null || (decision.dark && awake)) return EffectiveDisplay(display.windowBrightness, nightMode = false, dark = false, ruleName = null)
        if (decision.dark) return EffectiveDisplay(DisplaySettings.MIN_BRIGHTNESS, nightMode = false, dark = true, ruleName = decision.rule.name)
        val level = (manualOverride ?: decision.level)?.coerceIn(DisplaySettings.MIN_BRIGHTNESS, 1f) ?: display.windowBrightness
        return EffectiveDisplay(level, nightMode = decision.night, dark = false, ruleName = decision.rule.name)
    }
}
