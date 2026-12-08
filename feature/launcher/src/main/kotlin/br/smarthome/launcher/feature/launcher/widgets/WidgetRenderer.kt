package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import br.smarthome.launcher.feature.launcher.camera.CameraWidget
import br.smarthome.launcher.model.ActionSpec
import br.smarthome.launcher.model.AlarmSpec
import br.smarthome.launcher.model.AppsSpec
import br.smarthome.launcher.model.CameraSpec
import br.smarthome.launcher.model.ClimateSpec
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ConnectivitySpec
import br.smarthome.launcher.model.CoverSpec
import br.smarthome.launcher.model.DateSpec
import br.smarthome.launcher.model.Frame
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.MediaSpec
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.StackSpec
import br.smarthome.launcher.model.TextSpec
import br.smarthome.launcher.model.ToggleSpec
import br.smarthome.launcher.model.WeatherSpec
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle

/** Conteúdo de um widget conforme o tipo. */
@Composable
fun WidgetBody(spec: WidgetSpec) {
    when (spec) {
        is ClockSpec -> ClockWidget(spec)
        is StackSpec -> StackWidget(spec)
        is AppsSpec -> AppsWidget(spec)
        is DateSpec -> DateWidget(spec)
        is ConnectivitySpec -> ConnectivityWidget(spec)
        is TextSpec -> TextWidget(spec)
        is SensorSpec -> SensorWidget(spec)
        is WeatherSpec -> WeatherWidget(spec)
        is LightSpec -> LightWidget(spec)
        is ClimateSpec -> ClimateWidget(spec)
        is ToggleSpec -> ToggleWidget(spec)
        is ActionSpec -> ActionWidget(spec)
        is CoverSpec -> CoverWidget(spec)
        is MediaSpec -> MediaWidget(spec)
        is AlarmSpec -> AlarmWidget(spec)
        is CameraSpec -> CameraWidget(spec)
    }
}

@Composable
fun WidgetView(widget: Widget, modifier: Modifier = Modifier) = SpecView(widget.spec, widget.style, modifier)

/** Um widget fora de uma página (ex.: no painel de atalhos), com o cartão inteiro tocável. */
@Composable
fun SpecView(spec: WidgetSpec, style: WidgetStyle, modifier: Modifier = Modifier) {
    val tapTarget = remember { WidgetTapTarget() }
    CompositionLocalProvider(LocalTapTarget provides tapTarget) {
        WidgetContainer(style, modifier.tapTarget(tapTarget)) { WidgetBody(spec) }
    }
}

/** Cartão no estilo dos widgets com conteúdo livre e toque no cartão inteiro. */
@Composable
fun TapCard(style: WidgetStyle, onTap: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tapTarget = remember { WidgetTapTarget() }
    CompositionLocalProvider(LocalTapTarget provides tapTarget) {
        WidgetTap(onTap)
        WidgetContainer(style, modifier.tapTarget(tapTarget)) { content() }
    }
}

fun Frame.toDpRect(canvasW: Dp, canvasH: Dp): Pair<DpOffset, DpSize> =
    DpOffset(canvasW * x, canvasH * y) to DpSize(canvasW * w, canvasH * h)

fun orientationOf(width: Dp, height: Dp): ScreenOrientation =
    if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT

/** Desenha os widgets visíveis de uma página na posição salva para a orientação atual. */
@Composable
fun PageCanvas(page: Page, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val orientation = orientationOf(maxWidth, maxHeight)
        page.widgets.forEach { widget ->
            if (widget.hidden) return@forEach
            key(widget.id) {
                val (offset, size) = widget.frame(orientation).toDpRect(maxWidth, maxHeight)
                Box(Modifier.offset(offset.x, offset.y).size(size)) {
                    WidgetView(widget, Modifier.fillMaxSize())
                }
            }
        }
    }
}
