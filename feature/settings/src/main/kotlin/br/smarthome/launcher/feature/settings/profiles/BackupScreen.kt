package br.smarthome.launcher.feature.settings.profiles

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.data.BackupPreview
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.model.BackupSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun BackupScreen(viewModel: ProfilesViewModel, onBack: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<BackupPreview?>(null) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; error = null; message = null
        viewModel.export(uri) { r ->
            busy = false
            r.onSuccess { s -> message = "Backup salvo: ${describe(s)}." }.onFailure { error = it.message ?: "Não foi possível salvar o backup." }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; error = null; message = null
        viewModel.read(uri) { r ->
            busy = false
            r.onSuccess { preview = it }.onFailure { error = it.message ?: "Não foi possível ler o arquivo." }
        }
    }

    ScreenScaffold(title = "Backup", onBack = onBack, subtitle = "Guardar ou restaurar a configuração da central") {
        BackupContent(
            busy = busy, message = message, error = error, preview = preview?.summary,
            onExport = { create.launch("smart-home-launcher-${LocalDate.now()}.zip") },
            onImport = { open.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
            onConfirmRestore = {
                val p = preview ?: return@BackupContent
                busy = true
                viewModel.restore(p) { r ->
                    busy = false
                    preview = null
                    r.onSuccess { message = "Configuração restaurada." }.onFailure { error = it.message ?: "Não foi possível restaurar." }
                }
            },
            onCancelRestore = { preview = null },
        )
    }
}

private fun describe(s: BackupSummary) =
    "${s.profiles} perfil(is), ${s.pages} página(s), ${s.widgets} widget(s), ${s.wallpapers} foto(s) de fundo"

/** Conteúdo da seção (sem estado próprio; testável por captura de tela). */
@Composable
fun ColumnScope.BackupContent(
    busy: Boolean,
    message: String?,
    error: String?,
    preview: BackupSummary?,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsGroup("O que vai no backup") {
        Text(
            "Perfis, páginas e widgets, temas, fundos (com as fotos), alertas, brilho inteligente, câmeras, painéis e " +
                "endereços do Home Assistant.\n\nNão vai: o token do Home Assistant e o PIN — ficam só neste aparelho. " +
                "Ao restaurar, a segurança, o nome da central e o brilho do aparelho todo continuam os daqui.",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(20.dp),
        )
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Salvar backup", onClick = onExport, icon = Icons.Filled.Save, style = PillStyle.TONAL, enabled = !busy)
            PillButton("Restaurar", onClick = onImport, icon = Icons.Filled.Restore, style = PillStyle.OUTLINE, enabled = !busy)
        }
        if (busy) Text("Aguarde…", style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.success, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) }
        error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.danger, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) }
    }
    preview?.let { s ->
        SettingsGroup("Restaurar este backup?") {
            Text(
                "Feito em ${WHEN.format(Instant.ofEpochMilli(s.createdAt).atZone(ZoneId.systemDefault()))} (versão ${s.appVersion}).\n" +
                    "${describe(s)}." + (s.homeAssistantUrl?.let { "\nHome Assistant: $it" } ?: "") +
                    "\n\nIsto substitui os perfis e as configurações atuais. Se o endereço do Home Assistant mudar, informe o token de novo.",
                style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.padding(20.dp),
            )
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Restaurar agora", onClick = onConfirmRestore, enabled = !busy)
                PillButton("Cancelar", onClick = onCancelRestore, style = PillStyle.OUTLINE, enabled = !busy)
            }
        }
    }
}
