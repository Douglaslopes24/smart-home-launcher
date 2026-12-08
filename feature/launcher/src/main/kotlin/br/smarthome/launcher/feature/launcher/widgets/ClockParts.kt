package br.smarthome.launcher.feature.launcher.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.ha.double
import br.smarthome.launcher.ha.string
import br.smarthome.launcher.model.DateStyle
import br.smarthome.launcher.model.TextAlignment
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** "Bom dia" (5h–12h), "Boa tarde" (12h–18h), "Boa noite". */
fun greetingFor(hour: Int): String = when (hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

/** Data no formato escolhido, no idioma do aparelho. */
@Composable
fun formatDate(now: ZonedDateTime, style: DateStyle): String {
    val locale = currentLocale()
    val formatter = remember(locale, style) {
        val skeleton = when (style) {
            DateStyle.LONG -> "EEEEdMMMM"
            DateStyle.SHORT -> "EEEdMMM"
            DateStyle.NUMERIC -> "ddMMyyyy"
        }
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
    return formatter.format(now).replaceFirstChar { it.titlecase(locale) }
}

fun TextAlignment.toAlignment(): Alignment = when (this) {
    TextAlignment.START -> Alignment.CenterStart
    TextAlignment.CENTER -> Alignment.Center
    TextAlignment.END -> Alignment.CenterEnd
}

fun TextAlignment.toTextAlign(): TextAlign = when (this) {
    TextAlignment.START -> TextAlign.Start
    TextAlignment.CENTER -> TextAlign.Center
    TextAlignment.END -> TextAlign.End
}

/** Ícone da condição e temperatura de uma entidade de tempo, numa linha que se ajusta à altura. */
@Composable
fun WeatherChip(entityId: String, modifier: Modifier = Modifier, color: Color, alignment: Alignment = Alignment.CenterStart) {
    val ws = LocalWidgetStyle.current
    val entity = rememberEntity(entityId)
    val temperature = entity?.attributes?.double("temperature")
    val unit = entity?.attributes?.string("temperature_unit") ?: "°"
    val text = when {
        entity == null || entity.isUnavailable -> "—"
        temperature != null -> EntityFormatting.number(temperature, if (unit.startsWith("°")) "°" else unit, 0)
        else -> EntityFormatting.weatherConditions[entity.state] ?: entity.state
    }
    val (icon, tint) = weatherIcon(entity?.state, color)
    BoxWithConstraints(modifier, contentAlignment = alignment) {
        val h = maxHeight
        val w = maxWidth
        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(minOf(h * 0.8f, 96.dp)))
            Spacer(Modifier.width(h * 0.12f))
            Box(Modifier.width(minOf(w - h, h * 2.6f).coerceAtLeast(1.dp)).fillMaxHeight()) {
                AutoSizeText(text, Modifier, TextStyle(fontFamily = ws.fontFamily), color, maxFontSize = 96.sp, scale = ws.textScale)
            }
        }
    }
}
