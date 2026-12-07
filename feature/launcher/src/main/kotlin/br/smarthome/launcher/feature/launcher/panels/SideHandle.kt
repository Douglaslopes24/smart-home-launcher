package br.smarthome.launcher.feature.launcher.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.model.HandleSide
import br.smarthome.launcher.model.HandleStyle
import br.smarthome.launcher.model.SideHandleSettings
import kotlin.math.abs

/**
 * Seta flutuante na borda da tela. Tocar e segurar executam as ações escolhidas; arrastar para
 * dentro abre os atalhos; arrastar ao longo da borda muda a posição (e é salvo ao soltar).
 *
 * A área da seta é excluída dos gestos do sistema, para o "voltar" por gesto da navegação do
 * Android não roubar o arraste (o Android limita essa exclusão a 200 dp por borda).
 */
@Composable
fun SideHandle(
    settings: SideHandleSettings,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onPull: () -> Unit,
    onMove: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val pull by rememberUpdatedState(onPull)
    val move by rememberUpdatedState(onMove)
    val right = settings.side == HandleSide.RIGHT

    // Posição durante o arraste; some quando a posição salva chega.
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(settings.position) { dragPosition = null }
    val position = dragPosition ?: settings.position
    val currentPosition by rememberUpdatedState(position)

    val w = settings.size.widthDp.dp
    val h = settings.size.heightDp.dp
    val touchWidth = maxOf(w, 28.dp) + if (settings.style == HandleStyle.ICON) w else 0.dp

    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val top = (maxHeight * position - h / 2).coerceIn(0.dp, (maxHeight - h).coerceAtLeast(0.dp))
        Box(
            Modifier
                .align(if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                .offset(y = top)
                .size(touchWidth, h)
                .systemGestureExclusion()
                .semantics {
                    contentDescription = "Atalhos"
                    role = Role.Button
                    onClick { tap(); true }
                    onLongClick { longPress(); true }
                }
                .pointerInput(right, heightPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var decided = false
                        val drag = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }.also { decided = true }
                        }
                        when {
                            !decided -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                longPress()
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                            drag == null -> {
                                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                                if (up != null && !up.pressed) tap()
                            }
                            else -> {
                                val dx = drag.position.x - down.position.x
                                val dy = drag.position.y - down.position.y
                                if (abs(dx) > abs(dy)) {
                                    if (if (right) dx < 0 else dx > 0) pull()
                                    horizontalDrag(drag.id) { it.consume() }
                                } else {
                                    var center = currentPosition * heightPx + dy
                                    var last = currentPosition
                                    verticalDrag(drag.id) { change ->
                                        center += change.positionChange().y
                                        last = (center / heightPx).coerceIn(0.08f, 0.92f)
                                        dragPosition = last
                                        change.consume()
                                    }
                                    move(last)
                                }
                            }
                        }
                    }
                },
            contentAlignment = if (right) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft,
        ) {
            HandleVisual(settings, Modifier.alpha(settings.opacity.coerceIn(0.1f, 1f)))
        }
    }
}

/** Só o desenho da seta (também usado na pré-visualização das configurações). */
@Composable
fun HandleVisual(settings: SideHandleSettings, modifier: Modifier = Modifier) {
    val c = LauncherTheme.colors
    val right = settings.side == HandleSide.RIGHT
    val w = settings.size.widthDp.dp
    val h = settings.size.heightDp.dp
    when (settings.style) {
        HandleStyle.TAB -> {
            val shape = if (right) RoundedCornerShape(topStart = w, bottomStart = w) else RoundedCornerShape(topEnd = w, bottomEnd = w)
            Box(
                modifier
                    .size(w, h)
                    .background(c.background.copy(alpha = 0.75f), shape)
                    .border(1.dp, c.cardBorder, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ExpandMore, null, tint = c.text,
                    modifier = Modifier.size(w).rotate(if (right) 90f else -90f),
                )
            }
        }
        HandleStyle.LINE -> Box(
            modifier
                .padding(horizontal = 5.dp)
                .size(w / 4 + 2.dp, h * 0.8f)
                .background(c.text.copy(alpha = 0.85f), CircleShape),
        )
        HandleStyle.ICON -> Box(
            modifier
                .padding(horizontal = 6.dp)
                .size(w * 1.8f)
                .background(c.background.copy(alpha = 0.75f), CircleShape)
                .border(1.dp, c.cardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Widgets, null, tint = c.accent, modifier = Modifier.size(w))
        }
    }
}
