package br.smarthome.launcher.feature.launcher.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.data.BatteryStatus
import br.smarthome.launcher.data.DeviceInfo
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.RadioState
import br.smarthome.launcher.data.StatusLevel
import br.smarthome.launcher.data.StorageStatus
import br.smarthome.launcher.data.SystemBrightnessState
import br.smarthome.launcher.data.SystemScreen
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.data.describe
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.GradientSlider
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.StatusDot
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.DisplaySettings
import br.smarthome.launcher.model.ThemeMode
import java.util.Locale
import kotlin.math.roundToInt

/** Tudo que o painel rápido mostra. Montado pela tela inicial a partir dos repositórios. */
@Immutable
data class QuickPanelState(
    val ha: HaConnectionState,
    val network: NetworkStatus,
    val wifi: RadioState,
    val bluetooth: RadioState,
    val battery: BatteryStatus?,
    val powerSave: Boolean,
    val display: DisplaySettings,
    val systemBrightness: SystemBrightnessState,
    val canWriteSystemBrightness: Boolean,
    val keepScreenOn: Boolean,
    val themeMode: ThemeMode,
    val device: DeviceInfo,
    val addresses: List<String>,
    val storage: StorageStatus?,
    val lock: LockState = LockState.NO_PIN,
    /** Regra de brilho inteligente valendo agora (null = brilho manual). */
    val brightnessRule: String? = null,
    /** (id, nome) dos perfis; a troca aparece com mais de um. */
    val profiles: List<Pair<String, String>> = emptyList(),
    val activeProfileId: String? = null,
)

enum class LockState { NO_PIN, UNLOCKED, LOCKED }

interface QuickPanelActions {
    fun close()
    fun reconnectHomeAssistant()
    fun openHomeAssistantSettings()
    fun openSystem(screen: SystemScreen)

    /** Enquanto arrasta: muda só a tela, na hora. */
    fun previewBrightness(level: Float)

    /** Ao soltar: grava (na central ou no sistema, conforme o modo). */
    fun commitBrightness(level: Float)

    /** Volta a seguir o sistema (ou liga o brilho automático, no modo do aparelho todo). */
    fun automaticBrightness()
    fun setSystemWideBrightness(enabled: Boolean)
    fun setNightMode(enabled: Boolean)
    fun setKeepScreenOn(enabled: Boolean)
    fun setThemeMode(mode: ThemeMode)
    fun editHome()
    fun openSettings()
    fun openWallpaper()

    /** Bloqueia, libera (com PIN) ou leva à configuração do PIN. */
    fun toggleLock()

    fun switchProfile(id: String)
}

/**
 * Painel que desce do topo: conexão com o Home Assistant, brilho, rede, rádios, modo noturno,
 * tema e dados do aparelho. Arrastar para cima, tocar fora ou voltar fecha.
 * [sheetModifier] recebe a animação de entrada/saída do cartão (o fundo só esmaece).
 */
@Composable
fun QuickPanel(state: QuickPanelState, actions: QuickPanelActions, sheetModifier: Modifier = Modifier) {
    val c = LauncherTheme.colors
    val closeDistance = with(LocalDensity.current) { 56.dp.toPx() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions::close),
    ) {
        val columns = if (maxWidth >= 560.dp) 3 else 2
        val dragToClose = Modifier.pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = { if (total < -closeDistance) actions.close() },
            ) { change, dy ->
                total += dy
                change.consume()
            }
        }
        GlassSurface(
            sheetModifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(12.dp)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.94f)
                // Toques dentro do painel não fecham.
                .pointerInput(Unit) { detectTapGestures { } },
            backgroundAlpha = 0.96f,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column {
                Header(state.battery, actions, dragToClose)
                HorizontalDivider(thickness = 0.5.dp, color = c.cardBorder)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    HomeAssistantCard(state.ha, actions)
                    BrightnessSection(state, actions)
                    Tiles(state, actions, columns)
                    if (state.profiles.size > 1 && state.activeProfileId != null) {
                        val names = state.profiles.toMap()
                        ChoiceRow("Perfil", state.profiles.map { it.first }, state.activeProfileId, { names[it] ?: it }, actions::switchProfile)
                    }
                    ChoiceRow(
                        "Tema", ThemeMode.entries, state.themeMode, { it.label }, actions::setThemeMode,
                        subtitle = if (state.display.nightMode) "No modo noturno a central usa o preto absoluto" else null,
                    )
                    DeviceCard(state, actions)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PillButton("Editar tela", onClick = actions::editHome, icon = Icons.Filled.Dashboard, style = PillStyle.TONAL)
                        PillButton("Papel de parede", onClick = actions::openWallpaper, icon = Icons.Filled.Wallpaper, style = PillStyle.TONAL)
                        PillButton("Configurações", onClick = actions::openSettings, icon = Icons.Filled.Settings, style = PillStyle.TONAL)
                    }
                }
                // Alça: arrastar para cima fecha.
                Box(dragToClose.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(c.text.copy(alpha = 0.25f)))
                }
            }
        }
    }
}

@Composable
private fun Header(battery: BatteryStatus?, actions: QuickPanelActions, dragToClose: Modifier) {
    val c = LauncherTheme.colors
    Row(
        dragToClose.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Acesso rápido", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
        if (battery != null) {
            Icon(
                if (battery.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull, null,
                tint = if (battery.percent <= 15 && !battery.charging) c.danger else c.textMuted, modifier = Modifier.size(20.dp),
            )
            Text("${battery.percent}%", style = MaterialTheme.typography.labelLarge, color = c.textMuted, modifier = Modifier.padding(start = 2.dp, end = 12.dp))
        }
        IconCircleButton(Icons.Filled.Close, "Fechar", actions::close, size = 40.dp)
    }
}

// ------------------------------------------------------------------ Home Assistant

@Composable
private fun HomeAssistantCard(ha: HaConnectionState, actions: QuickPanelActions) {
    val c = LauncherTheme.colors
    val info = ha.describe()
    val color = when (info.level) {
        StatusLevel.OK -> c.success
        StatusLevel.WORKING -> c.accent
        StatusLevel.WARNING -> c.warning
        StatusLevel.ERROR -> c.danger
        StatusLevel.NEUTRAL -> c.textMuted
    }
    val status = if (ha is HaConnectionState.NotConfigured) info.detail
    else listOf(info.title, info.detail).filter { it.isNotBlank() }.joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color, size = 12.dp, pulsing = info.level == StatusLevel.WORKING)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Home Assistant", style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(status, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        when (ha) {
            is HaConnectionState.Disconnected ->
                PillButton("Tentar agora", onClick = actions::reconnectHomeAssistant, icon = Icons.Filled.Refresh, style = PillStyle.TONAL)
            is HaConnectionState.AuthFailed, HaConnectionState.NotConfigured ->
                PillButton("Configurar", onClick = actions::openHomeAssistantSettings, style = PillStyle.TONAL)
            else -> IconCircleButton(Icons.Filled.Settings, "Configurar Home Assistant", actions::openHomeAssistantSettings, size = 40.dp)
        }
    }
}

// ------------------------------------------------------------------ brilho

private val BRIGHTNESS_TRACK = Brush.horizontalGradient(listOf(Color(0xFF26292F), Color(0xFF8A8577), Color(0xFFFFF3D1)))

@Composable
private fun BrightnessSection(state: QuickPanelState, actions: QuickPanelActions) {
    val c = LauncherTheme.colors
    val d = state.display
    val systemMode = d.systemWide && state.canWriteSystemBrightness && !d.nightMode
    val stored = when {
        d.nightMode -> d.nightBrightness
        systemMode -> state.systemBrightness.level
        else -> d.brightness ?: state.systemBrightness.level
    }
    val automatic = when {
        d.nightMode -> false
        systemMode -> state.systemBrightness.automatic
        else -> d.brightness == null
    }
    // Valor do dedo até o novo valor gravado chegar (sem o controle "voltar" ao soltar).
    var local by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(stored) { local = null }
    val shown = local ?: stored

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.BrightnessMedium, null, tint = c.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (d.nightMode) "Brilho no modo noturno" else "Brilho",
                style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f),
            )
            Text(
                if (automatic && local == null) "Automático" else "${(shown * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge, color = c.accent,
            )
            if (!d.nightMode) {
                Spacer(Modifier.width(10.dp))
                Chip(if (systemMode) "Automático" else "Do sistema", selected = automatic, onClick = actions::automaticBrightness)
            }
        }
        GradientSlider(
            value = shown,
            onValueChange = { local = it; actions.previewBrightness(it) },
            onValueChangeFinished = { local?.let(actions::commitBrightness) },
            valueRange = DisplaySettings.MIN_BRIGHTNESS..1f,
            track = BRIGHTNESS_TRACK,
            contentDescription = "Brilho",
            modifier = Modifier.padding(top = 6.dp),
        )
        state.brightnessRule?.takeIf { !d.nightMode }?.let { rule ->
            Text(
                "Regra \"$rule\" valendo — um ajuste aqui vale até a próxima regra.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    if (!d.nightMode) {
        SwitchRow(
            "Ajustar o aparelho todo", systemMode,
            { enabled ->
                if (!enabled || state.canWriteSystemBrightness) actions.setSystemWideBrightness(enabled)
                else actions.openSystem(SystemScreen.WRITE_SETTINGS)
            },
            subtitle = when {
                state.canWriteSystemBrightness -> "Desligado, o brilho escolhido vale só enquanto a central estiver na tela"
                else -> "Precisa da permissão “Modificar configurações do sistema”. Toque para concedê-la"
            },
        )
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) c.onAccent else c.text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.accent else c.text.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// ------------------------------------------------------------------ atalhos de estado

private data class TileSpec(val icon: ImageVector, val title: String, val status: String, val active: Boolean, val onClick: () -> Unit)

@Composable
private fun Tiles(state: QuickPanelState, actions: QuickPanelActions, columns: Int) {
    val n = state.network
    val tiles = buildList {
        add(
            TileSpec(
                icon = when (n.transport) {
                    Transport.WIFI -> Icons.Filled.Wifi
                    Transport.ETHERNET -> Icons.Filled.SettingsEthernet
                    Transport.CELLULAR -> Icons.Filled.SignalCellularAlt
                    Transport.VPN -> Icons.Filled.VpnKey
                    Transport.OTHER -> Icons.Filled.Language
                    Transport.NONE -> Icons.Filled.WifiOff
                },
                title = "Internet",
                status = if (!n.connected) "Sem rede" else "${n.transport.label} · ${if (n.internet) "conectada" else "sem internet"}",
                active = n.internet,
                onClick = { actions.openSystem(SystemScreen.INTERNET) },
            ),
        )
        if (state.wifi != RadioState.ABSENT) {
            add(
                TileSpec(
                    if (state.wifi == RadioState.OFF) Icons.Filled.WifiOff else Icons.Filled.Wifi, "Wi-Fi",
                    if (state.wifi == RadioState.ON && n.transport == Transport.WIFI) "Conectado" else state.wifi.label,
                    state.wifi == RadioState.ON, { actions.openSystem(SystemScreen.WIFI) },
                ),
            )
        }
        if (state.bluetooth != RadioState.ABSENT) {
            add(
                TileSpec(
                    if (state.bluetooth == RadioState.ON) Icons.Filled.Bluetooth else Icons.Filled.BluetoothDisabled, "Bluetooth",
                    state.bluetooth.label, state.bluetooth == RadioState.ON, { actions.openSystem(SystemScreen.BLUETOOTH) },
                ),
            )
        }
        add(
            TileSpec(
                Icons.Filled.Bedtime, "Modo noturno", if (state.display.nightMode) "Ligado" else "Desligado",
                state.display.nightMode, { actions.setNightMode(!state.display.nightMode) },
            ),
        )
        add(
            TileSpec(
                Icons.Filled.BatterySaver, "Economia de energia", if (state.powerSave) "Ligada" else "Desligada",
                state.powerSave, { actions.openSystem(SystemScreen.BATTERY_SAVER) },
            ),
        )
        add(
            TileSpec(
                if (state.lock == LockState.LOCKED) Icons.Filled.Lock else Icons.Filled.LockOpen, "Bloqueio",
                when (state.lock) {
                    LockState.LOCKED -> "Ativo · toque para liberar"
                    LockState.UNLOCKED -> "Desligado · toque para bloquear"
                    LockState.NO_PIN -> "Defina um PIN"
                },
                state.lock == LockState.LOCKED, actions::toggleLock,
            ),
        )
        add(
            TileSpec(
                Icons.Filled.Visibility, "Tela sempre ligada", if (state.keepScreenOn) "Ligada" else "Desligada",
                state.keepScreenOn, { actions.setKeepScreenOn(!state.keepScreenOn) },
            ),
        )
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            // Mesma altura na fileira, mesmo quando um título ocupa duas linhas.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { QuickTile(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickTile(tile: TileSpec, modifier: Modifier) {
    val c = LauncherTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (tile.active) c.accent.copy(alpha = 0.16f) else c.text.copy(alpha = 0.06f))
            .clickable(role = Role.Button, onClickLabel = tile.title, onClick = tile.onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (tile.active) c.accent else c.text.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, null, tint = if (tile.active) c.onAccent else c.text, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(tile.title, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(tile.status, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ aparelho

@Composable
private fun DeviceCard(state: QuickPanelState, actions: QuickPanelActions) {
    val c = LauncherTheme.colors
    val lines = buildList {
        add("${state.device.model} · ${state.device.androidVersion}")
        state.battery?.let { b ->
            add("Bateria ${b.percent}%" + when { b.charging -> " · carregando"; b.plugged -> " · na tomada"; else -> "" })
        }
        state.storage?.let { add("Armazenamento: ${gigabytes(it.freeBytes)} livres de ${gigabytes(it.totalBytes)}") }
        if (state.addresses.isNotEmpty()) add("IP: " + state.addresses.joinToString(", "))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.text.copy(alpha = 0.06f))
            .clickable(onClickLabel = "Abrir informações do aparelho") { actions.openSystem(SystemScreen.DEVICE_INFO) }
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Aparelho", style = MaterialTheme.typography.titleSmall, color = c.text)
            Spacer(Modifier.height(2.dp))
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.textMuted, modifier = Modifier.alpha(0.8f))
    }
}

private fun gigabytes(bytes: Long): String = String.format(Locale.getDefault(), "%.1f GB", bytes / 1e9)
