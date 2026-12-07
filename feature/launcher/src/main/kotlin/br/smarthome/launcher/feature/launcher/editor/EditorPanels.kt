package br.smarthome.launcher.feature.launcher.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.ColorSwatchRow
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.rememberEntity
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.Accents
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ClockStyle
import br.smarthome.launcher.model.ConnectivitySpec
import br.smarthome.launcher.model.DateLayout
import br.smarthome.launcher.model.DateSpec
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.EntityWidgetSpec
import br.smarthome.launcher.model.FontChoice
import br.smarthome.launcher.model.ForecastMode
import br.smarthome.launcher.model.HourFormat
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.TextAlignment
import br.smarthome.launcher.model.TextSpec
import br.smarthome.launcher.model.WeatherSpec
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetStyle

private val TEXT_COLORS = listOf(0xFFFFFFFF, 0xFFE5E7EB, 0xFF9CA3AF, 0xFF111827) + Accents.all.filter { it != Accents.WHITE }

fun WidgetKind.icon(): ImageVector = when (this) {
    WidgetKind.CLOCK -> Icons.Filled.Schedule
    WidgetKind.DATE -> Icons.Filled.CalendarToday
    WidgetKind.CONNECTIVITY -> Icons.Filled.Wifi
    WidgetKind.TEXT -> Icons.Filled.TextFields
    WidgetKind.SENSOR -> Icons.Filled.Sensors
    WidgetKind.WEATHER -> Icons.Filled.WbSunny
    WidgetKind.CLIMATE -> Icons.Filled.Thermostat
    WidgetKind.ACTION -> Icons.Filled.AutoAwesome
    else -> EntityIcons.forEntity(domains.first())
}

// --- Configurar widget -----------------------------------------------------------------------

@Composable
internal fun WidgetConfigContent(widget: Widget, actions: EditorActions) {
    PanelSection("Conteúdo")
    when (val spec = widget.spec) {
        is ClockSpec -> ClockOptions(spec, actions)
        is DateSpec -> DateOptions(spec, actions)
        is ConnectivitySpec -> ConnectivityOptions(spec, actions)
        is TextSpec -> TextOptions(widget.id, spec, actions)
        is EntityWidgetSpec -> EntityOptions(widget.id, spec, actions)
    }
    PanelSection("Aparência")
    StyleOptions(widget, actions)
    PillButton(
        "Restaurar aparência padrão", onClick = actions::resetStyle, icon = Icons.Filled.RestartAlt, style = PillStyle.OUTLINE,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
}

@Composable
private fun ClockOptions(spec: ClockSpec, actions: EditorActions) {
    ChoiceRow("Estilo", ClockStyle.entries, spec.style, { it.label }, { actions.updateSpec(spec.copy(style = it), "style") })
    ChoiceRow("Formato da hora", HourFormat.entries, spec.hourFormat, { it.label }, { actions.updateSpec(spec.copy(hourFormat = it), "hourFormat") })
    SwitchRow("Segundos", spec.showSeconds, { actions.updateSpec(spec.copy(showSeconds = it), "seconds") })
    SwitchRow("Data abaixo do relógio", spec.showDate, { actions.updateSpec(spec.copy(showDate = it), "date") })
    SwitchRow(
        "Animações", spec.animated, { actions.updateSpec(spec.copy(animated = it), "animated") },
        subtitle = "Dois-pontos piscando e movimento contínuo dos segundos",
    )
}

@Composable
private fun DateOptions(spec: DateSpec, actions: EditorActions) {
    SwitchRow("Dia da semana", spec.showWeekday, { actions.updateSpec(spec.copy(showWeekday = it), "weekday") })
    SwitchRow("Ano", spec.showYear, { actions.updateSpec(spec.copy(showYear = it), "year") })
    if (spec.showWeekday) {
        ChoiceRow("Disposição", DateLayout.entries, spec.layout, { it.label }, { actions.updateSpec(spec.copy(layout = it), "layout") })
    }
}

@Composable
private fun ConnectivityOptions(spec: ConnectivitySpec, actions: EditorActions) {
    // Pelo menos uma linha precisa ficar ligada, ou o widget ficaria vazio.
    SwitchRow(
        "Rede do aparelho", spec.showNetwork, { actions.updateSpec(spec.copy(showNetwork = it), "network") },
        enabled = !spec.showNetwork || spec.showHomeAssistant,
    )
    SwitchRow(
        "Home Assistant", spec.showHomeAssistant, { actions.updateSpec(spec.copy(showHomeAssistant = it), "ha") },
        enabled = !spec.showHomeAssistant || spec.showNetwork,
    )
}

@Composable
private fun TextOptions(widgetId: String, spec: TextSpec, actions: EditorActions) {
    // Estado local para o cursor não pular enquanto o rascunho é atualizado.
    var text by remember(widgetId) { mutableStateOf(spec.text) }
    LaunchedEffect(spec.text) { if (spec.text != text) text = spec.text }
    LabeledTextField(
        "Texto", text,
        onValueChange = { text = it; actions.updateSpec(spec.copy(text = it), "text") },
        singleLine = false,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    ChoiceRow("Alinhamento", TextAlignment.entries, spec.alignment, { it.label }, { actions.updateSpec(spec.copy(alignment = it), "alignment") })
}

@Composable
private fun EntityOptions(widgetId: String, spec: EntityWidgetSpec, actions: EditorActions) {
    var picking by rememberSaveable(widgetId) { mutableStateOf(false) }
    if (picking) {
        EntityPicker(
            WidgetCatalog.kindOf(spec), current = spec.entityId,
            onPick = { actions.updateSpec(spec.withEntity(it), "entity"); picking = false },
            onBack = { picking = false },
        )
        return
    }
    val entity = rememberEntity(spec.entityId)
    SettingsRow(
        "Entidade",
        subtitle = entity?.let { "${it.friendlyName} · ${it.entityId}" } ?: "${spec.entityId} · não encontrada",
        icon = EntityIcons.forEntity(spec.entityId.substringBefore('.'), entity?.deviceClass),
        onClick = { picking = true },
    )
    // Estado local para o cursor não pular enquanto o rascunho é atualizado.
    var title by remember(widgetId) { mutableStateOf(spec.title.orEmpty()) }
    LaunchedEffect(spec.title) { if (spec.title != title.ifBlank { null }) title = spec.title.orEmpty() }
    LabeledTextField(
        "Nome exibido", title,
        onValueChange = { title = it; actions.updateSpec(spec.withTitle(it.ifBlank { null }), "title") },
        placeholder = entity?.friendlyName ?: "Nome do Home Assistant",
        supportingText = "Em branco, usa o nome do Home Assistant",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    when (spec) {
        is SensorSpec -> {
            SwitchRow("Ícone", spec.showIcon, { actions.updateSpec(spec.copy(showIcon = it), "icon") })
            ChoiceRow(
                "Casas decimais", listOf<Int?>(null, 0, 1, 2, 3), spec.decimals, { it?.toString() ?: "Automático" },
                { actions.updateSpec(spec.copy(decimals = it), "decimals") },
                subtitle = "Só para valores numéricos",
            )
        }
        is WeatherSpec -> {
            ChoiceRow("Previsão", ForecastMode.entries, spec.forecast, { it.label }, { actions.updateSpec(spec.copy(forecast = it), "forecast") })
            if (spec.forecast != ForecastMode.NONE) {
                ChoiceRow(
                    if (spec.forecast == ForecastMode.HOURLY) "Horas" else "Dias", (3..8).toList(), spec.forecastCount, { "$it" },
                    { actions.updateSpec(spec.copy(forecastCount = it), "forecastCount") },
                    subtitle = "A previsão só aparece se o widget tiver altura para ela",
                )
            }
        }
        is LightSpec -> SwitchRow(
            "Barra de brilho", spec.showBrightness, { actions.updateSpec(spec.copy(showBrightness = it), "brightness") },
            subtitle = "Brilho atual no rodapé do cartão. Para ajustar brilho e cor, segure o widget",
        )
        else -> Unit
    }
}

private const val PICKER_LIMIT = 80

/**
 * Entidades dos [domains] que casam com a busca (nome ou entity_id, sem diferenciar maiúsculas);
 * as marcadas na descoberta vêm primeiro, depois em ordem alfabética.
 */
internal fun entityCandidates(all: Collection<EntityState>, domains: Collection<String>, marked: Set<String>, query: String): List<EntityState> {
    val q = query.trim().lowercase()
    return all
        .filter { it.domain in domains }
        .filter { q.isEmpty() || it.entityId.lowercase().contains(q) || it.friendlyName.lowercase().contains(q) }
        .sortedWith(compareByDescending<EntityState> { it.entityId in marked }.thenBy { it.friendlyName.lowercase() }.thenBy { it.entityId })
}

/** Lista de entidades compatíveis com [kind], com busca; as marcadas na descoberta vêm primeiro. */
@Composable
private fun EntityPicker(kind: WidgetKind, current: String?, onPick: (String) -> Unit, onBack: () -> Unit) {
    val c = LauncherTheme.colors
    val env = LocalWidgetEnvironment.current
    val all by env.entities.collectAsStateWithLifecycle()
    val marked by env.selectedEntities.collectAsStateWithLifecycle()
    val ha by env.haState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    SettingsRow(
        "Voltar", subtitle = "${kind.label}: escolha a entidade", icon = Icons.AutoMirrored.Filled.ArrowBack,
        onClick = onBack, showChevron = false,
    )
    RowDivider()

    val compatible = remember(all, kind) { entityCandidates(all.values, kind.domains, emptySet(), "") }
    if (compatible.isEmpty()) {
        val text = when (ha) {
            is HaConnectionState.Connected -> "Nenhuma entidade compatível (${kind.domains.joinToString()}) foi encontrada no Home Assistant."
            is HaConnectionState.Connecting -> "Conectando ao Home Assistant…"
            else -> "Conecte o Home Assistant para listar as entidades da casa."
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        if (ha !is HaConnectionState.Connected && ha !is HaConnectionState.Connecting) {
            PillButton(
                "Configurar Home Assistant", onClick = env::openHomeAssistantSettings, style = PillStyle.TONAL,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        return
    }

    LabeledTextField(
        "Buscar", query, { query = it }, placeholder = "Nome ou entity_id",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    val results = remember(compatible, marked, query) { entityCandidates(compatible, kind.domains, marked, query) }
    if (results.isEmpty()) {
        Text("Nada encontrado para “${query.trim()}”.", style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    }
    results.take(PICKER_LIMIT).forEachIndexed { i, e ->
        if (i > 0) RowDivider()
        val isCurrent = e.entityId == current
        SettingsRow(
            e.friendlyName,
            subtitle = "${e.entityId} · ${EntityFormatting.state(e)}",
            icon = EntityIcons.forEntity(e.domain, e.deviceClass),
            iconTint = if (isCurrent) c.accent else null,
            onClick = { onPick(e.entityId) },
            showChevron = false,
            trailing = if (isCurrent) ({ Icon(Icons.Filled.Check, "Atual", tint = c.accent) }) else null,
        )
    }
    if (results.size > PICKER_LIMIT) {
        Text(
            "Mostrando $PICKER_LIMIT de ${results.size}. Refine a busca para ver as demais.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun StyleOptions(widget: Widget, actions: EditorActions) {
    val theme = LauncherTheme.colors
    val st = widget.style
    fun set(style: WidgetStyle, key: String) = actions.updateStyle(style, key)
    val spec = widget.spec
    val hasText = !(spec is ClockSpec && spec.style.analog && !spec.showDate)

    SwitchRow("Fundo de vidro", st.showBackground, { set(st.copy(showBackground = it), "background") })
    SliderRow(
        "Opacidade do fundo", st.backgroundAlpha ?: theme.cardAlpha, { set(st.copy(backgroundAlpha = it), "backgroundAlpha") },
        enabled = st.showBackground,
    )
    SliderRow(
        "Arredondamento", st.cornerRadiusDp ?: theme.cornerRadius.value, { set(st.copy(cornerRadiusDp = it), "corner") },
        valueRange = 0f..48f, valueLabel = { "${it.toInt()} dp" }, enabled = st.showBackground,
    )
    SliderRow(
        "Margem interna", st.paddingDp ?: if (st.showBackground) 16f else 4f, { set(st.copy(paddingDp = it), "padding") },
        valueRange = 0f..40f, valueLabel = { "${it.toInt()} dp" },
    )
    if (hasText) {
        SliderRow(
            "Tamanho do texto", st.textScale, { set(st.copy(textScale = it), "textScale") },
            valueRange = 0.3f..1f, valueLabel = { if (it >= 0.995f) "Máximo" else "${(it * 100).toInt()}%" },
        )
    }
    SliderRow("Opacidade do widget", st.opacity, { set(st.copy(opacity = it), "opacity") }, valueRange = 0.1f..1f)
    if (hasText) {
        ChoiceRow(
            "Fonte", listOf<FontChoice?>(null) + FontChoice.entries, st.font,
            { it?.label ?: "Automática" }, { set(st.copy(font = it), "font") },
        )
        ColorSwatchRow("Cor do texto", TEXT_COLORS, st.textColor, { set(st.copy(textColor = it), "textColor") }) {
            ThemeChip(selected = st.textColor == null) { set(st.copy(textColor = null), "textColor") }
        }
    }
    if (spec is ClockSpec) {
        ColorSwatchRow("Cor de destaque", Accents.all, st.accentColor, { set(st.copy(accentColor = it), "accent") }) {
            ThemeChip(selected = st.accentColor == null) { set(st.copy(accentColor = null), "accent") }
        }
    }
}

@Composable
private fun ThemeChip(selected: Boolean, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    Text(
        "Do tema",
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) c.onAccent else c.text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.accent else c.text.copy(alpha = 0.07f))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

// --- Adicionar widget ------------------------------------------------------------------------

@Composable
internal fun AddWidgetContent(actions: EditorActions) {
    // Tipos do Home Assistant pedem a entidade antes de entrar na tela.
    var picking by rememberSaveable { mutableStateOf<WidgetKind?>(null) }
    picking?.let { kind ->
        EntityPicker(kind, current = null, onPick = { actions.addWidget(kind, it) }, onBack = { picking = null })
        return
    }
    PanelSection("Do aparelho")
    WidgetKind.entries.filter { !it.needsEntity }.forEachIndexed { i, kind ->
        if (i > 0) RowDivider()
        SettingsRow(kind.label, subtitle = kind.description, icon = kind.icon(), onClick = { actions.addWidget(kind, null) }, showChevron = false)
    }
    PanelSection("Home Assistant")
    WidgetKind.entries.filter { it.needsEntity }.forEachIndexed { i, kind ->
        if (i > 0) RowDivider()
        SettingsRow(kind.label, subtitle = kind.description, icon = kind.icon(), onClick = { picking = kind })
    }
}

// --- Páginas ---------------------------------------------------------------------------------

@Composable
internal fun PagesContent(state: EditorChromeState, actions: EditorActions) {
    val c = LauncherTheme.colors
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }

    state.pages.forEachIndexed { index, page ->
        if (index > 0) RowDivider()
        PageRow(page, index, current = index == state.pageIndex, count = state.pages.size, actions = actions, onRename = { renaming = page.id })
    }
    PillButton(
        "Adicionar página", onClick = actions::addPage, icon = Icons.Filled.Add, style = PillStyle.TONAL,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )

    val current = state.pages.getOrNull(state.pageIndex)
    if (current != null && current.widgets.isNotEmpty()) {
        val toLandscape = state.orientation == ScreenOrientation.PORTRAIT
        PanelSection("Orientação")
        SettingsRow(
            if (toLandscape) "Usar esta disposição também em paisagem" else "Usar esta disposição também em retrato",
            subtitle = "Cada orientação guarda posições próprias. Isto copia as posições desta página " +
                "(${if (toLandscape) "retrato" else "paisagem"}) para a outra; dá para desfazer.",
            icon = Icons.Filled.ContentCopy,
            showChevron = false,
            onClick = { actions.copyFrames(current.id, state.orientation) },
        )
    }

    renaming?.let { pageId ->
        val page = state.pages.firstOrNull { it.id == pageId }
        if (page == null) {
            renaming = null
        } else {
            var name by remember(pageId) { mutableStateOf(page.name) }
            AlertDialog(
                onDismissRequest = { renaming = null },
                containerColor = c.background,
                title = { Text("Renomear página", color = c.text) },
                text = { LabeledTextField("Nome", name, { name = it }) },
                confirmButton = {
                    TextButton(onClick = { actions.renamePage(pageId, name); renaming = null }) { Text("Salvar", color = c.accent) }
                },
                dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancelar", color = c.textMuted) } },
            )
        }
    }
}

@Composable
private fun PageRow(page: Page, index: Int, current: Boolean, count: Int, actions: EditorActions, onRename: () -> Unit) {
    val c = LauncherTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Ir para a página") { actions.goToPage(index) }
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape)
                .background(if (current) c.accent else c.text.copy(alpha = 0.08f))
                .border(1.dp, c.cardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = if (current) c.onAccent else c.text)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(page.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val n = page.widgets.size
            Text(
                when (n) { 0 -> "vazia"; 1 -> "1 widget"; else -> "$n widgets" },
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            )
        }
        IconCircleButton(Icons.Filled.Edit, "Renomear", onRename, size = 36.dp)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.ArrowUpward, "Mover para antes", { actions.movePage(page.id, -1) }, size = 36.dp, enabled = index > 0)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.ArrowDownward, "Mover para depois", { actions.movePage(page.id, 1) }, size = 36.dp, enabled = index < count - 1)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.DeleteOutline, "Excluir página", { actions.removePage(page.id) }, size = 36.dp, enabled = count > 1)
    }
}

// --- Grade -----------------------------------------------------------------------------------

@Composable
internal fun GridContent(prefs: EditorPrefs, actions: EditorActions) {
    SwitchRow(
        "Encaixar na grade", prefs.gridEnabled, { actions.updatePrefs(prefs.copy(gridEnabled = it)) },
        subtitle = "Posição e tamanho seguem as células, mostradas como pontos durante a edição",
    )
    if (prefs.gridEnabled) {
        ChoiceRow(
            "Colunas", EditorPrefs.GRID_OPTIONS, prefs.gridColumns, { "$it" }, { actions.updatePrefs(prefs.copy(gridColumns = it)) },
            subtitle = "As linhas acompanham, para as células ficarem quadradas",
        )
    }
    SwitchRow(
        "Guias de alinhamento", prefs.snapToGuides, { actions.updatePrefs(prefs.copy(snapToGuides = it)) },
        subtitle = "Alinha às bordas e aos centros dos outros widgets e ao centro da tela",
    )
}
