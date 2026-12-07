package br.smarthome.launcher.feature.settings.alerts

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherColors
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.model.AlertAnimation
import br.smarthome.launcher.model.AlertPosition
import br.smarthome.launcher.model.AlertPriority
import br.smarthome.launcher.model.AlertRecord
import br.smarthome.launcher.model.AlertSettings
import br.smarthome.launcher.model.AlertStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Situação das permissões que afetam alertas com a central fora da tela. */
data class AlertPermissions(
    val notifications: Boolean,
    /** null = não se aplica (Android < 14 concede sozinho). */
    val fullScreen: Boolean?,
    val batteryUnrestricted: Boolean,
)

private fun readPermissions(context: Context): AlertPermissions {
    val nm = NotificationManagerCompat.from(context)
    val power = context.getSystemService(PowerManager::class.java)
    return AlertPermissions(
        notifications = nm.areNotificationsEnabled(),
        fullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) nm.canUseFullScreenIntent() else null,
        batteryUnrestricted = power.isIgnoringBatteryOptimizations(context.packageName),
    )
}

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

@Composable
fun AlertsScreen(viewModel: AlertsViewModel, onBack: () -> Unit, onShowTest: () -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var permissions by remember { mutableStateOf(readPermissions(context)) }
    LifecycleResumeEffect(Unit) {
        permissions = readPermissions(context)
        onPauseOrDispose { }
    }
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissions = readPermissions(context)
        if (!permissions.notifications) {
            open(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
    }
    val s = settings ?: AlertSettings()
    ScreenScaffold(title = "Alertas", onBack = onBack, subtitle = "Avisos do Home Assistant na tela") {
        AlertsContent(
            settings = s,
            defaultDeviceName = viewModel.defaultDeviceName,
            history = history,
            permissions = permissions,
            onChange = viewModel::update,
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    open(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
            },
            onRequestFullScreen = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    open(context, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null)))
                }
            },
            onOpenBattery = { open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            onShowTest = onShowTest,
            onClearHistory = viewModel::clearHistory,
        )
    }
}

/** Conteúdo da seção (sem estado próprio; testável por captura de tela). */
@Composable
fun ColumnScope.AlertsContent(
    settings: AlertSettings,
    defaultDeviceName: String,
    history: List<AlertRecord>,
    permissions: AlertPermissions,
    onChange: ((AlertSettings) -> AlertSettings) -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBattery: () -> Unit,
    onShowTest: () -> Unit,
    onClearHistory: () -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsGroup("Recebimento") {
        SwitchRow(
            "Mostrar alertas do Home Assistant", settings.enabled, { v -> onChange { it.copy(enabled = v) } },
            subtitle = "Desligado, os alertas que chegarem são ignorados",
        )
        RowDivider()
        // Estado local: o cursor não pula enquanto grava.
        var name by remember { mutableStateOf(settings.deviceName) }
        LaunchedEffect(settings.deviceName) { if (settings.deviceName != name.trim()) name = settings.deviceName }
        LabeledTextField(
            "Nome desta central", name, { name = it; onChange { s -> s.copy(deviceName = it.trim()) } },
            placeholder = defaultDeviceName,
            supportingText = "Alertas com \"targets\" só aparecem nas centrais com esse nome. Em branco: $defaultDeviceName",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }

    SettingsGroup("Com a central fora da tela") {
        SwitchRow(
            "Manter a conexão em segundo plano", settings.backgroundDelivery, { v -> onChange { it.copy(backgroundDelivery = v) } },
            subtitle = "Alertas chegam mesmo com outro app aberto. Mostra uma notificação fixa (exigência do Android). " +
                "Desligado, o Android pode pausar a conexão e o alerta só chega quando a central voltar à tela.",
        )
        RowDivider()
        PermissionRow(
            Icons.Filled.Notifications, "Notificações", permissions.notifications,
            okText = "Permitidas: alertas viram notificação quando a central não está na tela",
            missingText = "Bloqueadas: sem a central na tela, o alerta não aparece. Toque para permitir",
            onClick = onRequestNotifications,
        )
        permissions.fullScreen?.let { allowed ->
            RowDivider()
            PermissionRow(
                Icons.Filled.Fullscreen, "Alertas críticos por cima de outros apps", allowed,
                okText = "Permitido: alertas críticos abrem a central em tela cheia",
                missingText = "Não permitido: críticos chegam só como notificação. Toque para permitir",
                onClick = onRequestFullScreen,
            )
        }
        RowDivider()
        PermissionRow(
            Icons.Filled.BatteryAlert, "Otimização de bateria", permissions.batteryUnrestricted,
            okText = "Sem restrição: o Android não corta a conexão para economizar",
            missingText = "Restrita: alguns aparelhos encerram a conexão. Toque e escolha \"Não otimizar\" para esta central",
            onClick = onOpenBattery,
        )
    }

    SettingsGroup("Aparência") {
        ChoiceRow("Estilo", AlertStyle.entries, settings.defaultStyle, { it.label }, { v -> onChange { it.copy(defaultStyle = v) } }, subtitle = "Quando o alerta não define um")
        ChoiceRow("Posição", AlertPosition.entries, settings.position, { it.label }, { v -> onChange { it.copy(position = v) } })
        ChoiceRow("Animação", AlertAnimation.entries, settings.animation, { it.label }, { v -> onChange { it.copy(animation = v) } })
        ChoiceRow(
            "Tempo na tela", listOf(10, 20, 30, 60, 0), settings.defaultDurationSeconds, { if (it == 0) "Até fechar" else "$it s" },
            { v -> onChange { it.copy(defaultDurationSeconds = v) } }, subtitle = "Alertas críticos ficam até alguém fechar",
        )
        RowDivider()
        SwitchRow("Sons", settings.sounds, { v -> onChange { it.copy(sounds = v) } }, subtitle = "Usa os sons de notificação e de alarme do Android")
        RowDivider()
        SwitchRow("Críticos sempre em tela cheia", settings.criticalFullScreen, { v -> onChange { it.copy(criticalFullScreen = v) } })
        PillButton(
            "Mostrar alerta de teste", onClick = onShowTest, icon = Icons.Filled.NotificationsActive, style = PillStyle.TONAL,
            modifier = Modifier.padding(16.dp),
        )
    }

    SettingsGroup("Histórico") {
        if (history.isEmpty()) {
            Text("Nenhum alerta recebido ainda.", style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(20.dp))
        } else {
            val shown = history.take(HISTORY_SHOWN)
            shown.forEachIndexed { i, r ->
                if (i > 0) RowDivider()
                HistoryRow(r, c)
            }
            if (history.size > HISTORY_SHOWN) {
                Text(
                    "Mostrando os $HISTORY_SHOWN mais recentes de ${history.size}.",
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            PillButton("Limpar histórico", onClick = onClearHistory, icon = Icons.Filled.DeleteSweep, style = PillStyle.OUTLINE, modifier = Modifier.padding(16.dp))
        }
    }

    SettingsGroup("Como enviar do Home Assistant") {
        Text(
            "Com a integração \"Smart Home Launcher\" (HACS), use a ação abaixo numa automação — funciona com qualquer usuário:",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
        )
        Code(EXAMPLE_INTEGRATION)
        Text(
            "Sem a integração, dispare o evento \"$EVENT\" (o token configurado aqui precisa ser de um administrador):",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp),
        )
        Code(EXAMPLE_EVENT)
        Text(
            "Campos: title, message, icon, image, camera, sound (default, alarm, none), priority (low, normal, high, critical), " +
                "duration (s), style (banner, card, fullscreen), animation, color, actions, open, tag, targets. " +
                "Para apagar: clear: true com a mesma tag.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        )
    }
}

private const val HISTORY_SHOWN = 50
private const val EVENT = "smart_home_launcher_alert"

private val EXAMPLE_INTEGRATION = """
action: smart_home_launcher.send_alert
data:
  title: Porta aberta
  message: A porta da frente está aberta há 5 minutos
  priority: high
  camera: camera.entrada
  actions:
    - title: Trancar
      service: lock.lock
      data:
        entity_id: lock.porta_frente
""".trim()

private val EXAMPLE_EVENT = """
event: smart_home_launcher_alert
event_data:
  title: Movimento detectado
  message: Garagem
  icon: mdi:motion-sensor
  open: camera.garagem
""".trim()

@Composable
private fun Code(text: String) {
    val c = LauncherTheme.colors
    SelectionContainer {
        Text(
            text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = c.text,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                .background(c.text.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).padding(12.dp),
        )
    }
}

@Composable
private fun PermissionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, ok: Boolean, okText: String, missingText: String, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    SettingsRow(
        title, subtitle = if (ok) okText else missingText, icon = icon, iconTint = if (ok) c.success else c.warning,
        onClick = onClick, showChevron = !ok,
    )
}

private val TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm")

@Composable
private fun HistoryRow(r: AlertRecord, c: LauncherColors) {
    val a = r.alert
    val color = when (a.priority) {
        AlertPriority.LOW -> c.textMuted
        AlertPriority.NORMAL -> c.accent
        AlertPriority.HIGH -> c.warning
        AlertPriority.CRITICAL -> c.danger
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp).size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                (if (a.test) "[teste] " else "") + a.title.ifBlank { a.message },
                style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (a.title.isNotBlank() && a.message.isNotBlank()) {
                Text(a.message, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val outcome = r.outcome?.let { o -> if (r.actionTitle != null) "${o.label}: ${r.actionTitle}" else o.label } ?: "Na tela"
            Text(
                "${TIME.format(Instant.ofEpochMilli(a.receivedAt).atZone(ZoneId.systemDefault()))} · ${a.priority.label} · $outcome",
                style = MaterialTheme.typography.labelSmall, color = c.textMuted.copy(alpha = 0.85f),
            )
        }
    }
}
