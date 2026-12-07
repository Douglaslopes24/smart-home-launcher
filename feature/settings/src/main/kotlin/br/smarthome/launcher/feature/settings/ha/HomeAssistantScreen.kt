package br.smarthome.launcher.feature.settings.ha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.StatusLevel
import br.smarthome.launcher.data.describe
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherColors
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.StatusDot
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.HaUrl
import kotlinx.coroutines.delay

fun StatusLevel.color(c: LauncherColors): Color = when (this) {
    StatusLevel.OK -> c.success
    StatusLevel.WORKING -> c.accent
    StatusLevel.WARNING -> c.warning
    StatusLevel.ERROR -> c.danger
    StatusLevel.NEUTRAL -> c.textMuted
}

@Composable
fun HomeAssistantScreen(viewModel: HomeAssistantSettingsViewModel, onBack: () -> Unit, onOpenEntities: () -> Unit) {
    val c = LauncherTheme.colors
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val hasToken by viewModel.hasToken.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val testing by viewModel.testing.collectAsStateWithLifecycle()
    val entities by viewModel.entities.collectAsStateWithLifecycle()
    val discovered by viewModel.discovered.collectAsStateWithLifecycle()
    val pairing by viewModel.pairing.collectAsStateWithLifecycle()
    val pairingFeedback by viewModel.pairingFeedback.collectAsStateWithLifecycle()
    val centralName by viewModel.centralName.collectAsStateWithLifecycle()
    val ha = settings ?: return

    var local by rememberSaveable { mutableStateOf(ha.localUrl) }
    var remote by rememberSaveable { mutableStateOf(ha.remoteUrl) }
    // O pareamento (ou outra tela) mudou os endereços salvos: o formulário manual acompanha.
    LaunchedEffect(ha.localUrl, ha.remoteUrl) {
        local = ha.localUrl
        remote = ha.remoteUrl
    }
    var pairAddress by rememberSaveable { mutableStateOf(ha.localUrl.ifBlank { ha.remoteUrl }) }
    var pairCode by rememberSaveable { mutableStateOf("") }
    var pairName by rememberSaveable { mutableStateOf<String?>(null) }
    // Um único servidor encontrado e nada digitado: já vem selecionado.
    LaunchedEffect(discovered) {
        if (pairAddress.isBlank() && discovered.size == 1) pairAddress = discovered.first().baseUrl
    }
    var showManual by rememberSaveable { mutableStateOf(false) }
    var preferLocal by rememberSaveable { mutableStateOf(ha.preferLocalOnWifi) }
    var token by rememberSaveable { mutableStateOf("") }
    var confirmForget by rememberSaveable { mutableStateOf(false) }

    // Relógio para a contagem "nova tentativa em Ns".
    var now by androidx.compose.runtime.remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connection) {
        while (connection is HaConnectionState.Disconnected) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val localInvalid = local.isNotBlank() && HaUrl.normalize(local) == null
    val remoteInvalid = remote.isNotBlank() && HaUrl.normalize(remote) == null
    val remoteInsecure = HaUrl.normalize(remote)?.let { !HaUrl.isHttps(it) && !HaUrl.looksLocal(it) } == true
    val noUrl = HaUrl.normalize(local) == null && HaUrl.normalize(remote) == null
    val needsToken = !hasToken && token.isBlank()
    val canSave = !noUrl && !localInvalid && !remoteInvalid && !needsToken

    ScreenScaffold(title = "Home Assistant", subtitle = "Conexão direta, sem abrir o painel web", onBack = onBack) {
        val status = connection.describe(now)
        SettingsGroup("Estado") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusDot(status.level.color(c), pulsing = status.level == StatusLevel.WORKING, size = 9.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(status.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(status.detail, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
                if (connection is HaConnectionState.Disconnected || connection is HaConnectionState.AuthFailed) {
                    PillButton("Tentar agora", onClick = viewModel::reconnect, icon = Icons.Filled.Refresh, style = PillStyle.TONAL)
                }
            }
        }

        IntegrationPairingSection(
            discovered = discovered,
            address = pairAddress, onAddressChange = { pairAddress = it },
            code = pairCode, onCodeChange = { pairCode = it },
            name = pairName ?: centralName.orEmpty(), onNameChange = { pairName = it },
            namePlaceholder = viewModel.defaultCentralName,
            pairing = pairing,
            feedback = pairingFeedback,
            onPair = { viewModel.pair(pairAddress, pairCode, pairName ?: centralName.orEmpty()) { pairCode = "" } },
        )

        SettingsGroup {
            SettingsRow(
                title = "Conexão manual com token (avançado)",
                subtitle = "Sem a integração: endereços e token de longa duração criados no seu perfil do Home Assistant",
                icon = Icons.Filled.Key,
                onClick = { showManual = !showManual },
                showChevron = false,
                trailing = { Icon(if (showManual) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = c.textMuted) },
            )
        }

        if (showManual) {
            SettingsGroup("Servidor") {
                LabeledTextField(
                    "Endereço local", local, { local = it },
                    placeholder = "http://192.168.0.10:8123", keyboardType = KeyboardType.Uri,
                    isError = localInvalid, supportingText = if (localInvalid) "Endereço inválido" else "Usado na rede de casa (Wi-Fi/Ethernet).",
                )
                LabeledTextField(
                    "Endereço remoto (opcional)", remote, { remote = it },
                    placeholder = "https://minhacasa.duckdns.org", keyboardType = KeyboardType.Uri,
                    isError = remoteInvalid || remoteInsecure,
                    supportingText = when {
                        remoteInvalid -> "Endereço inválido"
                        remoteInsecure -> "Atenção: sem HTTPS, o token trafega sem criptografia pela internet."
                        else -> "Usado fora de casa (Nabu Casa, DuckDNS, proxy reverso…)."
                    },
                )
                SwitchRow("Preferir o endereço local no Wi-Fi", preferLocal, { preferLocal = it }, subtitle = "Fora do Wi-Fi, o remoto é tentado primeiro.")
            }

            SettingsGroup("Autenticação") {
                Text(
                    "Crie um token no Home Assistant: seu perfil → Segurança → Tokens de acesso de longa duração → Criar token. " +
                        "Ele fica cifrado neste aparelho (Android Keystore) e não entra em backups.",
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                LabeledTextField(
                    if (hasToken) "Substituir token (opcional)" else "Token de acesso", token, { token = it },
                    placeholder = if (hasToken) "Token salvo ✓ — deixe vazio para manter" else "eyJhbGciOi…",
                    secret = true,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    "Testar", onClick = { viewModel.test(local, remote, token) }, icon = Icons.Filled.NetworkCheck,
                    style = PillStyle.TONAL, enabled = !testing && !noUrl && !needsToken,
                )
                PillButton(
                    "Salvar e conectar", onClick = { viewModel.save(local, remote, preferLocal, token); token = "" },
                    icon = Icons.Filled.Save, enabled = canSave,
                )
                if (testing) CircularProgressIndicator(Modifier.padding(start = 4.dp).width(22.dp), color = c.accent, strokeWidth = 2.dp)
            }
            testResult?.let { result ->
                Text(
                    result.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (result.success) c.success else c.danger,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            if (needsToken && !noUrl) {
                Text("Informe o token para conectar.", style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(horizontal = 8.dp))
            }
        }

        SettingsGroup("Entidades") {
            SettingsRow(
                title = "Descobrir e selecionar entidades",
                subtitle = if (entities.isEmpty()) "Disponível após conectar" else "${entities.size} entidades · ${ha.selectedEntities.size} selecionadas",
                icon = Icons.Filled.Hub,
                onClick = if (entities.isEmpty()) null else onOpenEntities,
            )
            if (ha.isConfigured || hasToken) {
                RowDivider()
                SettingsRow(
                    title = "Desconectar e apagar dados",
                    subtitle = "Remove endereços e token deste aparelho",
                    icon = Icons.Filled.DeleteForever, iconTint = c.danger,
                    onClick = { confirmForget = true },
                )
            }
        }
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("Desconectar do Home Assistant?") },
            text = { Text("Os endereços e o token serão apagados deste aparelho. Os widgets continuam na tela, sem dados até uma nova conexão.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    viewModel.forget()
                    local = ""
                    remote = ""
                }) { Text("Apagar", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text("Cancelar") } },
        )
    }
}
