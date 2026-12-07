package br.smarthome.launcher.feature.settings.profiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.model.LayoutDocument
import br.smarthome.launcher.model.Profile

private sealed interface NameDialog {
    data object New : NameDialog
    data class Duplicate(val source: Profile) : NameDialog
    data class Rename(val profile: Profile) : NameDialog
}

@Composable
fun ProfilesScreen(viewModel: ProfilesViewModel, onBack: () -> Unit) {
    val document by viewModel.document.collectAsStateWithLifecycle()
    val doc = document
    var dialog by remember { mutableStateOf<NameDialog?>(null) }
    var deleting by remember { mutableStateOf<Profile?>(null) }
    ScreenScaffold(title = "Perfis", onBack = onBack, subtitle = "Cada perfil tem suas páginas, tema e fundos") {
        if (doc != null) {
            ProfilesContent(
                doc,
                onActivate = viewModel::activate,
                onNew = { dialog = NameDialog.New },
                onDuplicate = { dialog = NameDialog.Duplicate(it) },
                onRename = { dialog = NameDialog.Rename(it) },
                onMove = viewModel::move,
                onDelete = { deleting = it },
            )
        }
    }
    val c = LauncherTheme.colors
    dialog?.let { d ->
        var name by remember(d) {
            mutableStateOf(
                when (d) {
                    NameDialog.New -> "Novo perfil"
                    is NameDialog.Duplicate -> "${d.source.name} (cópia)"
                    is NameDialog.Rename -> d.profile.name
                },
            )
        }
        AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = c.background,
            title = {
                Text(
                    when (d) { NameDialog.New -> "Novo perfil"; is NameDialog.Duplicate -> "Duplicar perfil"; is NameDialog.Rename -> "Renomear perfil" },
                    color = c.text,
                )
            },
            text = { LabeledTextField("Nome", name, { name = it }) },
            confirmButton = {
                TextButton(onClick = {
                    when (d) {
                        NameDialog.New -> viewModel.create(name)
                        is NameDialog.Duplicate -> viewModel.duplicate(d.source.id, name)
                        is NameDialog.Rename -> viewModel.rename(d.profile.id, name)
                    }
                    dialog = null
                }) { Text("Salvar", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancelar", color = c.textMuted) } },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = c.background,
            title = { Text("Excluir \"${p.name}\"?", color = c.text) },
            text = { Text("As páginas, o tema e os fundos deste perfil serão apagados. Não dá para desfazer (exceto por um backup).", color = c.textMuted) },
            confirmButton = { TextButton(onClick = { viewModel.remove(p.id); deleting = null }) { Text("Excluir", color = c.danger) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar", color = c.textMuted) } },
        )
    }
}

/** Lista de perfis (sem estado próprio; testável por captura de tela). */
@Composable
fun ColumnScope.ProfilesContent(
    doc: LayoutDocument,
    onActivate: (String) -> Unit,
    onNew: () -> Unit,
    onDuplicate: (Profile) -> Unit,
    onRename: (Profile) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (Profile) -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsGroup("Perfis") {
        doc.profiles.forEachIndexed { i, p ->
            if (i > 0) RowDivider()
            val active = p.id == doc.activeProfileId
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClickLabel = "Usar este perfil") { onActivate(p.id) }
                    .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (active) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, tint = if (active) c.accent else c.textMuted)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val widgets = p.pages.sumOf { it.widgets.size }
                    Text(
                        "${p.pages.size} página(s) · $widgets widget(s)" + if (active) " · em uso" else "",
                        style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                    )
                }
                IconCircleButton(Icons.Filled.Edit, "Renomear", { onRename(p) }, size = 32.dp)
                IconCircleButton(Icons.Filled.ContentCopy, "Duplicar", { onDuplicate(p) }, size = 32.dp)
                IconCircleButton(Icons.Filled.ArrowUpward, "Subir", { onMove(p.id, -1) }, size = 32.dp, enabled = i > 0)
                IconCircleButton(Icons.Filled.ArrowDownward, "Descer", { onMove(p.id, 1) }, size = 32.dp, enabled = i < doc.profiles.lastIndex)
                IconCircleButton(Icons.Filled.DeleteOutline, "Excluir", { onDelete(p) }, size = 32.dp, enabled = doc.profiles.size > 1)
            }
        }
        PillButton("Novo perfil", onClick = onNew, icon = Icons.Filled.Add, style = PillStyle.TONAL, modifier = Modifier.padding(16.dp))
    }
    Text(
        "Ideias: um perfil para o dia e outro para a noite, um para visitas, outro só com câmeras. " +
            "Troque de perfil também pelo painel rápido. Brilho, alertas e segurança valem para todos.",
        style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}
