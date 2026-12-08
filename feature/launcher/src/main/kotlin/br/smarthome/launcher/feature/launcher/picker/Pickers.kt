package br.smarthome.launcher.feature.launcher.picker

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.feature.launcher.drawer.AppIcon
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState

// Seletores usados no editor e no painel de atalhos.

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

/** Lista de entidades dos [domains], com busca; as marcadas na descoberta vêm primeiro. */
@Composable
internal fun EntityPicker(title: String, domains: Collection<String>, current: String?, onPick: (String) -> Unit, onBack: () -> Unit) {
    val c = LauncherTheme.colors
    val env = LocalWidgetEnvironment.current
    val all by env.entities.collectAsStateWithLifecycle()
    val marked by env.selectedEntities.collectAsStateWithLifecycle()
    val ha by env.haState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    SettingsRow(
        "Voltar", subtitle = title, icon = Icons.AutoMirrored.Filled.ArrowBack,
        onClick = onBack, showChevron = false,
    )
    RowDivider()

    val compatible = remember(all, domains) { entityCandidates(all.values, domains, emptySet(), "") }
    if (compatible.isEmpty()) {
        val text = when (ha) {
            is HaConnectionState.Connected -> "Nenhuma entidade compatível (${domains.joinToString()}) foi encontrada no Home Assistant."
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
    val results = remember(compatible, marked, query) { entityCandidates(compatible, domains, marked, query) }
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

/** Apps instalados com busca; [exclude] some da lista (já adicionados). */
@Composable
internal fun AppPicker(
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    exclude: (AppEntry) -> Boolean,
    onPick: (AppEntry) -> Unit,
    onBack: () -> Unit,
) {
    val c = LauncherTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    SettingsRow("Voltar", subtitle = "Escolha o app", icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack, showChevron = false)
    RowDivider()
    LabeledTextField(
        "Buscar", query, { query = it }, placeholder = "Nome do app",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    val results = remember(apps, query) {
        val q = query.trim().lowercase()
        apps.filter { !exclude(it) && (q.isEmpty() || it.label.lowercase().contains(q)) }
    }
    if (results.isEmpty()) {
        Text(
            if (query.isBlank()) "Nenhum app disponível." else "Nada encontrado para “${query.trim()}”.",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
    results.take(PICKER_LIMIT).forEach { app ->
        Row(
            Modifier.fillMaxWidth().clickable { onPick(app) }.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app, 36.dp, loadIcon)
            Spacer(Modifier.width(14.dp))
            Text(
                app.label + if (app.isWorkProfile) " (trabalho)" else "",
                style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (results.size > PICKER_LIMIT) {
        Text(
            "Mostrando $PICKER_LIMIT de ${results.size}. Refine a busca para ver os demais.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
}

/** Grade de ícones do catálogo; "Padrão" volta ao ícone do tipo. */
@Composable
internal fun IconPicker(title: String, current: String?, defaultIcon: androidx.compose.ui.graphics.vector.ImageVector, onPick: (String?) -> Unit, onBack: () -> Unit) {
    val c = LauncherTheme.colors
    SettingsRow("Voltar", subtitle = title, icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack, showChevron = false)
    RowDivider()
    SettingsRow(
        "Padrão", subtitle = "O ícone do tipo, que muda com o estado",
        icon = defaultIcon, iconTint = if (current == null) c.accent else null,
        onClick = { onPick(null) }, showChevron = false,
        trailing = if (current == null) ({ Icon(Icons.Filled.Check, "Atual", tint = c.accent) }) else null,
    )
    br.smarthome.launcher.designsystem.IconCatalog.groups.forEach { group ->
        Text(
            group.name.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
        )
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            val columns = (maxWidth / 64.dp).toInt().coerceIn(4, 10)
            androidx.compose.foundation.layout.Column {
                group.icons.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { entry ->
                            val selected = entry.key == current
                            androidx.compose.foundation.layout.Column(
                                Modifier
                                    .weight(1f)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                    .background(if (selected) c.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable(onClickLabel = entry.label) { onPick(entry.key) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(entry.icon, entry.label, tint = if (selected) c.accent else c.text, modifier = Modifier.size(28.dp))
                                Text(entry.label, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    Spacer(Modifier.padding(8.dp))
}
