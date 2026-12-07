package br.smarthome.launcher.feature.settings.brightness

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.designsystem.TimeStepper
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.BrightnessAction
import br.smarthome.launcher.model.BrightnessCondition
import br.smarthome.launcher.model.BrightnessDecision
import br.smarthome.launcher.model.BrightnessRule
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.SmartBrightnessSettings
import java.text.NumberFormat

/** Modelos de regra prontos (a pessoa ajusta depois). */
private val TEMPLATES: List<Pair<String, () -> BrightnessRule>> = listOf(
    "Noite" to { BrightnessRule(DefaultLayouts.newId(), "Noite", conditions = listOf(BrightnessCondition.Time(22 * 60, 6 * 60)), action = BrightnessAction.Night(8)) },
    "Luz ambiente" to { BrightnessRule(DefaultLayouts.newId(), "Luz ambiente", action = BrightnessAction.FollowAmbient(5, 100)) },
    "Tela escura de madrugada" to { BrightnessRule(DefaultLayouts.newId(), "Madrugada", conditions = listOf(BrightnessCondition.Time(60, 6 * 60)), action = BrightnessAction.Dark) },
    "Bateria fraca" to { BrightnessRule(DefaultLayouts.newId(), "Bateria fraca", conditions = listOf(BrightnessCondition.BatteryLow(20, true)), action = BrightnessAction.Level(20)) },
    "Em branco" to { BrightnessRule(DefaultLayouts.newId(), "Nova regra", action = BrightnessAction.Level(50)) },
)

@Composable
fun SmartBrightnessScreen(viewModel: SmartBrightnessViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val decision by viewModel.decision.collectAsStateWithLifecycle()
    val lux by viewModel.ambientLux.collectAsStateWithLifecycle()
    val entities by viewModel.entities.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val rule = editing?.let { id -> settings.rules.firstOrNull { it.id == id } }

    ScreenScaffold(
        title = if (rule != null) "Regra de brilho" else "Brilho inteligente",
        onBack = { if (rule != null) editing = null else onBack() },
        subtitle = if (rule != null) rule.name else "A primeira regra que vale decide o brilho",
    ) {
        if (rule != null) {
            RuleEditor(
                rule, entities, viewModel.hasLightSensor, lux,
                onChange = viewModel::upsert,
                onDelete = { editing = null; viewModel.update { it.remove(rule.id) } },
            )
        } else {
            SmartBrightnessContent(
                settings, decision, lux, viewModel.hasLightSensor, entities,
                onChange = viewModel::update,
                onEdit = { editing = it },
                onAdd = { new -> viewModel.upsert(new); editing = new.id },
            )
        }
    }
}

private fun entityName(entities: Map<String, EntityState>): (String) -> String = { id -> entities[id]?.friendlyName ?: id }

private fun luxText(lux: Float?) = lux?.let { NumberFormat.getIntegerInstance().format(it.toLong()) + " lx" } ?: "aguardando leitura"

/** Lista de regras e estado atual (sem estado próprio; testável por captura de tela). */
@Composable
fun ColumnScope.SmartBrightnessContent(
    settings: SmartBrightnessSettings,
    decision: BrightnessDecision?,
    lux: Float?,
    hasLightSensor: Boolean,
    entities: Map<String, EntityState>,
    onChange: ((SmartBrightnessSettings) -> SmartBrightnessSettings) -> Unit,
    onEdit: (String) -> Unit,
    onAdd: (BrightnessRule) -> Unit,
) {
    val c = LauncherTheme.colors
    val name = entityName(entities)
    SettingsGroup("Agora") {
        SettingsRow(
            decision?.let { "Regra \"${it.rule.name}\"" } ?: "Nenhuma regra valendo",
            subtitle = decision?.let { describe(it.rule.action) + " · um ajuste no painel rápido vale até a próxima regra" }
                ?: "Vale o brilho escolhido no painel rápido",
            icon = Icons.Filled.BrightnessAuto, iconTint = if (decision != null) c.accent else c.textMuted, showChevron = false,
        )
        RowDivider()
        SettingsRow(
            "Sensor de luz do aparelho",
            subtitle = if (hasLightSensor) luxText(lux) else "Este aparelho não tem sensor de luz: use um sensor de luminosidade do Home Assistant",
            showChevron = false,
        )
    }
    SettingsGroup("Regras") {
        SwitchRow("Usar as regras", settings.enabled, { v -> onChange { it.copy(enabled = v) } }, subtitle = "Desligado, vale só o brilho manual")
        settings.rules.forEachIndexed { index, rule ->
            RowDivider()
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(rule.id) }.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (decision?.rule?.id == rule.id) "● " else "") + rule.name,
                        style = MaterialTheme.typography.titleSmall, color = if (rule.enabled) c.text else c.textMuted,
                    )
                    Text(describe(rule, name), style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                IconCircleButton(Icons.Filled.ArrowUpward, "Subir", { onChange { it.moveRule(rule.id, -1) } }, size = 32.dp, enabled = index > 0)
                IconCircleButton(Icons.Filled.ArrowDownward, "Descer", { onChange { it.moveRule(rule.id, 1) } }, size = 32.dp, enabled = index < settings.rules.lastIndex)
                Switch(
                    rule.enabled, { v -> onChange { s -> s.upsert(rule.copy(enabled = v)) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
        if (settings.rules.isEmpty()) {
            Text(
                "Nenhuma regra. Comece por um modelo abaixo e ajuste como quiser.",
                style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(20.dp),
            )
        }
        RowDivider()
        Text("Adicionar", style = MaterialTheme.typography.labelLarge, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TEMPLATES.forEach { (label, make) -> PillButton(label, onClick = { onAdd(make()) }, icon = Icons.Filled.Add, style = PillStyle.TONAL) }
        }
    }
    SettingsGroup("Tela escura") {
        ChoiceRow(
            "Fica acesa depois de um toque", listOf(10, 30, 60, 120), settings.darkWakeSeconds, { if (it < 60) "$it s" else "${it / 60} min" },
            { v -> onChange { it.copy(darkWakeSeconds = v) } }, subtitle = "Alertas também acendem a tela",
        )
    }
    Text(
        "As regras ajustam o brilho da central enquanto ela está na tela. Com a central fora da tela, vale o brilho do Android.",
        style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

// ------------------------------------------------------------------ editor

/** Domínios oferecidos para "entidade ligada/desligada" e para "valor de sensor". */
private val STATE_DOMAINS = setOf("light", "switch", "input_boolean", "binary_sensor", "fan", "media_player", "person", "device_tracker")
private val VALUE_DOMAINS = setOf("sensor", "number", "input_number")

@Composable
fun ColumnScope.RuleEditor(
    rule: BrightnessRule,
    entities: Map<String, EntityState>,
    hasLightSensor: Boolean,
    lux: Float?,
    onChange: (BrightnessRule) -> Unit,
    onDelete: () -> Unit,
) {
    val c = LauncherTheme.colors
    val name = entityName(entities)
    var picking by remember(rule.id) { mutableStateOf<((String) -> Unit)?>(null) }
    var pickingDomains by remember(rule.id) { mutableStateOf(STATE_DOMAINS) }
    fun pick(domains: Set<String>, then: (String) -> Unit) {
        pickingDomains = domains
        picking = then
    }

    SettingsGroup("Regra") {
        var title by remember(rule.id) { mutableStateOf(rule.name) }
        LaunchedEffect(rule.name) { if (rule.name != title.trim()) title = rule.name }
        LabeledTextField("Nome", title, { title = it; onChange(rule.copy(name = it.trim().ifEmpty { "Regra" })) }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
        SwitchRow("Ligada", rule.enabled, { onChange(rule.copy(enabled = it)) })
        Text(
            "Resumo: " + describe(rule, name), style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }

    SettingsGroup("Quando (todas as condições)") {
        if (rule.conditions.isEmpty()) {
            Text("Sem condições: a regra vale sempre (deixe-a por último).", style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(20.dp))
        }
        rule.conditions.forEachIndexed { index, condition ->
            if (index > 0) RowDivider()
            fun replace(new: BrightnessCondition) = onChange(rule.copy(conditions = rule.conditions.toMutableList().also { it[index] = new }))
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(describe(condition, name).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                IconCircleButton(Icons.Filled.Close, "Remover condição", { onChange(rule.copy(conditions = rule.conditions.filterIndexed { i, _ -> i != index })) }, size = 34.dp)
            }
            ConditionEditor(condition, name, hasLightSensor, lux, ::replace, onPick = ::pick)
        }
        RowDivider()
        Text("Adicionar condição", style = MaterialTheme.typography.labelLarge, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            fun add(cond: BrightnessCondition) = onChange(rule.copy(conditions = rule.conditions + cond))
            PillButton("Horário", onClick = { add(BrightnessCondition.Time(22 * 60, 6 * 60)) }, style = PillStyle.TONAL)
            PillButton("Entidade ligada/desligada", onClick = { pick(STATE_DOMAINS) { add(BrightnessCondition.EntityIs(it, "on")) } }, style = PillStyle.TONAL)
            PillButton("Valor de sensor do HA", onClick = { pick(VALUE_DOMAINS) { add(BrightnessCondition.EntityValue(it, below = 50.0)) } }, style = PillStyle.TONAL)
            PillButton("Luz ambiente", onClick = { add(BrightnessCondition.Ambient(belowLux = 10f)) }, style = PillStyle.TONAL)
            PillButton("Bateria fraca", onClick = { add(BrightnessCondition.BatteryLow()) }, style = PillStyle.TONAL)
            PillButton("Economia de energia", onClick = { add(BrightnessCondition.PowerSave) }, style = PillStyle.TONAL)
        }
    }

    SettingsGroup("Então") {
        val kinds = listOf("level", "ambient", "night", "dark")
        val current = when (rule.action) {
            is BrightnessAction.Level -> "level"
            is BrightnessAction.FollowAmbient -> "ambient"
            is BrightnessAction.Night -> "night"
            BrightnessAction.Dark -> "dark"
        }
        ChoiceRow(
            "Ação", kinds, current,
            { when (it) { "level" -> "Brilho fixo"; "ambient" -> "Seguir luz ambiente"; "night" -> "Modo noturno"; else -> "Tela escura" } },
            { kind ->
                onChange(
                    rule.copy(
                        action = when (kind) {
                            "level" -> BrightnessAction.Level(50)
                            "ambient" -> BrightnessAction.FollowAmbient()
                            "night" -> BrightnessAction.Night()
                            else -> BrightnessAction.Dark
                        },
                    ),
                )
            },
        )
        when (val a = rule.action) {
            is BrightnessAction.Level -> PercentSlider("Brilho", a.percent) { onChange(rule.copy(action = a.copy(percent = it))) }
            is BrightnessAction.FollowAmbient -> {
                if (!hasLightSensor) {
                    Text("Este aparelho não tem sensor de luz: a regra não muda o brilho.", style = MaterialTheme.typography.bodySmall, color = c.warning, modifier = Modifier.padding(horizontal = 20.dp))
                }
                PercentSlider("Mínimo (escuro)", a.minPercent) { onChange(rule.copy(action = a.copy(minPercent = it.coerceAtMost(a.maxPercent)))) }
                PercentSlider("Máximo (claro)", a.maxPercent) { onChange(rule.copy(action = a.copy(maxPercent = it.coerceAtLeast(a.minPercent)))) }
            }
            is BrightnessAction.Night -> PercentSlider("Brilho no modo noturno", a.percent) { onChange(rule.copy(action = a.copy(percent = it))) }
            BrightnessAction.Dark -> Text(
                "Tela preta no brilho mínimo. Um toque acende por alguns segundos; alertas também acendem.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }

    PillButton("Excluir regra", onClick = onDelete, icon = Icons.Filled.DeleteOutline, style = PillStyle.OUTLINE, modifier = Modifier.padding(16.dp))

    picking?.let { then ->
        EntityPickerDialog(entities, pickingDomains, onPick = { picking = null; then(it) }, onDismiss = { picking = null })
    }
}

@Composable
private fun PercentSlider(title: String, percent: Int, onCommit: (Int) -> Unit) {
    var local by remember { mutableFloatStateOf(percent / 100f) }
    LaunchedEffect(percent) { local = percent / 100f }
    SliderRow(title, local, { local = it }, valueRange = 0.01f..1f, onValueChangeFinished = { onCommit((local * 100).toInt().coerceIn(1, 100)) })
}

@Composable
private fun ConditionEditor(
    condition: BrightnessCondition,
    name: (String) -> String,
    hasLightSensor: Boolean,
    lux: Float?,
    onChange: (BrightnessCondition) -> Unit,
    onPick: (Set<String>, (String) -> Unit) -> Unit,
) {
    val c = LauncherTheme.colors
    when (condition) {
        is BrightnessCondition.Time -> {
            TimeStepper("Começa", condition.startMinute, step = 15) { onChange(condition.copy(startMinute = it)) }
            TimeStepper("Termina", condition.endMinute, step = 15) { onChange(condition.copy(endMinute = it)) }
        }
        is BrightnessCondition.EntityIs -> {
            SettingsRow(name(condition.entityId), subtitle = condition.entityId, icon = Icons.Filled.Edit, onClick = { onPick(STATE_DOMAINS) { onChange(condition.copy(entityId = it)) } })
            ChoiceRow("Estado", listOf("on", "off"), condition.state.lowercase(), { if (it == "on") "Ligado" else "Desligado" }, { onChange(condition.copy(state = it)) })
        }
        is BrightnessCondition.EntityValue -> {
            SettingsRow(name(condition.entityId), subtitle = condition.entityId, icon = Icons.Filled.Edit, onClick = { onPick(VALUE_DOMAINS) { onChange(condition.copy(entityId = it)) } })
            NumberField("Acima de", condition.above) { onChange(condition.copy(above = it)) }
            NumberField("Abaixo de", condition.below) { onChange(condition.copy(below = it)) }
        }
        is BrightnessCondition.Ambient -> {
            Text(
                if (hasLightSensor) "Leitura agora: ${luxText(lux)}" else "Este aparelho não tem sensor de luz: esta condição nunca vale.",
                style = MaterialTheme.typography.bodySmall, color = if (hasLightSensor) c.textMuted else c.warning, modifier = Modifier.padding(horizontal = 20.dp),
            )
            NumberField("Acima de (lx)", condition.aboveLux?.toDouble()) { onChange(condition.copy(aboveLux = it?.toFloat())) }
            NumberField("Abaixo de (lx)", condition.belowLux?.toDouble()) { onChange(condition.copy(belowLux = it?.toFloat())) }
        }
        is BrightnessCondition.BatteryLow -> {
            ChoiceRow("Abaixo de", listOf(10, 15, 20, 30, 50), condition.belowPercent, { "$it%" }, { onChange(condition.copy(belowPercent = it)) })
            SwitchRow("Só fora da tomada", condition.onlyUnplugged, { onChange(condition.copy(onlyUnplugged = it)) })
        }
        BrightnessCondition.PowerSave -> Spacer(Modifier.padding(4.dp))
    }
}

/** Campo numérico: vazio = sem limite. */
@Composable
private fun NumberField(label: String, value: Double?, onChange: (Double?) -> Unit) {
    val format = remember { NumberFormat.getNumberInstance() }
    var text by remember { mutableStateOf(value?.let(format::format).orEmpty()) }
    LabeledTextField(
        label, text,
        {
            text = it
            val parsed = it.trim().replace(',', '.').toDoubleOrNull()
            if (it.isBlank() || parsed != null) onChange(parsed)
        },
        keyboardType = KeyboardType.Decimal,
        placeholder = "sem limite",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
}

@Composable
private fun EntityPickerDialog(entities: Map<String, EntityState>, domains: Set<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LauncherTheme.colors
    var query by remember { mutableStateOf("") }
    val list = remember(entities, domains, query) {
        val q = query.trim().lowercase()
        entities.values.filter { it.domain in domains && (q.isEmpty() || it.entityId.lowercase().contains(q) || it.friendlyName.lowercase().contains(q)) }
            .sortedBy { it.friendlyName.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text("Escolha a entidade", color = c.text) },
        text = {
            Column {
                LabeledTextField("Buscar", query, { query = it }, placeholder = "Nome ou entity_id")
                if (entities.isEmpty()) {
                    Text("Conecte o Home Assistant para listar as entidades.", color = c.textMuted, modifier = Modifier.padding(top = 12.dp))
                }
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                    list.take(80).forEach { e ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(e.entityId) }.padding(vertical = 8.dp)) {
                            Text(e.friendlyName, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${e.entityId} · ${e.state}", style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = c.textMuted) } },
    )
}
