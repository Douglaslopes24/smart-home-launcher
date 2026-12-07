package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.EntityWidgetSpec
import kotlinx.coroutines.flow.onStart

// ------------------------------------------------------------------ toque no cartão inteiro

/**
 * Alvo de toque do cartão. O conteúdo do widget registra o que fazer ao tocar/segurar e o
 * contêiner (o cartão inteiro, com margem) recebe o gesto — assim a área útil é o cartão todo.
 * As ações ficam em campos comuns (lidos no momento do toque); só a existência delas é estado.
 */
@Stable
class WidgetTapTarget {
    internal var onTap: (() -> Unit)? = null
    internal var onLongPress: (() -> Unit)? = null
    internal var tappable by mutableStateOf(false)
    internal var longPressable by mutableStateOf(false)
}

val LocalTapTarget = staticCompositionLocalOf<WidgetTapTarget?> { null }

/** Registra as ações do cartão. Chamado pelo conteúdo do widget. */
@Composable
fun WidgetTap(onTap: (() -> Unit)?, onLongPress: (() -> Unit)? = null) {
    val target = LocalTapTarget.current ?: return
    SideEffect {
        target.onTap = onTap
        target.onLongPress = onLongPress
        target.tappable = onTap != null
        target.longPressable = onLongPress != null
    }
}

/** Gesto + leve "afundar" ao pressionar, aplicado ao cartão. */
@Composable
fun Modifier.tapTarget(target: WidgetTapTarget): Modifier {
    if (!target.tappable && !target.longPressable) return this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, label = "press")
    val haptic = LocalHapticFeedback.current
    val longPressable = target.longPressable
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .semantics {
            role = Role.Button
            onClick { target.onTap?.invoke(); target.onTap != null }
            if (longPressable) onLongClick { target.onLongPress?.invoke(); true }
        }
        .pointerInput(target, longPressable) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { target.onTap?.invoke() },
                onLongPress = if (longPressable) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        target.onLongPress?.invoke()
                    }
                } else null,
            )
        }
}

// ------------------------------------------------------------------ entidade

/** Estado atual da entidade, já preenchido no primeiro quadro (sem "piscar" de carregando). */
@Composable
fun rememberEntity(entityId: String): EntityState? {
    val env = LocalWidgetEnvironment.current
    val flow = remember(env, entityId) { env.entity(entityId).onStart { emit(env.entities.value[entityId]) } }
    val state by flow.collectAsStateWithLifecycle(env.entities.value[entityId])
    return state
}

/** Mostra o widget com a entidade ou, se ela não estiver disponível, explica por quê. */
@Composable
fun EntityGate(spec: EntityWidgetSpec, content: @Composable (EntityState) -> Unit) {
    val entity = rememberEntity(spec.entityId)
    if (entity == null) EntityPlaceholder(spec) else content(entity)
}

@Composable
private fun EntityPlaceholder(spec: EntityWidgetSpec) {
    val env = LocalWidgetEnvironment.current
    val ha by env.haState.collectAsStateWithLifecycle()
    val domain = spec.entityId.substringBefore('.')
    val name = spec.title ?: spec.entityId
    val (status, action) = when (ha) {
        HaConnectionState.NotConfigured -> "Configure o Home Assistant" to env::openHomeAssistantSettings
        is HaConnectionState.AuthFailed -> "Acesso negado pelo Home Assistant" to env::openHomeAssistantSettings
        is HaConnectionState.Connected -> "Entidade não encontrada" to null
        is HaConnectionState.Connecting -> "Conectando…" to null
        is HaConnectionState.Disconnected -> "Sem conexão · toque para tentar" to env::reconnectHomeAssistant
    }
    WidgetTap(onTap = action?.let { a -> { a() } })
    DeviceTile(
        icon = EntityIcons.forEntity(domain),
        name = name,
        status = status,
        active = false,
        dimmed = true,
    )
}

// ------------------------------------------------------------------ layout padrão

/**
 * Cartão padrão de dispositivo. Adapta-se ao formato do widget: largo vira linha
 * (ícone · textos · controle); alto/quadrado vira coluna (ícone e controle em cima, textos embaixo).
 */
@Composable
fun DeviceTile(
    icon: ImageVector,
    name: String,
    status: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    iconTint: Color? = null,
    dimmed: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val ws = LocalWidgetStyle.current
    BoxWithConstraints(modifier.fillMaxSize().alpha(if (dimmed) 0.55f else 1f)) {
        val wide = maxWidth >= maxHeight * 2.2f
        if (wide) {
            val bubble = min(maxHeight * (if (footer != null) 0.5f else 0.78f), 64.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon, active, bubble, iconTint)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        TileTexts(name, status, ws)
                    }
                    if (trailing != null) {
                        Spacer(Modifier.width(8.dp))
                        trailing()
                    }
                }
                if (footer != null) {
                    Spacer(Modifier.height(6.dp))
                    footer()
                }
            }
        } else {
            val bubble = min(min(maxHeight * 0.34f, maxWidth * 0.34f), 56.dp)
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon, active, bubble, iconTint)
                    Spacer(Modifier.weight(1f))
                    trailing?.invoke()
                }
                Spacer(Modifier.weight(0.15f))
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Bottom) {
                    TileTexts(name, status, ws)
                }
                if (footer != null) {
                    Spacer(Modifier.height(6.dp))
                    footer()
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.TileTexts(name: String, status: String, ws: ResolvedWidgetStyle) {
    AutoSizeText(
        name, Modifier.fillMaxWidth().weight(1f),
        TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), ws.text,
        maxFontSize = 24.sp, scale = ws.textScale, contentAlignment = Alignment.BottomStart,
    )
    AutoSizeText(
        status, Modifier.fillMaxWidth().weight(0.85f),
        TextStyle(fontFamily = ws.fontFamily), ws.muted,
        maxFontSize = 19.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart,
    )
}

@Composable
fun IconBubble(icon: ImageVector, active: Boolean, size: Dp, tint: Color? = null) {
    val ws = LocalWidgetStyle.current
    val color = tint ?: ws.accent
    Box(
        Modifier
            .size(size)
            .background(if (active) color.copy(alpha = 0.22f) else ws.text.copy(alpha = 0.08f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) color else ws.text.copy(alpha = 0.8f), modifier = Modifier.size(size * 0.54f))
    }
}

/** Barra fina de progresso (brilho, posição), no rodapé do cartão. */
@Composable
fun ProgressLine(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val ws = LocalWidgetStyle.current
    Box(modifier.fillMaxWidth().height(5.dp).background(ws.text.copy(alpha = 0.1f), CircleShape)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(5.dp).background(color, CircleShape))
    }
}
