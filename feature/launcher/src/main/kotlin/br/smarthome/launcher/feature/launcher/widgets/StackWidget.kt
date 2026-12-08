package br.smarthome.launcher.feature.launcher.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.IconCatalog
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.double
import br.smarthome.launcher.ha.isOn
import br.smarthome.launcher.model.HourFormat
import br.smarthome.launcher.model.ItemSize
import br.smarthome.launcher.model.StackArrangement
import br.smarthome.launcher.model.StackItem
import br.smarthome.launcher.model.StackSpec
import br.smarthome.launcher.model.TextAlignment
import java.time.ZonedDateTime

/** Cartão combinado: cada item ocupa uma fatia proporcional ao tamanho escolhido. */
@Composable
fun StackWidget(spec: StackSpec) {
    val ws = LocalWidgetStyle.current
    val seconds = spec.items.any { it is StackItem.Clock && it.showSeconds }
    val now by rememberNow(if (seconds) TickPrecision.SECOND else TickPrecision.MINUTE)
    WidgetTap(onTap = null)
    if (spec.items.isEmpty()) {
        AutoSizeText(
            "Cartão vazio: adicione itens no editor", Modifier.fillMaxSize(), TextStyle(fontFamily = ws.fontFamily), ws.muted,
            maxFontSize = 18.sp, contentAlignment = Alignment.Center,
        )
        return
    }
    if (spec.arrangement == StackArrangement.VERTICAL) {
        Column(Modifier.fillMaxSize()) {
            spec.items.forEach { item -> StackItemView(item, now, spec, Modifier.fillMaxWidth().weight(item.size.weight)) }
        }
    } else {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            spec.items.forEachIndexed { i, item ->
                if (i > 0) Spacer(Modifier.width(14.dp))
                StackItemView(item, now, spec, Modifier.fillMaxHeight().weight(item.size.weight))
            }
        }
    }
}

@Composable
private fun StackItemView(item: StackItem, now: ZonedDateTime, spec: StackSpec, modifier: Modifier) {
    val ws = LocalWidgetStyle.current
    val align = spec.alignment
    when (item) {
        is StackItem.Clock -> {
            val context = LocalContext.current
            val is24 = when (item.hourFormat) {
                HourFormat.SYSTEM -> DateFormat.is24HourFormat(context)
                HourFormat.H24 -> true
                HourFormat.H12 -> false
            }
            val hours = if (is24) "%02d".format(now.hour) else "%d".format((now.hour + 11) % 12 + 1)
            val text = buildString {
                append(hours).append(':').append("%02d".format(now.minute))
                if (item.showSeconds) append(':').append("%02d".format(now.second))
                if (!is24) append(if (now.hour < 12) " AM" else " PM")
            }
            AutoSizeText(
                text, modifier,
                TextStyle(fontFamily = ws.fontFamily, fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Light, textAlign = align.toTextAlign()),
                ws.text, template = text.replace(Regex("[0-9]"), "8"), maxFontSize = item.size.maxFont(), scale = ws.textScale,
                contentAlignment = align.toAlignment(),
            )
        }
        is StackItem.Date -> IconLine(
            if (spec.showIcons) Icons.Filled.CalendarToday else null, ws.accent, formatDate(now, item.style), ws.muted, modifier, align, item.size,
        )
        is StackItem.Greeting -> IconLine(
            if (spec.showIcons) Icons.Filled.WavingHand else null, ws.accent,
            greetingFor(now.hour) + item.name.trim().takeIf { it.isNotEmpty() }?.let { ", $it" }.orEmpty(),
            ws.text, modifier, align, item.size, bold = true,
        )
        is StackItem.Weather -> WeatherLine(item, spec.showIcons, modifier, align)
        is StackItem.Entity -> EntityLine(item, spec.showIcons, modifier, align)
        is StackItem.Text -> IconLine(null, ws.accent, item.text, ws.text, modifier, align, item.size)
    }
}

@Composable
private fun WeatherLine(item: StackItem.Weather, showIcon: Boolean, modifier: Modifier, align: TextAlignment) {
    val ws = LocalWidgetStyle.current
    val entity = rememberEntity(item.entityId)
    val a = entity?.attributes
    val text = when {
        entity == null -> "Tempo indisponível"
        entity.isUnavailable -> "Indisponível"
        else -> listOfNotNull(
            a?.double("temperature")?.let { EntityFormatting.number(it, "°", 0) },
            if (item.showCondition) EntityFormatting.weatherConditions[entity.state] ?: entity.state else null,
            if (item.showHumidity) a?.double("humidity")?.let { "Umidade ${EntityFormatting.number(it, "%", 0)}" } else null,
        ).joinToString(" · ")
    }
    val (icon, tint) = weatherIcon(entity?.state, ws.text)
    IconLine(if (showIcon) icon else null, tint, text, ws.text, modifier, align, item.size)
}

@Composable
private fun EntityLine(item: StackItem.Entity, showIcon: Boolean, modifier: Modifier, align: TextAlignment) {
    val ws = LocalWidgetStyle.current
    val env = LocalWidgetEnvironment.current
    val entity = rememberEntity(item.entityId)
    val domain = item.entityId.substringBefore('.')
    val state = when {
        entity == null -> "não encontrada"
        entity.isUnavailable -> "indisponível"
        domain == "sensor" || domain == "binary_sensor" -> EntityFormatting.sensor(entity, null)
        else -> EntityFormatting.state(entity)
    }
    val name = item.title ?: entity?.friendlyName ?: item.entityId
    val text = if (item.showName) "$name: $state" else state
    val icon = IconCatalog.icon(item.icon) ?: EntityIcons.forEntity(domain, entity?.deviceClass)
    val active = entity?.isOn == true
    IconLine(
        if (showIcon) icon else null, if (active) ws.accent else ws.muted, text, ws.text, modifier, align, item.size,
        onClick = entity?.let { e -> entityTapAction(e, env) },
    )
}

/** Toque num item de entidade: liga/desliga, executa ou abre os controles, conforme o tipo. */
internal fun entityTapAction(entity: EntityState, env: WidgetEnvironment): (() -> Unit)? = when (entity.domain) {
    "light", "switch", "input_boolean", "fan", "automation" -> ({ env.callService(entity.domain, "toggle", entity.entityId) })
    "scene", "script" -> ({ env.callService(entity.domain, "turn_on", entity.entityId) })
    "button", "input_button" -> ({ env.callService(entity.domain, "press", entity.entityId) })
    "cover", "climate", "media_player", "alarm_control_panel", "lock" -> ({ env.openControls(entity.entityId) })
    else -> null
}

/** Uma linha com ícone opcional e texto que se ajusta ao espaço. */
@Composable
private fun IconLine(
    icon: ImageVector?,
    iconTint: Color,
    text: String,
    color: Color,
    modifier: Modifier,
    align: TextAlignment,
    size: ItemSize,
    bold: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val ws = LocalWidgetStyle.current
    BoxWithConstraints(modifier.then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)) {
        val h = maxHeight
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = when (align) {
                TextAlignment.START -> Arrangement.Start
                TextAlignment.CENTER -> Arrangement.Center
                TextAlignment.END -> Arrangement.End
            },
        ) {
            if (icon != null) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(min(h * 0.62f, 56.dp)))
                Spacer(Modifier.width(min(h * 0.18f, 12.dp)))
            }
            // fill = false: o texto ocupa só a largura dele, e ícone + texto ficam juntos no alinhamento.
            AutoSizeText(
                text, Modifier.weight(1f, fill = false).fillMaxHeight(),
                TextStyle(fontFamily = ws.fontFamily, fontWeight = if (bold) FontWeight.SemiBold else null, textAlign = align.toTextAlign()),
                color, maxFontSize = size.maxFont(), scale = ws.textScale, contentAlignment = Alignment.CenterStart,
            )
        }
    }
}

/** Teto da fonte por tamanho: mantém a hierarquia entre itens com textos de comprimentos diferentes. */
private fun ItemSize.maxFont() = when (this) {
    ItemSize.SMALL -> 26.sp
    ItemSize.MEDIUM -> 40.sp
    ItemSize.LARGE -> 400.sp
}
