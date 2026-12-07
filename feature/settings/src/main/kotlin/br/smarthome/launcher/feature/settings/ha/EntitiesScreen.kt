package br.smarthome.launcher.feature.settings.ha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaRegistry
import java.text.Normalizer

private fun String.fold(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace("\\p{Mn}+".toRegex(), "").lowercase()

private data class EntityRow(val entity: EntityState, val area: String?, val name: String)

/**
 * Descoberta automática: todas as entidades que o Home Assistant expõe, filtráveis por tipo,
 * área e texto. As marcadas ficam em destaque ao montar widgets.
 */
@Composable
fun EntitiesScreen(viewModel: HomeAssistantSettingsViewModel, onBack: () -> Unit) {
    val c = LauncherTheme.colors
    val entities by viewModel.entities.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val registryState by viewModel.registry.collectAsStateWithLifecycle()
    val selected = settings?.selectedEntities ?: emptySet()

    var query by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf<String?>(null) }
    var onlySelected by rememberSaveable { mutableStateOf(false) }
    var byArea by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) { viewModel.loadRegistry() }
    val registry = (registryState as? RegistryState.Loaded)?.registry ?: HaRegistry.EMPTY

    val rows = remember(entities, registry) {
        entities.values
            .filter { registry.entry(it.entityId)?.let { e -> !e.hidden && !e.disabled } ?: true }
            .map { EntityRow(it, registry.areaOf(it.entityId)?.name, it.friendlyName) }
    }
    val domains = remember(rows) {
        val counts = rows.groupingBy { it.entity.domain }.eachCount()
        val primary = EntityIcons.primaryDomains.filter { it in counts }
        primary + (counts.keys - primary.toSet()).sorted()
    }
    val q = query.trim().fold()
    val visible = rows.filter { row ->
        (domain == null || row.entity.domain == domain) &&
            (!onlySelected || row.entity.entityId in selected) &&
            (q.isEmpty() || row.name.fold().contains(q) || row.entity.entityId.contains(q) || row.area?.fold()?.contains(q) == true)
    }.sortedWith(compareBy<EntityRow>({ if (byArea) it.area ?: "￿" else "" }, { it.name.fold() }))

    ScreenScaffold(
        title = "Entidades",
        subtitle = "${entities.size} encontradas · ${selected.size} selecionadas",
        onBack = onBack,
        scrollable = false,
    ) {
        LabeledTextField("Buscar", query, { query = it }, placeholder = "Nome, área ou entity_id")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip("Todas", domain == null) { domain = null }
            domains.forEach { d -> FilterChip(EntityIcons.domainLabel(d), domain == d) { domain = if (domain == d) null else d } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip("Só selecionadas", onlySelected) { onlySelected = !onlySelected }
            FilterChip("Agrupar por área", byArea) { byArea = !byArea }
            Spacer(Modifier.weight(1f))
            if (visible.isNotEmpty()) {
                val allVisibleSelected = visible.all { it.entity.entityId in selected }
                PillButton(
                    if (allVisibleSelected) "Desmarcar visíveis" else "Marcar visíveis",
                    onClick = {
                        val ids = visible.map { it.entity.entityId }.toSet()
                        viewModel.setSelected(if (allVisibleSelected) selected - ids else selected + ids)
                    },
                    style = PillStyle.OUTLINE,
                )
            }
        }
        (registryState as? RegistryState.Failed)?.let {
            Text(it.message, style = MaterialTheme.typography.bodySmall, color = c.warning)
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            var lastArea: String? = "\u0000"
            visible.forEach { row ->
                if (byArea && row.area != lastArea) {
                    lastArea = row.area
                    item(key = "area-${row.area}") {
                        Text(
                            (row.area ?: "Sem área").uppercase(),
                            style = MaterialTheme.typography.labelMedium, color = c.textMuted,
                            modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 6.dp),
                        )
                    }
                }
                item(key = row.entity.entityId) {
                    EntityListRow(row, row.entity.entityId in selected) { viewModel.toggleSelected(row.entity.entityId) }
                }
            }
            if (visible.isEmpty()) {
                item {
                    Text(
                        if (entities.isEmpty()) "Sem conexão com o Home Assistant." else "Nada encontrado com esses filtros.",
                        style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EntityListRow(row: EntityRow, isSelected: Boolean, onToggle: () -> Unit) {
    val c = LauncherTheme.colors
    val e = row.entity
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) c.accent.copy(alpha = 0.10f) else c.card.copy(alpha = 0.5f))
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.text.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            Icon(EntityIcons.forEntity(e.domain, e.deviceClass), null, tint = if (e.isUnavailable) c.textMuted else c.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.entityId, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            EntityFormatting.state(e), style = MaterialTheme.typography.labelLarge,
            color = if (e.isUnavailable) c.textMuted else c.text, maxLines = 1,
            modifier = Modifier.widthIn(max = 120.dp),
        )
        Spacer(Modifier.width(10.dp))
        Icon(
            if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            if (isSelected) "Selecionada" else "Não selecionada",
            tint = if (isSelected) c.accent else c.textMuted,
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) c.onAccent else c.text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.accent else c.text.copy(alpha = 0.07f))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
