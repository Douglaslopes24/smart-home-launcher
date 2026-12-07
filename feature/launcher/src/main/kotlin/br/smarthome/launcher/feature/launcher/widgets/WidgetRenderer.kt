package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ConnectivitySpec
import br.smarthome.launcher.model.DateSpec
import br.smarthome.launcher.model.Frame
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.TextSpec
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetSpec

/** Conteúdo de um widget conforme o tipo. */
@Composable
fun WidgetBody(spec: WidgetSpec) {
    when (spec) {
        is ClockSpec -> ClockWidget(spec)
        is DateSpec -> DateWidget(spec)
        is ConnectivitySpec -> ConnectivityWidget(spec)
        is TextSpec -> TextWidget(spec)
    }
}

@Composable
fun WidgetView(widget: Widget, modifier: Modifier = Modifier) {
    WidgetContainer(widget.style, modifier) { WidgetBody(widget.spec) }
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
