package br.smarthome.launcher.feature.launcher.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.LiveGradientSlider
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.rememberEntity
import br.smarthome.launcher.ha.AlarmCommands
import br.smarthome.launcher.ha.AlarmInfo
import br.smarthome.launcher.ha.ClimateCommands
import br.smarthome.launcher.ha.ClimateInfo
import br.smarthome.launcher.ha.CoverCommands
import br.smarthome.launcher.ha.CoverFeature
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.LightCapabilities
import br.smarthome.launcher.ha.LightCommands
import br.smarthome.launcher.ha.MediaCommands
import br.smarthome.launcher.ha.MediaFeature
import br.smarthome.launcher.ha.MediaInfo
import br.smarthome.launcher.ha.brightnessPercent
import br.smarthome.launcher.ha.colorTempKelvin
import br.smarthome.launcher.ha.coverPosition
import br.smarthome.launcher.ha.coverTilt
import br.smarthome.launcher.ha.hsColor
import br.smarthome.launcher.ha.isOn
import br.smarthome.launcher.ha.sameAs
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Domínios que têm controles completos além do toque no widget. */
val DOMAINS_WITH_CONTROLS = setOf("light", "climate", "cover", "media_player", "alarm_control_panel")

/**
 * Controles completos de uma entidade, por cima da tela inicial: painel inferior no celular,
 * cartão central no tablet. Tocar fora fecha.
 */
@Composable
fun EntityControlsSheet(entityId: String, onDismiss: () -> Unit) {
    val env = LocalWidgetEnvironment.current
    val c = LauncherTheme.colors
    val entity = rememberEntity(entityId)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        val wide = maxWidth >= 600.dp && maxHeight >= 480.dp
        GlassSurface(
            Modifier
                .align(if (wide) Alignment.Center else Alignment.BottomCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.88f)
                // Toques dentro do painel não fecham.
                .pointerInput(Unit) { detectTapGestures { } },
            backgroundAlpha = 0.96f,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column {
                Header(entity, entityId, onDismiss)
                HorizontalDivider(thickness = 0.5.dp, color = c.cardBorder)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    when {
                        entity == null -> Message("Entidade indisponível no momento.")
                        entity.isUnavailable -> Message("O Home Assistant informa que este dispositivo está indisponível.")
                        entity.domain == "light" -> LightControls(entity, env)
                        entity.domain == "climate" -> ClimateControls(entity, env)
                        entity.domain == "cover" -> CoverControls(entity, env)
                        entity.domain == "media_player" -> MediaControls(entity, env)
                        entity.domain == "alarm_control_panel" -> AlarmControls(entity, env)
                        else -> Message("Sem controles adicionais para este tipo de entidade.")
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(entity: EntityState?, entityId: String, onDismiss: () -> Unit) {
    val c = LauncherTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(c.accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(EntityIcons.forEntity(entityId.substringBefore('.'), entity?.deviceClass), null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(entity?.friendlyName ?: entityId, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(entity?.let { EntityFormatting.state(it) } ?: "—", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        IconCircleButton(Icons.Filled.Close, "Fechar", onDismiss, size = 40.dp)
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LauncherTheme.colors.textMuted, modifier = Modifier.padding(20.dp))
}

// ------------------------------------------------------------------ luz

private val RAINBOW = Brush.horizontalGradient(
    listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { Color.hsv(it, 1f, 1f) },
)

@Composable
private fun LightControls(entity: EntityState, env: WidgetEnvironment) {
    val id = entity.entityId
    val caps = LightCapabilities.of(entity)
    SwitchRow("Ligada", entity.isOn, { env.callService("light", if (it) "turn_on" else "turn_off", id) })
    if (caps.brightness) {
        LiveGradientSlider(
            "Brilho", (entity.brightnessPercent() ?: 0).toFloat(), 1f..100f,
            Brush.horizontalGradient(listOf(Color(0xFF26272B), Color(0xFFFFF3D6))),
            label = { if (!entity.isOn && it < 1f) "Apagada" else "${it.roundToInt()}%" },
            onCommit = { env.callService("light", "turn_on", id, LightCommands.brightness(it.roundToInt())) },
        )
    }
    if (caps.colorTemp) {
        val k = (entity.colorTempKelvin() ?: (caps.minKelvin + caps.maxKelvin) / 2).toFloat()
        LiveGradientSlider(
            "Temperatura de cor", k, caps.minKelvin.toFloat()..caps.maxKelvin.toFloat(),
            Brush.horizontalGradient(listOf(Color(0xFFFFA94D), Color(0xFFFFF4E5), Color(0xFFCFE3FF))),
            label = { "${(it / 50).roundToInt() * 50} K" },
            onCommit = { env.callService("light", "turn_on", id, LightCommands.colorTemp(it.roundToInt())) },
        )
    }
    if (caps.color) {
        val (hue, saturation) = entity.hsColor() ?: (30f to 0f)
        LiveGradientSlider(
            "Cor", hue, 0f..360f, RAINBOW, label = { "${it.roundToInt()}°" },
            onCommit = { env.callService("light", "turn_on", id, LightCommands.hs(it, saturation.coerceAtLeast(60f))) },
        )
        LiveGradientSlider(
            "Saturação", saturation, 0f..100f,
            Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f))),
            label = { "${it.roundToInt()}%" },
            onCommit = { env.callService("light", "turn_on", id, LightCommands.hs(hue, it)) },
        )
    }
    if (caps.color || caps.colorTemp) {
        Text("Atalhos", style = MaterialTheme.typography.titleSmall, color = LauncherTheme.colors.text, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (caps.colorTemp) {
                Swatch(Color(0xFFFFC98A), "Branco quente") { env.callService("light", "turn_on", id, LightCommands.colorTemp(caps.minKelvin.coerceAtLeast(2700).coerceAtMost(caps.maxKelvin))) }
                Swatch(Color(0xFFE8F0FF), "Branco frio") { env.callService("light", "turn_on", id, LightCommands.colorTemp(caps.maxKelvin.coerceAtMost(6000).coerceAtLeast(caps.minKelvin))) }
            }
            if (caps.color) {
                listOf(0f to "Vermelho", 30f to "Laranja", 55f to "Amarelo", 120f to "Verde", 190f to "Ciano", 230f to "Azul", 275f to "Roxo", 320f to "Rosa")
                    .forEach { (h, name) -> Swatch(Color.hsv(h, 0.85f, 1f), name) { env.callService("light", "turn_on", id, LightCommands.hs(h, 100f)) } }
            }
        }
    }
}

@Composable
private fun Swatch(color: Color, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(color)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
    )
}

// ------------------------------------------------------------------ climatização

@Composable
private fun ClimateControls(entity: EntityState, env: WidgetEnvironment) {
    val c = LauncherTheme.colors
    val id = entity.entityId
    val info = ClimateInfo.of(entity)
    val off = info.mode == "off"

    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Ambiente", style = MaterialTheme.typography.labelMedium, color = c.textMuted)
            Text(info.current?.let { EntityFormatting.number(it, "°") } ?: "—", style = MaterialTheme.typography.displaySmall, color = c.text)
            info.currentHumidity?.let { Text("Umidade ${EntityFormatting.number(it, "%")}", style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
        }
        info.action?.let { EntityFormatting.hvacActions[it] }?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = c.accent)
        }
    }

    if (!off && info.supportsRange) {
        TargetStepper("Mínima", info.targetLow, info) { env.callService("climate", "set_temperature", id, ClimateCommands.range(it, info.targetHigh ?: it)) }
        TargetStepper("Máxima", info.targetHigh, info) { env.callService("climate", "set_temperature", id, ClimateCommands.range(info.targetLow ?: it, it)) }
    } else if (!off && info.supportsTarget) {
        TargetStepper("Temperatura desejada", info.target, info) { env.callService("climate", "set_temperature", id, ClimateCommands.temperature(it)) }
    }

    if (info.modes.isNotEmpty()) {
        ChoiceRow("Modo", info.modes, info.mode, { EntityFormatting.hvacModes[it] ?: EntityFormatting.climateOption(it) }, {
            env.callService("climate", "set_hvac_mode", id, ClimateCommands.hvacMode(it))
        })
    }
    val fanMode = info.fanMode
    if (info.fanModes.isNotEmpty() && fanMode != null) {
        ChoiceRow("Ventilador", info.fanModes, fanMode, EntityFormatting::climateOption, { env.callService("climate", "set_fan_mode", id, ClimateCommands.fanMode(it)) })
    }
    val swingMode = info.swingMode
    if (info.swingModes.isNotEmpty() && swingMode != null) {
        ChoiceRow("Oscilação", info.swingModes, swingMode, EntityFormatting::climateOption, { env.callService("climate", "set_swing_mode", id, ClimateCommands.swingMode(it)) })
    }
    val presetMode = info.presetMode
    if (info.presetModes.isNotEmpty() && presetMode != null) {
        ChoiceRow("Predefinição", info.presetModes, presetMode, EntityFormatting::climateOption, { env.callService("climate", "set_preset_mode", id, ClimateCommands.presetMode(it)) })
    }
}

/** − valor + ; envia ~0,8 s depois do último toque, mantendo o valor escolhido até o aparelho confirmar. */
@Composable
private fun TargetStepper(title: String, current: Double?, info: ClimateInfo, onSend: (Double) -> Unit) {
    val c = LauncherTheme.colors
    var pending by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(pending) {
        val value = pending ?: return@LaunchedEffect
        delay(800)
        onSend(value)
        delay(8_000)
        pending = null
    }
    LaunchedEffect(current) { if (pending?.sameAs(current) == true) pending = null }
    val shown = pending ?: current
    fun adjust(delta: Double) {
        val base = pending ?: current ?: return
        pending = info.clamp(base + delta)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
        IconCircleButton(Icons.Filled.Remove, "Diminuir $title", { adjust(-info.step) }, size = 48.dp, enabled = shown != null && shown > info.min)
        Text(
            shown?.let { EntityFormatting.number(it, "°", if (info.step < 1) 1 else 0) } ?: "—",
            style = MaterialTheme.typography.headlineMedium,
            color = if (pending != null) c.accent else c.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(110.dp),
        )
        IconCircleButton(Icons.Filled.Add, "Aumentar $title", { adjust(info.step) }, size = 48.dp, enabled = shown != null && shown < info.max)
    }
}

// ------------------------------------------------------------------ cortina

@Composable
private fun CoverControls(entity: EntityState, env: WidgetEnvironment) {
    val c = LauncherTheme.colors
    val id = entity.entityId
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (entity.supports(CoverFeature.OPEN)) PillButton("Abrir", { env.callService("cover", "open_cover", id) }, icon = Icons.Filled.KeyboardArrowUp, style = PillStyle.TONAL)
        if (entity.supports(CoverFeature.STOP)) PillButton("Parar", { env.callService("cover", "stop_cover", id) }, icon = Icons.Filled.Stop, style = PillStyle.TONAL)
        if (entity.supports(CoverFeature.CLOSE)) PillButton("Fechar", { env.callService("cover", "close_cover", id) }, icon = Icons.Filled.KeyboardArrowDown, style = PillStyle.TONAL)
    }
    val track = Brush.horizontalGradient(listOf(c.text.copy(alpha = 0.15f), c.accent))
    if (entity.supports(CoverFeature.SET_POSITION)) {
        LiveGradientSlider(
            "Posição", (entity.coverPosition() ?: 0).toFloat(), 0f..100f, track,
            label = { "${it.roundToInt()}% aberta" },
            onCommit = { env.callService("cover", "set_cover_position", id, CoverCommands.position(it.roundToInt())) },
        )
    }
    if (entity.supports(CoverFeature.SET_TILT_POSITION)) {
        LiveGradientSlider(
            "Inclinação", (entity.coverTilt() ?: 0).toFloat(), 0f..100f, track,
            label = { "${it.roundToInt()}%" },
            onCommit = { env.callService("cover", "set_cover_tilt_position", id, CoverCommands.tilt(it.roundToInt())) },
        )
    }
}

// ------------------------------------------------------------------ mídia

@Composable
private fun MediaControls(entity: EntityState, env: WidgetEnvironment) {
    val c = LauncherTheme.colors
    val id = entity.entityId
    val info = MediaInfo.of(entity)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(info.title ?: if (info.off) "Desligado" else EntityFormatting.state(entity), style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        listOfNotNull(info.artist, info.source).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun Btn(icon: ImageVector, label: String, service: String, feature: Int, active: Boolean = false) {
            if (entity.supports(feature)) {
                IconCircleButton(icon, label, { env.callService("media_player", service, id) }, size = if (active) 64.dp else 52.dp, active = active)
                Spacer(Modifier.width(14.dp))
            }
        }
        if (entity.supports(MediaFeature.TURN_ON) && info.off) Btn(Icons.Filled.PowerSettingsNew, "Ligar", "turn_on", MediaFeature.TURN_ON, active = true)
        if (!info.off) {
            Btn(Icons.Filled.SkipPrevious, "Anterior", "media_previous_track", MediaFeature.PREVIOUS_TRACK)
            if (entity.supports(MediaFeature.PAUSE) || entity.supports(MediaFeature.PLAY)) {
                IconCircleButton(if (info.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (info.playing) "Pausar" else "Tocar", { env.callService("media_player", "media_play_pause", id) }, size = 64.dp, active = true)
                Spacer(Modifier.width(14.dp))
            }
            Btn(Icons.Filled.SkipNext, "Próxima", "media_next_track", MediaFeature.NEXT_TRACK)
            Btn(Icons.Filled.Stop, "Parar", "media_stop", MediaFeature.STOP)
        }
    }
    if (!info.off && entity.supports(MediaFeature.VOLUME_SET)) {
        LiveGradientSlider(
            "Volume", (info.volume ?: 0f) * 100f, 0f..100f,
            Brush.horizontalGradient(listOf(c.text.copy(alpha = 0.15f), c.accent)),
            label = { "${it.roundToInt()}%" },
            onCommit = { env.callService("media_player", "volume_set", id, MediaCommands.volume(it / 100f)) },
        )
    }
    if (!info.off && entity.supports(MediaFeature.VOLUME_MUTE)) {
        SwitchRow("Sem som", info.muted, { env.callService("media_player", "volume_mute", id, MediaCommands.mute(it)) })
    }
    val source = info.source
    if (!info.off && info.sources.isNotEmpty() && source != null) {
        ChoiceRow("Fonte", info.sources, source, { it }, { env.callService("media_player", "select_source", id, MediaCommands.source(it)) })
    }
    if (!info.off && entity.supports(MediaFeature.TURN_OFF)) {
        PillButton("Desligar", { env.callService("media_player", "turn_off", id) }, icon = Icons.Filled.PowerSettingsNew, style = PillStyle.OUTLINE, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    }
}

// ------------------------------------------------------------------ alarme

@Composable
private fun AlarmControls(entity: EntityState, env: WidgetEnvironment) {
    val c = LauncherTheme.colors
    val id = entity.entityId
    val info = AlarmInfo.of(entity)
    var code by remember(id) { mutableStateOf("") }
    var error by remember(id) { mutableStateOf<String?>(null) }
    // Estado mudou (armou/desarmou): limpa o código digitado.
    LaunchedEffect(info.state) { code = ""; error = null }

    val stateColor = when (info.state) {
        "disarmed" -> c.success
        "triggered" -> c.danger
        "pending", "arming", "disarming" -> c.warning
        else -> c.accent
    }
    Text(
        EntityFormatting.state(entity), style = MaterialTheme.typography.headlineSmall, color = stateColor,
        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
    )

    fun send(service: String, needsCode: Boolean) {
        if (needsCode && code.isEmpty()) {
            error = "Digite o código"
            return
        }
        env.callService("alarm_control_panel", service, id, AlarmCommands.withCode(code.takeIf { needsCode || it.isNotEmpty() }))
        code = ""
        error = null
    }

    when (info.codeFormat) {
        "number" -> Keypad(code, onChange = { code = it; error = null })
        "text" -> LabeledTextField("Código", code, { code = it; error = null }, secret = true, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
    error?.let { Text(it, color = c.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (info.armed) {
            PillButton("Desarmar", { send("alarm_disarm", info.needsCodeToDisarm) }, modifier = Modifier.fillMaxWidth())
        } else {
            info.armModes.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { mode ->
                        PillButton("Armar · ${mode.label}", { send(mode.service, info.needsCodeToArm) }, style = PillStyle.TONAL, modifier = Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Keypad(code: String, onChange: (String) -> Unit) {
    val c = LauncherTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (code.isEmpty()) "Código" else "•".repeat(code.length),
            style = if (code.isEmpty()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineSmall.copy(letterSpacing = 6.sp),
            color = if (code.isEmpty()) c.textMuted else c.text,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "⌫")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(c.text.copy(alpha = 0.08f))
                            .clickable(role = Role.Button, onClickLabel = if (key == "⌫") "Apagar" else if (key == "C") "Limpar" else key) {
                                when (key) {
                                    "C" -> onChange("")
                                    "⌫" -> onChange(code.dropLast(1))
                                    else -> if (code.length < 12) onChange(code + key)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == "⌫") Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = c.text, modifier = Modifier.size(22.dp))
                        else Text(key, style = MaterialTheme.typography.headlineSmall, color = c.text)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
