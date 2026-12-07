package br.smarthome.launcher.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

/**
 * Fonte do "vidro": quem desenha o papel de parede publica aqui uma versão desfocada dele,
 * e cada cartão desenha o recorte que fica exatamente atrás de si. É o que dá o efeito de
 * glassmorphism real sem depender de blur em tempo de execução (funciona do Android 8 em diante).
 */
@Stable
interface Backdrop {
    /** [origin] é a posição do cartão relativa à raiz, em pixels. */
    fun DrawScope.drawBehindCard(origin: Offset)
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    backgroundAlpha: Float? = null,
    showBackground: Boolean = true,
    highlight: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val resolvedShape = shape ?: RoundedCornerShape(colors.cornerRadius)
    val alpha = backgroundAlpha ?: colors.cardAlpha
    val backdrop = LocalBackdrop.current
    var origin by remember { mutableStateOf(Offset.Zero) }

    val surface = if (!showBackground) modifier else {
        val borderBrush = if (highlight != null) {
            Brush.linearGradient(listOf(highlight.copy(alpha = 0.75f), highlight.copy(alpha = 0.18f)))
        } else {
            Brush.linearGradient(listOf(colors.cardBorder.copy(alpha = colors.cardBorder.alpha * 1.8f), colors.cardBorder.copy(alpha = colors.cardBorder.alpha * 0.3f)))
        }
        modifier
            .then(if (backdrop != null) Modifier.onGloballyPositioned { origin = it.positionInRoot() } else Modifier)
            .clip(resolvedShape)
            .drawBehind {
                if (backdrop != null && alpha < 1f) with(backdrop) { drawBehindCard(origin) }
                drawRect(colors.card.copy(alpha = alpha))
                drawRect(
                    Brush.verticalGradient(
                        0f to colors.cardHighlight,
                        0.55f to Color.Transparent,
                        endY = size.height,
                    ),
                )
                if (highlight != null) drawRect(highlight.copy(alpha = 0.14f))
            }
            .border(1.dp, borderBrush, resolvedShape)
    }
    Box(surface.padding(contentPadding), contentAlignment = contentAlignment, content = content)
}
