package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.StatusLevel
import br.smarthome.launcher.data.describe
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.StatusDot
import br.smarthome.launcher.model.ConnectivitySpec

@Composable
fun ConnectivityWidget(spec: ConnectivitySpec) {
    val env = LocalWidgetEnvironment.current
    val network by env.network.collectAsStateWithLifecycle()
    val ha by env.haState.collectAsStateWithLifecycle()
    val c = LauncherTheme.colors
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        if (spec.showNetwork) StatusLine(networkLine(network), Modifier.fillMaxWidth().weight(1f))
        if (spec.showHomeAssistant) {
            val info = ha.describe()
            val action: (() -> Unit)? = when (ha) {
                HaConnectionState.NotConfigured, is HaConnectionState.AuthFailed -> env::openHomeAssistantSettings
                is HaConnectionState.Disconnected -> env::reconnectHomeAssistant
                else -> null
            }
            StatusLine(
                StatusLineData(
                    icon = Icons.Filled.Hub,
                    title = if (ha is HaConnectionState.Connected || ha is HaConnectionState.NotConfigured) "Home Assistant" else info.title,
                    detail = if (ha is HaConnectionState.Connected) "Conectado · ${info.detail}" else info.detail,
                    color = when (info.level) {
                        StatusLevel.OK -> c.success
                        StatusLevel.WORKING -> c.accent
                        StatusLevel.WARNING -> c.warning
                        StatusLevel.ERROR -> c.danger
                        StatusLevel.NEUTRAL -> c.textMuted
                    },
                    pulsing = info.level == StatusLevel.WORKING,
                ),
                Modifier.fillMaxWidth().weight(1f)
                    .then(if (action != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = action) else Modifier),
            )
        }
    }
}

data class StatusLineData(
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val color: Color,
    val pulsing: Boolean = false,
)

@Composable
private fun networkLine(status: NetworkStatus): StatusLineData {
    val c = LauncherTheme.colors
    val icon = when (status.transport) {
        Transport.WIFI -> Icons.Filled.Wifi
        Transport.ETHERNET -> Icons.Filled.Cable
        Transport.CELLULAR -> Icons.Filled.SignalCellularAlt
        Transport.VPN -> Icons.Filled.VpnLock
        Transport.OTHER -> Icons.Filled.Wifi
        Transport.NONE -> Icons.Filled.WifiOff
    }
    val detail = when {
        !status.connected -> "Desconectado"
        !status.internet -> "Sem acesso à internet"
        status.signalLevel != null -> "Internet OK · sinal ${status.signalLevel}/4"
        else -> "Internet OK"
    }
    val color = when {
        !status.connected -> c.danger
        !status.internet -> c.warning
        else -> c.success
    }
    return StatusLineData(icon, status.transport.label, detail, color)
}

@Composable
fun StatusLine(data: StatusLineData, modifier: Modifier = Modifier) {
    val ws = LocalWidgetStyle.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(data.icon, null, tint = ws.text, modifier = Modifier.fillMaxHeight(0.55f).squareByHeight())
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            AutoSizeText(data.title, Modifier.fillMaxWidth().weight(1f), TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), ws.text, maxFontSize = 40.sp, scale = ws.textScale)
            AutoSizeText(data.detail, Modifier.fillMaxWidth().weight(0.85f), TextStyle(fontFamily = ws.fontFamily), ws.muted, maxFontSize = 30.sp, scale = ws.textScale)
        }
        StatusDot(data.color, pulsing = data.pulsing, size = 8.dp)
    }
}

/** Largura = altura, para ícones que acompanham o tamanho da linha. */
fun Modifier.squareByHeight(): Modifier = layout { measurable, constraints ->
    val side = constraints.maxHeight.coerceAtMost(constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = side, maxWidth = side, minHeight = side, maxHeight = side))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
