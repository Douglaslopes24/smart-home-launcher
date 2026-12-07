package br.smarthome.launcher.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Controle deslizante com trilho em gradiente (brilho, temperatura de cor, matiz…).
 * Só responde a arraste horizontal ou toque — rolar a tela por cima dele não muda o valor.
 */
@Composable
fun GradientSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    track: Brush,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    thumbColor: Color = Color.White,
) {
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics {
                this.contentDescription = contentDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                if (enabled) setProgress { target -> change(target.coerceIn(valueRange)); finish(); true }
            }
            .then(
                if (!enabled) Modifier else Modifier.pointerInput(valueRange) {
                    fun valueAt(x: Float) = valueRange.start + (x / size.width).coerceIn(0f, 1f) * span
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (slop != null) {
                            change(valueAt(slop.position.x))
                            horizontalDrag(slop.id) { c ->
                                change(valueAt(c.position.x))
                                c.consume()
                            }
                            finish()
                        } else {
                            // Toque simples (sem rolagem): vai direto ao ponto tocado.
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && !up.pressed && !up.isConsumed) {
                                change(valueAt(down.position.x))
                                finish()
                            }
                        }
                    }
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 30.dp
        Box(
            Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(track)
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
        )
        Box(
            Modifier
                .offset(x = (maxWidth - thumb) * fraction)
                .size(thumb)
                .shadow(4.dp, CircleShape)
                .background(thumbColor, CircleShape)
                .border(2.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
        )
    }
}

/**
 * Título + valor + [GradientSlider]. Mostra o valor ao vivo enquanto arrasta e só chama
 * [onCommit] ao soltar — um comando por gesto, não um por pixel.
 */
@Composable
fun LiveGradientSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    track: Brush,
    label: (Float) -> String,
    onCommit: (Float) -> Unit,
    enabled: Boolean = true,
) {
    val c = LauncherTheme.colors
    // Arrastando, ou esperando o aparelho confirmar: mostra o valor escolhido, não o antigo.
    var holding by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(value) }
    var confirmTimeout by remember { mutableStateOf(0) }
    LaunchedEffect(value) { holding = false }
    LaunchedEffect(confirmTimeout) {
        if (confirmTimeout > 0) {
            delay(5_000)
            holding = false
        }
    }
    val shown = if (holding) local else value
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
            Text(label(shown), style = MaterialTheme.typography.labelLarge, color = c.accent)
        }
        GradientSlider(
            value = shown,
            onValueChange = { holding = true; local = it },
            onValueChangeFinished = { onCommit(local); confirmTimeout++ },
            valueRange = valueRange,
            track = track,
            contentDescription = title,
            enabled = enabled,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
