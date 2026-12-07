package br.smarthome.launcher.feature.launcher.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.model.DateLayout
import br.smarthome.launcher.model.DateSpec
import br.smarthome.launcher.model.TextAlignment
import br.smarthome.launcher.model.TextSpec
import java.time.format.DateTimeFormatter

@Composable
fun DateWidget(spec: DateSpec) {
    val ws = LocalWidgetStyle.current
    val now by rememberNow(TickPrecision.MINUTE)
    val locale = currentLocale()
    val dayPattern = remember(locale, spec.showYear) {
        DateFormat.getBestDateTimePattern(locale, if (spec.showYear) "dMMMMyyyy" else "dMMMM")
    }
    val dayText = DateTimeFormatter.ofPattern(dayPattern, locale).format(now)
    val weekday = DateTimeFormatter.ofPattern("EEEE", locale).format(now).replaceFirstChar { it.titlecase(locale) }
    val style = TextStyle(fontFamily = ws.fontFamily)

    when {
        !spec.showWeekday -> AutoSizeText(dayText, Modifier.fillMaxSize(), style, ws.text, scale = ws.textScale)
        spec.layout == DateLayout.STACKED -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            AutoSizeText(weekday, Modifier.fillMaxWidth().weight(1f), style.copy(fontWeight = FontWeight.SemiBold), ws.text, scale = ws.textScale)
            AutoSizeText(dayText, Modifier.fillMaxWidth().weight(0.8f), style, ws.muted, scale = ws.textScale)
        }
        else -> AutoSizeText("$weekday, $dayText", Modifier.fillMaxSize(), style, ws.text, scale = ws.textScale)
    }
}

@Composable
fun TextWidget(spec: TextSpec) {
    val ws = LocalWidgetStyle.current
    val align = when (spec.alignment) {
        TextAlignment.START -> TextAlign.Start
        TextAlignment.CENTER -> TextAlign.Center
        TextAlignment.END -> TextAlign.End
    }
    val boxAlign = when (spec.alignment) {
        TextAlignment.START -> Alignment.CenterStart
        TextAlignment.CENTER -> Alignment.Center
        TextAlignment.END -> Alignment.CenterEnd
    }
    AutoSizeText(
        spec.text, Modifier.fillMaxSize(),
        TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.Medium, textAlign = align),
        ws.text, maxLines = 4, textAlign = align, scale = ws.textScale, contentAlignment = boxAlign,
    )
}
