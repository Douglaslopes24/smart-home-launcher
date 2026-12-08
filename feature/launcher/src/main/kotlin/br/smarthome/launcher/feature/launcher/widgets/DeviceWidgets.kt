package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.ha.AlarmInfo
import br.smarthome.launcher.ha.ClimateCommands
import br.smarthome.launcher.ha.ClimateInfo
import br.smarthome.launcher.ha.CoverFeature
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.int
import br.smarthome.launcher.ha.LightCapabilities
import br.smarthome.launcher.ha.MediaFeature
import br.smarthome.launcher.ha.MediaInfo
import br.smarthome.launcher.ha.brightnessPercent
import br.smarthome.launcher.ha.coverPosition
import br.smarthome.launcher.ha.isOn
import br.smarthome.launcher.ha.rgbColor
import br.smarthome.launcher.ha.sameAs
import br.smarthome.launcher.ha.string
import br.smarthome.launcher.model.ActionSpec
import br.smarthome.launcher.model.AlarmSpec
import br.smarthome.launcher.model.ClimateSpec
import br.smarthome.launcher.model.CoverSpec
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.MediaSpec
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.ToggleSpec
import br.smarthome.launcher.model.WidgetPart
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ sensor

@Composable
fun SensorWidget(spec: SensorSpec) = EntityGate(spec) { entity ->
    val ws = LocalWidgetStyle.current
    val name = (spec.title ?: entity.friendlyName).takeIf { ws.shows(WidgetPart.NAME) }
    val value = (if (entity.isUnavailable) "Indisponível" else EntityFormatting.sensor(entity, spec.decimals)).takeIf { ws.shows(WidgetPart.STATE) || entity.isUnavailable }
    val active = entity.domain == "binary_sensor" && entity.isOn
    val icon = shownIcon(EntityIcons.forEntity(entity.domain, entity.deviceClass))?.takeIf { spec.showIcon }
    val info = changedAgo(entity)?.takeIf { ws.shows(WidgetPart.INFO) }
    WidgetTap(onTap = null)
    // Indisponível: esmaecido e sem o destaque de um valor real.
    val unavailable = entity.isUnavailable
    BoxWithConstraints(Modifier.fillMaxSize().alpha(if (unavailable) 0.55f else 1f)) {
        val boxHeight = maxHeight
        val wide = maxWidth >= maxHeight * 2.2f
        val nameStyle = TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.Medium)
        val valueStyle = TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold)
        val infoStyle = TextStyle(fontFamily = ws.fontFamily)
        if (wide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    IconBubble(icon, active, min(boxHeight * 0.78f, 64.dp))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (name != null) AutoSizeText(name, Modifier.fillMaxWidth().weight(0.4f), nameStyle, ws.muted, maxFontSize = 18.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart)
                    if (value != null) AutoSizeText(value, Modifier.fillMaxWidth().weight(0.6f), valueStyle, ws.text, maxFontSize = if (unavailable) 24.sp else 56.sp, scale = ws.textScale, contentAlignment = Alignment.CenterStart)
                    if (info != null) AutoSizeText(info, Modifier.fillMaxWidth().weight(0.25f), infoStyle, ws.muted, maxFontSize = 13.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                if (icon != null || name != null) {
                    Row(Modifier.fillMaxWidth().weight(0.32f), verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            IconBubble(icon, active, min(boxHeight * 0.28f, 48.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        if (name != null) AutoSizeText(name, Modifier.weight(1f).fillMaxHeight(), nameStyle, ws.muted, maxFontSize = 18.sp, scale = ws.textScale, contentAlignment = Alignment.CenterStart)
                    }
                }
                if (value != null) AutoSizeText(value, Modifier.fillMaxWidth().weight(0.68f), valueStyle, ws.text, maxFontSize = if (unavailable) 24.sp else 72.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart)
                if (info != null) AutoSizeText(info, Modifier.fillMaxWidth().weight(0.16f), infoStyle, ws.muted, maxFontSize = 13.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart)
            }
        }
    }
}

// ------------------------------------------------------------------ luz

@Composable
fun LightWidget(spec: LightSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val name = spec.title ?: entity.friendlyName
    if (entity.isUnavailable) return@EntityGate Unavailable(EntityIcons.forEntity("light"), name)
    val caps = LightCapabilities.of(entity)
    val hasControls = caps.brightness || caps.colorTemp || caps.color
    val percent = entity.brightnessPercent()
    val tint = if (entity.isOn) lightColor(entity) else null
    WidgetTap(
        onTap = { env.callService("light", "toggle", entity.entityId) },
        onLongPress = if (hasControls) ({ env.openControls(entity.entityId) }) else null,
    )
    DeviceTile(
        icon = if (entity.isOn) Icons.Filled.Lightbulb else Icons.Outlined.Lightbulb,
        name = name,
        status = if (entity.isOn) "Ligada" + (percent?.let { " · $it%" } ?: "") else "Desligada",
        active = entity.isOn,
        iconTint = tint,
        info = listOfNotNull(
            if (entity.isOn) entity.attributes.int("color_temp_kelvin")?.let { "$it K" } else null,
            changedAgo(entity, if (entity.isOn) "Ligada" else "Desligada"),
        ).joinToString(" · "),
        trailing = if (hasControls) ({ MiniButton(Icons.Filled.Tune, "Ajustar $name", { env.openControls(entity.entityId) }) }) else null,
        footer = if (spec.showBrightness && percent != null) ({ ProgressLine(percent / 100f, tint ?: LocalWidgetStyle.current.accent) }) else null,
    )
}

/** Cor do ícone de uma luz acesa: a cor real dela; branco puro vira um branco quente legível. */
private fun lightColor(entity: EntityState): Color {
    val rgb = entity.rgbColor() ?: return Color(0xFFFFD58A)
    val (r, g, b) = rgb
    return if (r > 235 && g > 235 && b > 235) Color(0xFFFFE2A8) else Color(r, g, b)
}

// ------------------------------------------------------------------ interruptor

@Composable
fun ToggleWidget(spec: ToggleSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val name = spec.title ?: entity.friendlyName
    val icon = EntityIcons.forEntity(entity.domain, entity.deviceClass)
    if (entity.isUnavailable) return@EntityGate Unavailable(icon, name)
    WidgetTap(onTap = { env.callService(entity.domain, "toggle", entity.entityId) })
    DeviceTile(
        icon = icon,
        name = name,
        status = EntityFormatting.state(entity),
        active = entity.isOn,
        info = changedAgo(entity),
        trailing = { SwitchIndicator(entity.isOn) },
    )
}

/** Indicador visual de liga/desliga (o cartão inteiro é o botão). */
@Composable
private fun SwitchIndicator(on: Boolean) {
    val ws = LocalWidgetStyle.current
    val c = LauncherTheme.colors
    Box(
        Modifier.width(44.dp).height(26.dp).clip(CircleShape)
            .background(if (on) ws.accent else ws.text.copy(alpha = 0.15f)),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(26.dp).background(Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(18.dp).background(if (on) c.onAccent else ws.text.copy(alpha = 0.7f), CircleShape))
        }
    }
}

// ------------------------------------------------------------------ cena, script, botão

@Composable
fun ActionWidget(spec: ActionSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val name = spec.title ?: entity.friendlyName
    val icon = EntityIcons.forEntity(entity.domain, entity.deviceClass)
    if (entity.isUnavailable) return@EntityGate Unavailable(icon, name)
    var fired by remember { mutableStateOf(false) }
    LaunchedEffect(fired) {
        if (fired) {
            delay(1_600)
            fired = false
        }
    }
    val service = when (entity.domain) {
        "button", "input_button" -> "press"
        else -> "turn_on" // scene, script
    }
    val running = entity.domain == "script" && entity.isOn
    WidgetTap(onTap = {
        env.callService(entity.domain, service, entity.entityId)
        fired = true
    })
    DeviceTile(
        icon = if (fired) Icons.Filled.Check else icon,
        name = name,
        status = when {
            fired -> "Executado"
            running -> "Executando…"
            else -> "Toque para executar"
        },
        active = fired || running,
        info = changedAgo(entity, "Última vez"),
    )
}

// ------------------------------------------------------------------ cortina / portão

@Composable
fun CoverWidget(spec: CoverSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val name = spec.title ?: entity.friendlyName
    val icon = EntityIcons.forEntity("cover", entity.deviceClass)
    if (entity.isUnavailable) return@EntityGate Unavailable(icon, name)
    val position = entity.coverPosition()
    val canPosition = entity.supports(CoverFeature.SET_POSITION)
    val open = entity.state == "open" || entity.state == "opening"
    WidgetTap(
        onTap = if (canPosition) ({ env.openControls(entity.entityId) }) else ({ env.callService("cover", "toggle", entity.entityId) }),
        onLongPress = if (canPosition) ({ env.openControls(entity.entityId) }) else null,
    )
    val buttons: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (entity.supports(CoverFeature.OPEN)) MiniButton(Icons.Filled.KeyboardArrowUp, "Abrir", { env.callService("cover", "open_cover", entity.entityId) })
            if (entity.supports(CoverFeature.STOP)) MiniButton(Icons.Filled.Stop, "Parar", { env.callService("cover", "stop_cover", entity.entityId) })
            if (entity.supports(CoverFeature.CLOSE)) MiniButton(Icons.Filled.KeyboardArrowDown, "Fechar", { env.callService("cover", "close_cover", entity.entityId) })
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight = maxHeight
        val wide = maxWidth >= boxHeight * 2.2f
        DeviceTile(
            icon = icon,
            name = name,
            status = EntityFormatting.state(entity) + (position?.let { " · $it%" } ?: ""),
            active = open,
            info = changedAgo(entity),
            trailing = if (wide) buttons else null,
            footer = if (!wide && boxHeight > 120.dp) ({ buttons() }) else null,
            footerPart = WidgetPart.CONTROLS,
        )
    }
}

// ------------------------------------------------------------------ climatização

@Composable
fun ClimateWidget(spec: ClimateSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val ws = LocalWidgetStyle.current
    val c = LauncherTheme.colors
    val name = spec.title ?: entity.friendlyName
    if (entity.isUnavailable) return@EntityGate Unavailable(Icons.Filled.Thermostat, name)
    val info = ClimateInfo.of(entity)
    val off = info.mode == "off"

    // Toques seguidos em +/- acumulam; o alvo é enviado ~0,8 s depois do último toque.
    var pending by remember(entity.entityId) { mutableStateOf<Double?>(null) }
    LaunchedEffect(pending) {
        val value = pending ?: return@LaunchedEffect
        delay(800)
        env.callService("climate", "set_temperature", entity.entityId, ClimateCommands.temperature(value))
        delay(8_000) // se o aparelho não confirmar, volta a mostrar o valor real
        pending = null
    }
    LaunchedEffect(info.target) { if (pending?.sameAs(info.target) == true) pending = null }
    val target = pending ?: info.target
    fun adjust(delta: Double) {
        val base = pending ?: info.target ?: return
        pending = info.clamp(base + delta)
    }

    val tint = when (info.action) {
        "heating", "preheating" -> c.warning
        "cooling" -> ws.accent
        else -> null
    }
    val status = listOfNotNull(
        info.action?.let { EntityFormatting.hvacActions[it] } ?: EntityFormatting.hvacModes[info.mode],
        info.currentHumidity?.let { "Umidade ${EntityFormatting.number(it, "%")}" },
    ).joinToString(" · ")
    WidgetTap(onTap = { env.openControls(entity.entityId) })

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight = maxHeight
        val controlSize = min(min(boxHeight * 0.34f, 44.dp), maxWidth * 0.16f)
        val showTarget = !off && info.supportsTarget && !info.supportsRange && target != null
        val icon = shownIcon(Icons.Filled.Thermostat)
        val showName = ws.shows(WidgetPart.NAME)
        val showStatus = ws.shows(WidgetPart.STATE) && status.isNotEmpty()
        val extra = if (ws.shows(WidgetPart.INFO)) {
            listOfNotNull(
                entity.attributes.string("fan_mode")?.let { "Ventilação $it" },
                entity.attributes.string("preset_mode")?.takeIf { it != "none" }?.let { "Modo $it" },
                entity.attributes.string("swing_mode")?.takeIf { it != "off" }?.let { "Oscilar $it" },
            ).joinToString(" · ").ifEmpty { null }
        } else null
        Column(Modifier.fillMaxSize()) {
            if (icon != null || showName || showStatus || extra != null) {
                Row(Modifier.fillMaxWidth().weight(0.42f), verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        IconBubble(icon, !off, min(boxHeight * 0.36f, 48.dp), tint)
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        if (showName) AutoSizeText(name, Modifier.fillMaxWidth().weight(1f), TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), ws.text, maxFontSize = 22.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart)
                        if (showStatus) AutoSizeText(status, Modifier.fillMaxWidth().weight(0.85f), TextStyle(fontFamily = ws.fontFamily), ws.muted, maxFontSize = 17.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart)
                        if (extra != null) AutoSizeText(extra, Modifier.fillMaxWidth().weight(0.6f), TextStyle(fontFamily = ws.fontFamily), ws.muted, maxFontSize = 13.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().weight(0.58f), verticalAlignment = Alignment.CenterVertically) {
                AutoSizeText(
                    info.current?.let { EntityFormatting.number(it, "°") } ?: "—",
                    Modifier.weight(1f).fillMaxHeight(),
                    TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.Light), ws.text,
                    maxFontSize = 64.sp, scale = ws.textScale, contentAlignment = Alignment.CenterStart,
                )
                when {
                    !ws.shows(WidgetPart.CONTROLS) -> Unit
                    showTarget -> {
                        MiniButton(Icons.Filled.Remove, "Diminuir temperatura", { adjust(-info.step) }, controlSize)
                        AutoSizeText(
                            EntityFormatting.number(target!!, "°", if (info.step < 1) 1 else 0),
                            Modifier.width(controlSize * 2f).height(controlSize),
                            TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), if (pending != null) ws.accent else ws.text,
                            maxFontSize = 26.sp, contentAlignment = Alignment.Center,
                        )
                        MiniButton(Icons.Filled.Add, "Aumentar temperatura", { adjust(info.step) }, controlSize)
                    }
                    !off && info.supportsRange -> AutoSizeText(
                        "${EntityFormatting.number(info.targetLow!!, "°")} – ${EntityFormatting.number(info.targetHigh!!, "°")}",
                        Modifier.width(controlSize * 4f).height(controlSize), TextStyle(fontFamily = ws.fontFamily), ws.text,
                        maxFontSize = 22.sp, contentAlignment = Alignment.CenterEnd,
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ mídia

@Composable
fun MediaWidget(spec: MediaSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val ws = LocalWidgetStyle.current
    val name = spec.title ?: entity.friendlyName
    val icon = EntityIcons.forEntity("media_player", entity.deviceClass)
    if (entity.isUnavailable) return@EntityGate Unavailable(icon, name)
    val info = MediaInfo.of(entity)
    WidgetTap(onTap = { env.openControls(entity.entityId) })
    val headline = when {
        info.off -> "Desligado"
        info.title != null -> info.title!!
        else -> EntityFormatting.state(entity)
    }
    val detail = listOfNotNull(if (info.off) null else info.artist, info.source).joinToString(" · ").ifEmpty { name }
    // Capa do que está tocando (entity_picture, servida pelo próprio HA).
    val picture = if (info.off) null else entity.attributes.string("entity_picture")
    val artwork by produceState<ImageBitmap?>(null, picture) { value = picture?.let { env.haImage(it) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight = maxHeight
        val button = min(min(boxHeight * 0.36f, 46.dp), maxWidth * 0.14f)
        val controls: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (info.off) {
                    if (entity.supports(MediaFeature.TURN_ON)) MiniButton(Icons.Filled.PowerSettingsNew, "Ligar", { env.callService("media_player", "turn_on", entity.entityId) }, button)
                } else {
                    if (entity.supports(MediaFeature.PREVIOUS_TRACK)) MiniButton(Icons.Filled.SkipPrevious, "Anterior", { env.callService("media_player", "media_previous_track", entity.entityId) }, button)
                    if (entity.supports(MediaFeature.PAUSE) || entity.supports(MediaFeature.PLAY)) {
                        MiniButton(
                            if (info.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (info.playing) "Pausar" else "Tocar",
                            { env.callService("media_player", "media_play_pause", entity.entityId) }, button, active = true,
                        )
                    }
                    if (entity.supports(MediaFeature.NEXT_TRACK)) MiniButton(Icons.Filled.SkipNext, "Próxima", { env.callService("media_player", "media_next_track", entity.entityId) }, button)
                }
            }
        }
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val artSize = min(boxHeight * 0.6f, 56.dp)
            val art = artwork
            val bubbleIcon = shownIcon(icon)
            if (bubbleIcon != null) {
                if (art != null && ws.iconOverride == null) {
                    Image(art, "Capa", contentScale = ContentScale.Crop, modifier = Modifier.size(artSize).clip(RoundedCornerShape(12.dp)))
                } else {
                    IconBubble(bubbleIcon, info.playing, artSize)
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (ws.shows(WidgetPart.STATE)) AutoSizeText(headline, Modifier.fillMaxWidth().weight(1f), TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), ws.text, maxFontSize = 24.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart)
                if (ws.shows(WidgetPart.NAME)) AutoSizeText(detail, Modifier.fillMaxWidth().weight(0.8f), TextStyle(fontFamily = ws.fontFamily), ws.muted, maxFontSize = 18.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart)
            }
            if (ws.shows(WidgetPart.CONTROLS)) {
                Spacer(Modifier.width(8.dp))
                controls()
            }
        }
    }
}

// ------------------------------------------------------------------ alarme

@Composable
fun AlarmWidget(spec: AlarmSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val c = LauncherTheme.colors
    val name = spec.title ?: entity.friendlyName
    if (entity.isUnavailable) return@EntityGate Unavailable(Icons.Filled.Shield, name)
    val info = AlarmInfo.of(entity)
    val tint = when (info.state) {
        "disarmed" -> c.success
        "triggered" -> c.danger
        "pending", "arming", "disarming" -> c.warning
        else -> LocalWidgetStyle.current.accent
    }
    WidgetTap(onTap = { env.openControls(entity.entityId) })
    DeviceTile(
        icon = if (info.state == "triggered") Icons.Filled.NotificationsActive else Icons.Filled.Shield,
        name = name,
        status = EntityFormatting.state(entity),
        active = true,
        iconTint = tint,
        info = changedAgo(entity),
    )
}

// ------------------------------------------------------------------ comuns

@Composable
private fun Unavailable(icon: ImageVector, name: String) {
    WidgetTap(onTap = null)
    DeviceTile(icon = icon, name = name, status = "Indisponível", active = false, dimmed = true)
}

/** Botão redondo dentro de um widget (consome o toque, então não aciona o cartão). */
@Composable
fun MiniButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 38.dp,
    active: Boolean = false,
) {
    val ws = LocalWidgetStyle.current
    val c = LauncherTheme.colors
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) ws.accent else ws.text.copy(alpha = 0.1f))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (active) c.onAccent else ws.text, modifier = Modifier.size(size * 0.56f))
    }
}
