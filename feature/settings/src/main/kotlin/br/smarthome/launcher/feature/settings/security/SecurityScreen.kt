package br.smarthome.launcher.feature.settings.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.PinCheck
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.PinDialog
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.designsystem.rememberSecondsLeft
import br.smarthome.launcher.model.PinPolicy
import br.smarthome.launcher.model.SecuritySettings
import kotlinx.coroutines.launch

/** Situação do aparelho para a seção (lida ao abrir e ao voltar para a tela). */
data class KioskStatus(val deviceOwner: Boolean, val pinned: Boolean, val provisioningCommand: String)

private sealed interface PinFlow {
    data object New : PinFlow
    data class Confirm(val first: String) : PinFlow
    data object VerifyToRemove : PinFlow
}

@Composable
fun SecurityScreen(viewModel: SecurityViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val kiosk = viewModel.kiosk
    var status by remember { mutableStateOf(KioskStatus(kiosk.isDeviceOwner, kiosk.isPinned, kiosk.provisioningCommand)) }
    LifecycleResumeEffect(Unit) {
        status = KioskStatus(kiosk.isDeviceOwner, kiosk.isPinned, kiosk.provisioningCommand)
        onPauseOrDispose { }
    }
    // Reflete na hora a entrada/saída da fixação ao mexer nas chaves.
    val refresh = { status = KioskStatus(kiosk.isDeviceOwner, kiosk.isPinned, kiosk.provisioningCommand) }

    var flow by remember { mutableStateOf<PinFlow?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var waitUntil by remember { mutableStateOf(0L) }
    var confirmRelease by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ScreenScaffold(title = "Segurança", onBack = onBack, subtitle = "PIN, modo bloqueado e quiosque") {
        SecurityContent(
            settings = settings,
            hasPin = hasPin,
            status = status,
            onSetPin = { error = null; flow = PinFlow.New },
            onRemovePin = { error = null; flow = PinFlow.VerifyToRemove },
            onLockedChange = { on -> if (on) viewModel.lockNow() else viewModel.unlock(); refresh() },
            onChange = { viewModel.update(it); refresh() },
            onReleaseOwner = { confirmRelease = true },
        )
    }

    flow?.let { current ->
        val secondsLeft = rememberSecondsLeft(waitUntil)
        PinDialog(
            title = when (current) {
                PinFlow.New -> if (hasPin) "Novo PIN" else "Defina um PIN"
                is PinFlow.Confirm -> "Repita o PIN"
                PinFlow.VerifyToRemove -> "PIN atual"
            },
            subtitle = when (current) {
                PinFlow.New -> "De ${PinPolicy.MIN_LENGTH} a ${PinPolicy.MAX_LENGTH} dígitos"
                is PinFlow.Confirm -> "Para conferir"
                PinFlow.VerifyToRemove -> "Para remover o PIN e o modo bloqueado"
            },
            error = if (secondsLeft > 0) "Muitas tentativas. Tente de novo em ${secondsLeft}s." else error,
            enabled = secondsLeft == 0,
            attempt = attempt,
            onSubmit = { pin ->
                attempt++
                when (current) {
                    PinFlow.New -> { error = null; flow = PinFlow.Confirm(pin) }
                    is PinFlow.Confirm -> if (pin == current.first) {
                        scope.launch { viewModel.setPin(pin); flow = null }
                    } else {
                        error = "Os dois PINs não conferem. Comece de novo."
                        flow = PinFlow.New
                    }
                    PinFlow.VerifyToRemove -> scope.launch {
                        when (val r = viewModel.verify(pin)) {
                            PinCheck.Ok -> { viewModel.removePin(); flow = null; refresh() }
                            is PinCheck.Wrong -> error = "PIN incorreto."
                            is PinCheck.Wait -> waitUntil = r.untilMillis
                        }
                    }
                }
            },
            onDismiss = { flow = null; error = null },
        )
    }

    if (confirmRelease) {
        val c = LauncherTheme.colors
        AlertDialog(
            onDismissRequest = { confirmRelease = false },
            containerColor = c.background,
            title = { Text("Deixar de ser Device Owner?", color = c.text) },
            text = {
                Text(
                    "A fixação integral e a tela inicial permanente deixam de valer. Para voltar, será preciso " +
                        "provisionar de novo pelo computador (com o aparelho sem contas).",
                    color = c.textMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.releaseOwner(); confirmRelease = false; refresh() }) { Text("Remover", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmRelease = false }) { Text("Cancelar", color = c.textMuted) } },
        )
    }
}

/** Conteúdo da seção (sem estado próprio; testável por captura de tela). */
@Composable
fun ColumnScope.SecurityContent(
    settings: SecuritySettings,
    hasPin: Boolean,
    status: KioskStatus,
    onSetPin: () -> Unit,
    onRemovePin: () -> Unit,
    onLockedChange: (Boolean) -> Unit,
    onChange: ((SecuritySettings) -> SecuritySettings) -> Unit,
    onReleaseOwner: () -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsGroup("PIN") {
        SettingsRow(
            "PIN da central",
            subtitle = if (hasPin) "Definido. Guardado só como código cifrado neste aparelho." else "Não definido — sem ele, nada fica protegido.",
            icon = Icons.Filled.Password, iconTint = if (hasPin) c.success else c.warning, showChevron = false,
        )
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(if (hasPin) "Trocar PIN" else "Definir PIN", onClick = onSetPin, style = PillStyle.TONAL)
            if (hasPin) PillButton("Remover PIN", onClick = onRemovePin, icon = Icons.Filled.DeleteOutline, style = PillStyle.OUTLINE)
        }
    }

    SettingsGroup("Modo bloqueado") {
        SwitchRow(
            "Modo bloqueado", settings.locked, onLockedChange, enabled = hasPin,
            subtitle = if (hasPin) "Configurações e edição da tela pedem o PIN. Controles da casa, atalhos e alertas continuam livres."
            else "Defina um PIN para ligar.",
        )
        RowDivider()
        SwitchRow("Proteger a gaveta de apps", settings.protectApps, { v -> onChange { it.copy(protectApps = v) } }, enabled = hasPin)
        RowDivider()
        SwitchRow(
            "Proteger telas do Android", settings.protectSystemScreens, { v -> onChange { it.copy(protectSystemScreens = v) } }, enabled = hasPin,
            subtitle = "Wi-Fi, Bluetooth, economia de energia e outras abertas pelo painel rápido",
        )
        Text(
            "Depois do PIN certo, as ações ficam liberadas por 5 minutos ou até \"Bloquear tela\" (menu do toque longo).",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(20.dp),
        )
    }

    SettingsGroup("Fixar a central na tela") {
        SwitchRow(
            "Fixar enquanto bloqueada", settings.lockTask, { v -> onChange { it.copy(lockTask = v) } }, enabled = hasPin,
            subtitle = if (status.deviceOwner) {
                "Fixação total: Início e Recentes não saem da central até liberar com o PIN."
            } else {
                "Fixação do Android: pede confirmação e pode ser desfeita (Voltar + Recentes). Bloqueio total só com Device Owner."
            },
        )
        SettingsRow(
            "Agora", subtitle = if (status.pinned) "Central fixada na tela" else "Não fixada",
            icon = Icons.Filled.PushPin, iconTint = if (status.pinned) c.success else c.textMuted, showChevron = false,
        )
    }

    SettingsGroup("Device Owner (quiosque integral)") {
        if (status.deviceOwner) {
            SettingsRow(
                "Ativo", subtitle = "A central é a tela inicial permanente e pode fixar-se sem confirmação.",
                icon = Icons.Filled.AdminPanelSettings, iconTint = c.success, showChevron = false,
            )
            RowDivider()
            SwitchRow("Barra de status durante a fixação", settings.lockTaskStatusBar, { v -> onChange { it.copy(lockTaskStatusBar = v) } }, subtitle = "Hora, bateria e rede (sem abrir nada)")
            RowDivider()
            SwitchRow("Menu de energia", settings.lockTaskPowerMenu, { v -> onChange { it.copy(lockTaskPowerMenu = v) } }, subtitle = "Desligar e reiniciar pelo botão liga/desliga")
            RowDivider()
            SwitchRow("Notificações", settings.lockTaskNotifications, { v -> onChange { it.copy(lockTaskNotifications = v) } }, subtitle = "Puxar a barra de notificações (dá acesso a configurações rápidas do Android)")
            PillButton("Deixar de ser Device Owner", onClick = onReleaseOwner, style = PillStyle.OUTLINE, modifier = Modifier.padding(16.dp))
        } else {
            Text(
                "Para um painel de parede dedicado, a central pode ser \"Device Owner\": fixação sem confirmação, sem saída por gestos, " +
                    "e sempre como tela inicial. Isso só é configurado pelo computador:",
                style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
            )
            Text(
                "1. Use um aparelho só para isso, sem contas (Google ou outras) — de preferência recém-restaurado.\n" +
                    "2. Ative a depuração USB e conecte ao computador com o adb instalado.\n" +
                    "3. Rode o comando:",
                style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            SelectionContainer {
                Text(
                    status.provisioningCommand, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = c.text,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).background(c.text.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).padding(12.dp),
                )
            }
            Text(
                "Depois, volte aqui: as opções de fixação total aparecem nesta seção, junto com o botão para desfazer.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(20.dp),
            )
        }
    }
}
