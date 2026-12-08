package br.smarthome.launcher.feature.launcher.widgets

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.Forecasts
import br.smarthome.launcher.ha.double
import br.smarthome.launcher.ha.string
import br.smarthome.launcher.model.ForecastMode
import br.smarthome.launcher.model.WeatherSpec
import br.smarthome.launcher.model.WidgetPart
import kotlinx.coroutines.flow.flowOf
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeatherWidget(spec: WeatherSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    val ws = LocalWidgetStyle.current
    val now = LocalTimeSource.current.now()
    val locale = currentLocale()
    WidgetTap(onTap = null)
    if (entity.isUnavailable) {
        DeviceTile(icon = Icons.Filled.Cloud, name = spec.title ?: entity.friendlyName, status = "Indisponível", active = false, dimmed = true)
        return@EntityGate
    }

    val hourly = spec.forecast == ForecastMode.HOURLY
    val type = remember(entity.supportedFeatures, spec.forecast) {
        if (spec.forecast == ForecastMode.NONE) null else Forecasts.typeFor(entity, preferHourly = hourly)
    }
    val flow = remember(env, entity.entityId, type) { if (type == null) flowOf(emptyList()) else env.forecast(entity.entityId, type) }
    val subscribed by flow.collectAsStateWithLifecycle(emptyList())
    val items = when {
        spec.forecast == ForecastMode.NONE -> emptyList()
        subscribed.isNotEmpty() -> subscribed
        else -> Forecasts.fromAttributes(entity)
    }.take(spec.forecastCount.coerceIn(1, 8))

    val a = entity.attributes
    val unit = a.string("temperature_unit") ?: "°"
    val temperature = a.double("temperature")?.let { EntityFormatting.number(it, if (unit.startsWith("°")) "°" else unit, 0) } ?: "—"
    val (icon, tint) = weatherIcon(entity.state, ws.text)
    val condition = (EntityFormatting.weatherConditions[entity.state] ?: entity.state).takeIf { ws.shows(WidgetPart.STATE) }
    val humidity = a.double("humidity")?.let { "Umidade ${EntityFormatting.number(it, "%", 0)}" }
    // Completo: a 2ª linha vira os detalhes (umidade, vento, sensação), em vez do nome.
    val extras = if (ws.shows(WidgetPart.INFO)) {
        listOfNotNull(
            humidity,
            a.double("wind_speed")?.let { "Vento ${EntityFormatting.number(it, a.string("wind_speed_unit") ?: "km/h", 0)}" },
            a.double("apparent_temperature")?.let { "Sensação ${EntityFormatting.number(it, "°", 0)}" },
        ).joinToString(" · ").ifEmpty { null }
    } else null
    val name = (spec.title ?: entity.friendlyName).takeIf { ws.shows(WidgetPart.NAME) }
    val headline = when {
        spec.title != null && name != null -> name
        extras != null -> condition ?: name ?: ""
        else -> listOfNotNull(condition, humidity).joinToString(" · ").ifEmpty { name.orEmpty() }
    }
    val subtitle = when {
        extras != null -> extras
        spec.title != null && name != null -> listOfNotNull(condition, humidity).joinToString(" · ")
        else -> name?.takeIf { it != headline }.orEmpty()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight = maxHeight
        val boxWidth = maxWidth
        val showForecast = items.isNotEmpty() && boxHeight >= 110.dp && ws.shows(WidgetPart.BAR)
        val icon = shownIcon(icon)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().weight(if (showForecast) 0.55f else 1f), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = if (LocalWidgetStyle.current.iconOverride != null) ws.text else tint, modifier = Modifier.size(min(boxHeight * (if (showForecast) 0.4f else 0.7f), 72.dp)))
                    Spacer(Modifier.width(12.dp))
                }
                AutoSizeText(
                    temperature, Modifier.fillMaxHeight().width(boxWidth * 0.3f),
                    TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.Light), ws.text,
                    maxFontSize = 72.sp, scale = ws.textScale, contentAlignment = Alignment.CenterStart,
                )
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    AutoSizeText(
                        headline, Modifier.fillMaxWidth().weight(1f),
                        TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.Medium), ws.text,
                        maxFontSize = 20.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart,
                    )
                    AutoSizeText(
                        subtitle, Modifier.fillMaxWidth().weight(0.85f),
                        TextStyle(fontFamily = ws.fontFamily), ws.muted,
                        maxFontSize = 16.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart,
                    )
                }
            }
            if (showForecast) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().weight(0.45f)) {
                    items.forEachIndexed { index, f ->
                        ForecastCell(f, label = forecastLabel(f, type == "hourly", index, now.zone, now.toLocalDate(), locale), modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastCell(f: Forecast, label: String, modifier: Modifier) {
    val ws = LocalWidgetStyle.current
    val (icon, tint) = weatherIcon(f.condition, ws.text)
    val temps = listOfNotNull(f.temperature, f.templow).joinToString(" / ") { EntityFormatting.number(it, "°", 0) }
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        AutoSizeText(label, Modifier.fillMaxWidth().weight(0.3f), TextStyle(fontFamily = ws.fontFamily, textAlign = TextAlign.Center), ws.muted, maxFontSize = 15.sp, scale = ws.textScale, contentAlignment = Alignment.Center)
        Icon(icon, null, tint = tint, modifier = Modifier.weight(0.4f).fillMaxWidth())
        AutoSizeText(temps, Modifier.fillMaxWidth().weight(0.3f), TextStyle(fontFamily = ws.fontFamily, textAlign = TextAlign.Center), ws.text, maxFontSize = 15.sp, scale = ws.textScale, contentAlignment = Alignment.Center)
    }
}

private fun forecastLabel(f: Forecast, hourly: Boolean, index: Int, zone: ZoneId, today: java.time.LocalDate, locale: Locale): String =
    runCatching {
        val time = OffsetDateTime.parse(f.time).atZoneSameInstant(zone)
        when {
            hourly -> "%02dh".format(time.hour)
            index == 0 && time.toLocalDate() == today -> "Hoje"
            else -> time.format(DateTimeFormatter.ofPattern("EEE", locale)).trimEnd('.').replaceFirstChar { it.titlecase(locale) }
        }
    }.getOrDefault("")

/** Ícone e cor de cada condição do tempo (nomes do Home Assistant). */
fun weatherIcon(condition: String?, default: Color): Pair<ImageVector, Color> = when (condition) {
    "sunny" -> Icons.Filled.WbSunny to Color(0xFFFBBF24)
    "clear-night" -> Icons.Filled.NightsStay to Color(0xFFC4B5FD)
    "partlycloudy" -> Icons.Filled.FilterDrama to Color(0xFFFCD34D)
    "cloudy" -> Icons.Filled.Cloud to default.copy(alpha = 0.85f)
    "fog" -> Icons.Filled.Dehaze to default.copy(alpha = 0.75f)
    "rainy", "pouring" -> Icons.Filled.Umbrella to Color(0xFF67E8F9)
    "lightning", "lightning-rainy" -> Icons.Filled.FlashOn to Color(0xFFFBBF24)
    "snowy", "snowy-rainy" -> Icons.Filled.AcUnit to Color(0xFFE0F2FE)
    "hail" -> Icons.Filled.Grain to Color(0xFFBAE6FD)
    "windy", "windy-variant" -> Icons.Filled.Air to default.copy(alpha = 0.85f)
    "exceptional" -> Icons.Filled.Warning to Color(0xFFF87171)
    else -> Icons.Filled.Cloud to default.copy(alpha = 0.7f)
}
