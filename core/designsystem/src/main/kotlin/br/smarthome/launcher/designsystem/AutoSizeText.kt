package br.smarthome.launcher.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Texto que ocupa o maior tamanho possível dentro do espaço do widget. É isso que permite
 * redimensionar um relógio arrastando a borda, em qualquer tela.
 *
 * [template] fixa a medida (ex.: "88:88") para o tamanho não "pular" a cada segundo.
 */
@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle,
    color: Color = Color.Unspecified,
    template: String? = null,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    maxFontSize: TextUnit = 480.sp,
    minFontSize: TextUnit = 6.sp,
    scale: Float = 1f,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    BoxWithConstraints(modifier, contentAlignment = contentAlignment) {
        val measurer = rememberTextMeasurer(cacheSize = 4)
        val density = LocalDensity.current
        val sample = template ?: text
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val fontSize = remember(sample, maxW, maxH, style, maxLines) {
            if (maxW <= 0 || maxH <= 0 || maxW == Constraints.Infinity) return@remember minFontSize
            var lo = minFontSize.value
            var hi = maxFontSize.value
            repeat(10) {
                val mid = (lo + hi) / 2f
                val result = measurer.measure(
                    text = sample,
                    style = style.copy(fontSize = mid.sp),
                    maxLines = maxLines,
                    softWrap = maxLines > 1,
                    constraints = if (maxLines > 1) Constraints(maxWidth = maxW) else Constraints(),
                    density = density,
                )
                val fits = result.size.width <= maxW && result.size.height <= maxH && !result.hasVisualOverflow
                if (fits) lo = mid else hi = mid
            }
            lo.sp
        }
        Text(
            text = text,
            style = style.copy(fontSize = fontSize * scale.coerceIn(0.2f, 1f)),
            color = color,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = TextOverflow.Clip,
            textAlign = textAlign,
        )
    }
}
