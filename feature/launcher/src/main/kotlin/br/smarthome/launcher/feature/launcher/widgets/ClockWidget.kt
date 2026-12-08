package br.smarthome.launcher.feature.launcher.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.designsystem.toFontFamily
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ClockStyle
import br.smarthome.launcher.model.FontChoice
import br.smarthome.launcher.model.HourFormat
import java.time.ZonedDateTime
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClockWidget(spec: ClockSpec) {
    val context = LocalContext.current
    val is24 = when (spec.hourFormat) {
        HourFormat.SYSTEM -> DateFormat.is24HourFormat(context)
        HourFormat.H24 -> true
        HourFormat.H12 -> false
    }
    val needsSeconds = spec.showSeconds || (spec.animated && spec.style == ClockStyle.DIGITAL_RING)
    val precision = when {
        spec.style.analog && spec.showSeconds && spec.animated -> TickPrecision.FRAME
        needsSeconds || (spec.animated && !spec.style.analog) -> TickPrecision.SECOND
        else -> TickPrecision.MINUTE
    }
    val now by rememberNow(precision)
    if (spec.style.analog) AnalogClock(spec, now) else DigitalClock(spec, now, is24)
}

private fun defaultFontFor(style: ClockStyle): FontChoice = when (style) {
    ClockStyle.DIGITAL_THIN, ClockStyle.DIGITAL_RING, ClockStyle.DIGITAL_GLOW -> FontChoice.SANS_THIN
    ClockStyle.DIGITAL_SPLIT -> FontChoice.SANS_MEDIUM
    ClockStyle.DIGITAL_BOLD -> FontChoice.SANS_BLACK
    ClockStyle.DIGITAL_MONO -> FontChoice.MONO
    ClockStyle.DIGITAL_STACKED -> FontChoice.SANS_LIGHT
    else -> FontChoice.SANS
}

@Composable
private fun DigitalClock(spec: ClockSpec, now: ZonedDateTime, is24: Boolean) {
    val ws = LocalWidgetStyle.current
    val family: FontFamily = if (ws.fontExplicit) ws.fontFamily else defaultFontFor(spec.style).toFontFamily()
    val hours = if (is24) "%02d".format(now.hour) else "%d".format((now.hour + 11) % 12 + 1)
    val minutes = "%02d".format(now.minute)
    // Dois-pontos piscando a cada segundo quando animado e sem segundos visíveis.
    val colonVisible = !(spec.animated && !spec.showSeconds) || now.second % 2 == 0
    val colon = if (colonVisible) ":" else " "
    val amPm = if (is24) null else if (now.hour < 12) "AM" else "PM"
    val glow = if (spec.style == ClockStyle.DIGITAL_GLOW) Shadow(ws.accent, Offset.Zero, blurRadius = 42f) else null
    val base = TextStyle(fontFamily = family, color = ws.text, fontWeight = if (spec.style == ClockStyle.DIGITAL_BOLD) FontWeight.Black else null, shadow = glow)
    val align = spec.alignment.toAlignment()

    ClockFrame(spec, now) {
        when (spec.style) {
            ClockStyle.DIGITAL_STACKED -> Column(Modifier.fillMaxSize()) {
                AutoSizeText(hours.padStart(2, '0'), Modifier.fillMaxWidth().weight(1f), base, ws.text, template = "88", scale = ws.textScale, contentAlignment = align)
                AutoSizeText(minutes, Modifier.fillMaxWidth().weight(1f), base, ws.accent, template = "88", scale = ws.textScale, contentAlignment = align)
            }
            ClockStyle.DIGITAL_RING -> SecondsRing(now, ws.accent, ws.text.copy(alpha = 0.12f), spec.animated) {
                AutoSizeText("$hours$colon$minutes", Modifier.fillMaxSize(0.62f), base, ws.text, template = "88:88", scale = ws.textScale, contentAlignment = Alignment.Center)
            }
            ClockStyle.DIGITAL_SPLIT -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                AutoSizeText(hours, Modifier.weight(1f).fillMaxHeight(), base, ws.text, template = "88", scale = ws.textScale, contentAlignment = Alignment.CenterEnd)
                AutoSizeText(colon, Modifier.weight(0.3f).fillMaxHeight(), base, ws.muted, template = ":", scale = ws.textScale, contentAlignment = Alignment.Center)
                AutoSizeText(minutes, Modifier.weight(1f).fillMaxHeight(), base, ws.accent, template = "88", scale = ws.textScale, contentAlignment = Alignment.CenterStart)
                if (amPm != null) {
                    AutoSizeText(amPm, Modifier.weight(0.25f).fillMaxHeight(0.3f), base.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium), ws.muted, template = "PM", scale = ws.textScale)
                }
            }
            else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val h = maxHeight
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    AutoSizeText(
                        "$hours$colon$minutes", Modifier.weight(1f).fillMaxHeight(), base, ws.text,
                        template = if (is24) "88:88" else "18:88", scale = ws.textScale,
                        contentAlignment = align,
                    )
                    // Segundos e AM/PM ficam numa coluna estreita à direita, proporcionais à altura.
                    if (spec.showSeconds || amPm != null) {
                        Column(Modifier.weight(0.2f), verticalArrangement = Arrangement.spacedBy(h * 0.04f)) {
                            if (amPm != null) {
                                AutoSizeText(amPm, Modifier.fillMaxWidth().height(h * 0.16f), base.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium), ws.muted, template = "PM", scale = ws.textScale)
                            }
                            if (spec.showSeconds) {
                                AutoSizeText("%02d".format(now.second), Modifier.fillMaxWidth().height(h * 0.30f), base, ws.accent, template = "88", scale = ws.textScale)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Moldura comum dos relógios: saudação em cima (opcional) e, embaixo, a data e/ou o tempo
 * (ícone e temperatura), seguindo o alinhamento escolhido.
 */
@Composable
private fun ClockFrame(spec: ClockSpec, now: ZonedDateTime, clock: @Composable () -> Unit) {
    val ws = LocalWidgetStyle.current
    val align = spec.alignment.toAlignment()
    val textStyle = TextStyle(fontFamily = ws.fontFamily, textAlign = spec.alignment.toTextAlign())
    val weather = spec.weatherEntityId
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        if (spec.greeting) {
            AutoSizeText(greetingFor(now.hour), Modifier.fillMaxWidth().weight(0.2f), textStyle, ws.muted, contentAlignment = align, maxFontSize = 48.sp, scale = ws.textScale)
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = align) { clock() }
        if (spec.showDate || weather != null) {
            Row(Modifier.fillMaxWidth().weight(0.22f), verticalAlignment = Alignment.CenterVertically) {
                if (spec.showDate) {
                    AutoSizeText(formatDate(now, spec.dateStyle), Modifier.weight(1f).fillMaxHeight(), textStyle, ws.muted, contentAlignment = align, maxFontSize = 64.sp, scale = ws.textScale)
                }
                if (weather != null) {
                    WeatherChip(weather, Modifier.weight(if (spec.showDate) 0.45f else 1f).fillMaxHeight(), ws.text, if (spec.showDate) Alignment.CenterEnd else align)
                }
            }
        }
    }
}

@Composable
private fun SecondsRing(now: ZonedDateTime, accent: Color, track: Color, animated: Boolean, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = size.minDimension * 0.035f
                val inset = stroke / 2
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                val progress = if (animated) (now.second + now.nano / 1e9f) / 60f else now.second / 60f
                drawArc(accent, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            content()
        }
    }
}

@Composable
private fun AnalogClock(spec: ClockSpec, now: ZonedDateTime) {
    val ws = LocalWidgetStyle.current
    ClockFrame(spec, now) {
        run {
            Canvas(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).padding(2.dp)) {
                val minimal = spec.style == ClockStyle.ANALOG_MINIMAL
                drawFace(minimal, ws.text, ws.muted)
                val seconds = now.second + if (spec.animated) now.nano / 1e9f else 0f
                val minutes = now.minute + seconds / 60f
                val hours = (now.hour % 12) + minutes / 60f
                val r = size.minDimension / 2
                hand(hours * 30f, r * 0.50f, r * if (minimal) 0.035f else 0.055f, ws.text)
                hand(minutes * 6f, r * 0.76f, r * if (minimal) 0.025f else 0.038f, ws.text)
                if (spec.showSeconds) hand(seconds * 6f, r * 0.86f, r * 0.014f, ws.accent, tail = r * 0.16f)
                drawCircle(ws.accent, radius = r * 0.045f)
                drawCircle(Color.Black.copy(alpha = 0.5f), radius = r * 0.018f)
            }
        }
    }
}

private fun DrawScope.drawFace(minimal: Boolean, text: Color, muted: Color) {
    val r = size.minDimension / 2
    val c = center
    if (!minimal) drawCircle(text.copy(alpha = 0.10f), radius = r - 1f, style = Stroke(r * 0.012f))
    for (i in 0 until 60) {
        val isHour = i % 5 == 0
        if (minimal && !isHour) continue
        val angle = Math.toRadians(i * 6.0 - 90)
        val (cosA, sinA) = cos(angle).toFloat() to sin(angle).toFloat()
        if (minimal) {
            val pr = r * 0.90f
            drawCircle(if (i % 15 == 0) text else muted, radius = r * if (i % 15 == 0) 0.032f else 0.02f, center = Offset(c.x + cosA * pr, c.y + sinA * pr))
        } else {
            val outer = r * 0.94f
            val inner = r * if (isHour) 0.80f else 0.88f
            drawLine(
                if (isHour) text else muted.copy(alpha = 0.6f),
                Offset(c.x + cosA * inner, c.y + sinA * inner), Offset(c.x + cosA * outer, c.y + sinA * outer),
                strokeWidth = r * if (isHour) 0.024f else 0.010f, cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.hand(degrees: Float, length: Float, width: Float, color: Color, tail: Float = 0f) {
    rotate(degrees) {
        drawLine(color, Offset(center.x, center.y + tail), Offset(center.x, center.y - length), strokeWidth = width, cap = StrokeCap.Round)
    }
}
