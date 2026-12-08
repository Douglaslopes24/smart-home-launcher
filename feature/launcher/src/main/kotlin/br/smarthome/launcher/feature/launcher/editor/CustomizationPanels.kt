package br.smarthome.launcher.feature.launcher.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.IconCatalog
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.feature.launcher.picker.EntityPicker
import br.smarthome.launcher.feature.launcher.picker.IconPicker
import br.smarthome.launcher.feature.launcher.widgets.rememberEntity
import br.smarthome.launcher.model.DateStyle
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.HourFormat
import br.smarthome.launcher.model.ItemSize
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.StackArrangement
import br.smarthome.launcher.model.StackItem
import br.smarthome.launcher.model.StackSpec
import br.smarthome.launcher.model.TextAlignment
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetDetail
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetPart

// --- O que mostrar ---------------------------------------------------------------------------

/** O texto de cada parte no editor, conforme o tipo de widget. */
internal fun partLabel(kind: WidgetKind, part: WidgetPart): String = when {
    part == WidgetPart.BAR && kind == WidgetKind.LIGHT -> "Barra de brilho"
    part == WidgetPart.BAR && kind == WidgetKind.WEATHER -> "Previsão"
    part == WidgetPart.STATE && kind == WidgetKind.SENSOR -> "Valor"
    part == WidgetPart.STATE && kind == WidgetKind.WEATHER -> "Condição"
    part == WidgetPart.STATE && kind == WidgetKind.MEDIA -> "O que está tocando"
    part == WidgetPart.NAME && kind == WidgetKind.MEDIA -> "Artista e aparelho"
    part == WidgetPart.CONTROLS && kind == WidgetKind.CLIMATE -> "Botões de temperatura"
    part == WidgetPart.CONTROLS && kind == WidgetKind.TOGGLE -> "Chave liga/desliga"
    part == WidgetPart.INFO -> when (kind) {
        WidgetKind.LIGHT -> "Temperatura de cor e última mudança"
        WidgetKind.CLIMATE -> "Ventilação, modo e oscilação"
        WidgetKind.WEATHER -> "Vento e sensação térmica"
        WidgetKind.ACTION -> "Última execução"
        else -> "Última mudança"
    }
    else -> part.label
}

/** A parte aparece de fato (inclui as opções antigas "Ícone" do sensor e "Barra de brilho" da luz). */
private fun Widget.showsPart(part: WidgetPart): Boolean {
    val spec = spec
    return style.shows(part) && when {
        part == WidgetPart.ICON && spec is SensorSpec -> spec.showIcon
        part == WidgetPart.BAR && spec is LightSpec -> spec.showBrightness
        else -> true
    }
}

private fun Widget.togglePart(part: WidgetPart, actions: EditorActions) {
    val spec = spec
    // Opções antigas desligadas no próprio widget: ligar aqui liga as duas.
    when {
        part == WidgetPart.ICON && spec is SensorSpec && !spec.showIcon -> {
            actions.updateSpec(spec.copy(showIcon = true), "icon")
            if (!style.shows(part)) actions.updateStyle(style.togglePart(part), "parts")
        }
        part == WidgetPart.BAR && spec is LightSpec && !spec.showBrightness -> {
            actions.updateSpec(spec.copy(showBrightness = true), "brightness")
            if (!style.shows(part)) actions.updateStyle(style.togglePart(part), "parts")
        }
        else -> actions.updateStyle(style.togglePart(part), "parts")
    }
}

/**
 * Nível de detalhe (simples, padrão, completo), cada parte uma a uma e o ícone. Nome e estado
 * não podem sumir os dois ao mesmo tempo (o cartão ficaria sem texto).
 */
@Composable
internal fun DisplayOptions(widget: Widget, actions: EditorActions, onPickIcon: () -> Unit) {
    val kind = WidgetCatalog.kindOf(widget.spec)
    val parts = WidgetCatalog.parts(kind)
    if (parts.isEmpty()) return
    val st = widget.style
    PanelSection("O que mostrar")
    ChoiceRow(
        "Nível de detalhe", WidgetDetail.entries, st.detail, { it.label },
        { actions.updateStyle(st.withDetail(it), "detail") },
        subtitle = st.detail.description + if (st.parts != null) " · personalizado" else "",
    )
    parts.forEach { part ->
        val on = widget.showsPart(part)
        val lastText = on && (part == WidgetPart.NAME || part == WidgetPart.STATE) &&
            !(widget.showsPart(if (part == WidgetPart.NAME) WidgetPart.STATE else WidgetPart.NAME))
        SwitchRow(
            partLabel(kind, part), on, { widget.togglePart(part, actions) },
            enabled = !lastText,
            subtitle = if (lastText) "Nome ou estado precisa ficar visível" else null,
        )
    }
    if (widget.showsPart(WidgetPart.ICON)) {
        val chosen = IconCatalog.find(st.icon)
        SettingsRow(
            "Trocar o ícone", subtitle = chosen?.label ?: "Padrão do tipo (muda com o estado)",
            icon = chosen?.icon ?: kind.icon(), onClick = onPickIcon,
        )
    }
}

@Composable
internal fun WidgetIconPicker(widget: Widget, actions: EditorActions, onDone: () -> Unit) {
    val kind = WidgetCatalog.kindOf(widget.spec)
    IconPicker(
        "Ícone do widget", widget.style.icon, kind.icon(),
        onPick = { actions.updateStyle(widget.style.copy(icon = it), "icon"); onDone() },
        onBack = onDone,
    )
}

// --- Relógio: extras -------------------------------------------------------------------------

@Composable
internal fun ClockExtraOptions(widgetId: String, spec: br.smarthome.launcher.model.ClockSpec, actions: EditorActions) {
    var pickingWeather by rememberSaveable(widgetId) { mutableStateOf(false) }
    if (pickingWeather) {
        EntityPicker(
            "Tempo ao lado da hora", setOf("weather"), current = spec.weatherEntityId,
            onPick = { actions.updateSpec(spec.copy(weatherEntityId = it), "weather"); pickingWeather = false },
            onBack = { pickingWeather = false },
        )
        return
    }
    if (spec.showDate) {
        ChoiceRow("Formato da data", DateStyle.entries, spec.dateStyle, { it.label }, { actions.updateSpec(spec.copy(dateStyle = it), "dateStyle") })
    }
    SwitchRow("Saudação", spec.greeting, { actions.updateSpec(spec.copy(greeting = it), "greeting") }, subtitle = "\"Bom dia\", \"Boa tarde\" ou \"Boa noite\" acima da hora")
    val weather = spec.weatherEntityId?.let { rememberEntity(it) }
    SettingsRow(
        "Tempo", subtitle = when {
            spec.weatherEntityId == null -> "Desligado · toque para escolher a entidade de tempo"
            weather != null -> "${weather.friendlyName}: ícone e temperatura ao lado da hora"
            else -> "${spec.weatherEntityId} · não encontrada"
        },
        icon = Icons.Filled.Cloud, onClick = { pickingWeather = true },
    )
    if (spec.weatherEntityId != null) {
        PillButton(
            "Tirar o tempo", onClick = { actions.updateSpec(spec.copy(weatherEntityId = null), "weather") }, style = PillStyle.OUTLINE,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
    }
    if (!spec.style.analog || spec.showDate || spec.greeting) {
        ChoiceRow("Alinhamento", TextAlignment.entries, spec.alignment, { it.label }, { actions.updateSpec(spec.copy(alignment = it), "alignment") })
    }
}

// --- Cartão combinado ------------------------------------------------------------------------

private enum class NewItem(val label: String, val icon: ImageVector) {
    CLOCK("Relógio", Icons.Filled.Schedule),
    DATE("Data", Icons.Filled.CalendarToday),
    GREETING("Saudação", Icons.Filled.WavingHand),
    WEATHER("Tempo", Icons.Filled.Cloud),
    ENTITY("Entidade", Icons.Filled.Hub),
    TEXT("Texto", Icons.Filled.TextFields),
}

private fun StackItem.icon(): ImageVector = when (this) {
    is StackItem.Clock -> Icons.Filled.Schedule
    is StackItem.Date -> Icons.Filled.CalendarToday
    is StackItem.Greeting -> Icons.Filled.WavingHand
    is StackItem.Weather -> Icons.Filled.Cloud
    is StackItem.Entity -> IconCatalog.icon(icon) ?: EntityIcons.forEntity(entityId.substringBefore('.'))
    is StackItem.Text -> Icons.Filled.TextFields
}

/** Sub-telas do editor do cartão (escolher entidade ou ícone para um item). */
private sealed interface StackPicking {
    data class NewEntity(val weather: Boolean) : StackPicking
    data class ItemEntity(val itemId: String) : StackPicking
    data class ItemIcon(val itemId: String) : StackPicking
}

@Composable
internal fun StackOptions(widgetId: String, spec: StackSpec, actions: EditorActions) {
    var picking by remember(widgetId) { mutableStateOf<StackPicking?>(null) }
    var expanded by rememberSaveable(widgetId) { mutableStateOf<String?>(null) }
    fun update(s: StackSpec, key: String) = actions.updateSpec(s, key)

    when (val p = picking) {
        is StackPicking.NewEntity -> {
            EntityPicker(
                if (p.weather) "Tempo: escolha a entidade" else "Entidade do cartão",
                if (p.weather) setOf("weather") else ENTITY_DOMAINS, current = null,
                onPick = {
                    val id = DefaultLayouts.newId()
                    update(spec.add(if (p.weather) StackItem.Weather(id, it) else StackItem.Entity(id, it)), "items")
                    expanded = id
                    picking = null
                },
                onBack = { picking = null },
            )
            return
        }
        is StackPicking.ItemEntity -> {
            val item = spec.items.firstOrNull { it.id == p.itemId }
            EntityPicker(
                "Trocar a entidade", if (item is StackItem.Weather) setOf("weather") else ENTITY_DOMAINS, current = item?.entityId,
                onPick = { id ->
                    when (item) {
                        is StackItem.Weather -> update(spec.replace(item.copy(entityId = id)), "items")
                        is StackItem.Entity -> update(spec.replace(item.copy(entityId = id)), "items")
                        else -> Unit
                    }
                    picking = null
                },
                onBack = { picking = null },
            )
            return
        }
        is StackPicking.ItemIcon -> {
            val item = spec.items.firstOrNull { it.id == p.itemId } as? StackItem.Entity
            IconPicker(
                "Ícone do item", item?.icon, EntityIcons.forEntity(item?.entityId?.substringBefore('.') ?: ""),
                onPick = { key -> item?.let { update(spec.replace(it.copy(icon = key)), "items") }; picking = null },
                onBack = { picking = null },
            )
            return
        }
        null -> Unit
    }

    ChoiceRow("Disposição", StackArrangement.entries, spec.arrangement, { it.label }, { update(spec.copy(arrangement = it), "arrangement") })
    ChoiceRow("Alinhamento", TextAlignment.entries, spec.alignment, { it.label }, { update(spec.copy(alignment = it), "alignment") })
    SwitchRow("Ícones", spec.showIcons, { update(spec.copy(showIcons = it), "icons") }, subtitle = "Ao lado da data, do tempo, da saudação e das entidades")

    PanelSection("Itens do cartão")
    if (spec.items.isEmpty()) {
        Text(
            "Nenhum item ainda. Adicione abaixo.", style = MaterialTheme.typography.bodyMedium, color = LauncherTheme.colors.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
    spec.items.forEachIndexed { index, item ->
        if (index > 0) RowDivider()
        StackItemRow(
            item, index, spec.items.size, expanded == item.id,
            onToggle = { expanded = if (expanded == item.id) null else item.id },
            onMove = { update(spec.move(item.id, it), "items") },
            onRemove = { update(spec.remove(item.id), "items") },
        )
        if (expanded == item.id) {
            StackItemEditor(
                item,
                onChange = { update(spec.replace(it), "item-${item.id}") },
                onPickEntity = { picking = StackPicking.ItemEntity(item.id) },
                onPickIcon = { picking = StackPicking.ItemIcon(item.id) },
            )
        }
    }

    PanelSection("Adicionar")
    NewItem.entries.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { kind ->
                PillButton(
                    kind.label, icon = kind.icon, style = PillStyle.TONAL, modifier = Modifier.weight(1f),
                    onClick = {
                        val id = DefaultLayouts.newId()
                        when (kind) {
                            NewItem.CLOCK -> update(spec.add(StackItem.Clock(id)), "items")
                            NewItem.DATE -> update(spec.add(StackItem.Date(id)), "items")
                            NewItem.GREETING -> update(spec.add(StackItem.Greeting(id)), "items")
                            NewItem.TEXT -> update(spec.add(StackItem.Text(id)), "items")
                            NewItem.WEATHER -> { picking = StackPicking.NewEntity(weather = true); return@PillButton }
                            NewItem.ENTITY -> { picking = StackPicking.NewEntity(weather = false); return@PillButton }
                        }
                        expanded = id
                    },
                )
            }
        }
    }
}

/** Domínios que fazem sentido como linha de texto num cartão. */
private val ENTITY_DOMAINS = setOf(
    "sensor", "binary_sensor", "light", "switch", "input_boolean", "fan", "climate", "cover", "lock",
    "media_player", "alarm_control_panel", "scene", "script", "button", "person", "device_tracker",
    "input_number", "input_select", "input_text", "sun", "automation", "humidifier", "water_heater", "vacuum",
)

@Composable
private fun StackItemRow(
    item: StackItem,
    index: Int,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val entity = item.entityId?.let { rememberEntity(it) }
    val summary = when (item) {
        is StackItem.Clock -> item.hourFormat.label + if (item.showSeconds) " · com segundos" else ""
        is StackItem.Date -> item.style.label
        is StackItem.Greeting -> item.name.ifBlank { "Sem nome" }
        is StackItem.Weather -> entity?.friendlyName ?: item.entityId
        is StackItem.Entity -> item.title ?: entity?.friendlyName ?: item.entityId
        is StackItem.Text -> item.text
    } + " · ${item.size.label.lowercase()}"
    SettingsRow(
        item.label, subtitle = summary, icon = item.icon(), onClick = onToggle, showChevron = false,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconCircleButton(Icons.Filled.ArrowUpward, "Subir", { onMove(-1) }, size = 34.dp, enabled = index > 0)
                IconCircleButton(Icons.Filled.ArrowDownward, "Descer", { onMove(1) }, size = 34.dp, enabled = index < count - 1)
                IconCircleButton(Icons.Filled.DeleteOutline, "Remover", onRemove, size = 34.dp)
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = LauncherTheme.colors.textMuted)
            }
        },
    )
}

@Composable
private fun StackItemEditor(item: StackItem, onChange: (StackItem) -> Unit, onPickEntity: () -> Unit, onPickIcon: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp)) {
        ChoiceRow("Tamanho", ItemSize.entries, item.size, { it.label }, { onChange(item.withSize(it)) })
        when (item) {
            is StackItem.Clock -> {
                ChoiceRow("Formato da hora", HourFormat.entries, item.hourFormat, { it.label }, { onChange(item.copy(hourFormat = it)) })
                SwitchRow("Segundos", item.showSeconds, { onChange(item.copy(showSeconds = it)) })
                SwitchRow("Negrito", item.bold, { onChange(item.copy(bold = it)) })
            }
            is StackItem.Date -> ChoiceRow("Formato", DateStyle.entries, item.style, { it.label }, { onChange(item.copy(style = it)) })
            is StackItem.Greeting -> TextItemField("Nome (opcional)", item.id, item.name, "Ex.: Ana") { onChange(item.copy(name = it)) }
            is StackItem.Weather -> {
                SettingsRow("Entidade", subtitle = item.entityId, icon = Icons.Filled.Cloud, onClick = onPickEntity)
                SwitchRow("Condição", item.showCondition, { onChange(item.copy(showCondition = it)) })
                SwitchRow("Umidade", item.showHumidity, { onChange(item.copy(showHumidity = it)) })
            }
            is StackItem.Entity -> {
                SettingsRow("Entidade", subtitle = item.entityId, icon = Icons.Filled.Hub, onClick = onPickEntity)
                TextItemField("Nome exibido", item.id, item.title.orEmpty(), "Em branco, usa o do Home Assistant") { onChange(item.copy(title = it.ifBlank { null })) }
                SwitchRow("Mostrar o nome", item.showName, { onChange(item.copy(showName = it)) })
                SettingsRow(
                    "Ícone", subtitle = IconCatalog.find(item.icon)?.label ?: "Padrão da entidade",
                    icon = IconCatalog.icon(item.icon) ?: EntityIcons.forEntity(item.entityId.substringBefore('.')), onClick = onPickIcon,
                )
            }
            is StackItem.Text -> TextItemField("Texto", item.id, item.text, null) { onChange(item.copy(text = it)) }
        }
    }
}

/** Campo com estado local (o cursor não pula enquanto o rascunho é salvo). */
@Composable
private fun TextItemField(label: String, key: String, value: String, placeholder: String?, onChange: (String) -> Unit) {
    var text by remember(key) { mutableStateOf(value) }
    LaunchedEffect(value) { if (value != text) text = value }
    LabeledTextField(
        label, text, { text = it; onChange(it) }, placeholder = placeholder,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
}


// --- Apps escolhidos -------------------------------------------------------------------------

@Composable
internal fun AppsOptions(widgetId: String, spec: br.smarthome.launcher.model.AppsSpec, actions: EditorActions) {
    val env = br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment.current
    val installed by env.installedApps.collectAsStateWithLifecycle()
    var picking by rememberSaveable(widgetId) { mutableStateOf(false) }
    if (picking) {
        br.smarthome.launcher.feature.launcher.picker.AppPicker(
            installed, env::appIcon,
            exclude = { app -> spec.apps.any { br.smarthome.launcher.feature.launcher.widgets.findApp(listOf(app), it) != null } },
            onPick = { app ->
                actions.updateSpec(
                    spec.add(br.smarthome.launcher.model.AppShortcut(DefaultLayouts.newId(), app.packageName, app.component.className, app.label, app.userSerial)),
                    "apps",
                )
                picking = false
            },
            onBack = { picking = false },
        )
        return
    }
    SwitchRow("Nome dos apps", spec.showLabels, { actions.updateSpec(spec.copy(showLabels = it), "labels") })
    ChoiceRow(
        "Colunas", listOf(0, 1, 2, 3, 4, 5, 6), spec.columns, { if (it == 0) "Automático" else "$it" },
        { actions.updateSpec(spec.copy(columns = it), "columns") },
        subtitle = "Automático usa o maior ícone que couber no tamanho do widget",
    )
    PanelSection("Apps")
    if (spec.apps.isEmpty()) {
        Text(
            "Nenhum app ainda. A central não mostra a gaveta com todos os apps: aqui você escolhe só os que quer à mão.",
            style = MaterialTheme.typography.bodyMedium, color = LauncherTheme.colors.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
    spec.apps.forEachIndexed { index, shortcut ->
        if (index > 0) RowDivider()
        val app = br.smarthome.launcher.feature.launcher.widgets.findApp(installed, shortcut)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (app != null) {
                br.smarthome.launcher.feature.launcher.drawer.AppIcon(app, 36.dp, env::appIcon)
            } else {
                Icon(Icons.Filled.DeleteOutline, null, tint = LauncherTheme.colors.textMuted)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(app?.label ?: shortcut.label, style = MaterialTheme.typography.titleSmall, color = LauncherTheme.colors.text)
                if (app == null) Text("Não está instalado", style = MaterialTheme.typography.bodySmall, color = LauncherTheme.colors.textMuted)
            }
            IconCircleButton(Icons.Filled.ArrowUpward, "Subir", { actions.updateSpec(spec.move(shortcut.id, -1), "apps") }, size = 34.dp, enabled = index > 0)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(2.dp))
            IconCircleButton(Icons.Filled.ArrowDownward, "Descer", { actions.updateSpec(spec.move(shortcut.id, 1), "apps") }, size = 34.dp, enabled = index < spec.apps.lastIndex)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(2.dp))
            IconCircleButton(Icons.Filled.DeleteOutline, "Remover", { actions.updateSpec(spec.remove(shortcut.id), "apps") }, size = 34.dp)
        }
    }
    PillButton(
        "Adicionar app", onClick = { picking = true }, icon = Icons.Filled.Add, style = PillStyle.TONAL,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
}
