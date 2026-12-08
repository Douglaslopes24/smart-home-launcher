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
import br.smarthome.launcher.model.WidgetPart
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
 *
 * Respeita o que o usuário escolheu mostrar (ícone, nome, estado, botões, barra e detalhes) e o
 * ícone trocado por ele. [info] é a linha de detalhes extras (modo completo).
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
    info: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    /** Que escolha do usuário mostra o rodapé: a barra (padrão) ou os botões (cortinas). */
    footerPart: WidgetPart = WidgetPart.BAR,
) {
    val ws = LocalWidgetStyle.current
    val shownIcon = if (ws.shows(WidgetPart.ICON)) ws.iconOverride ?: icon else null
    val shownTrailing = trailing.takeIf { ws.shows(WidgetPart.CONTROLS) }
    val shownFooter = footer.takeIf { ws.shows(footerPart) }
    // Esmaecido (indisponível, sem conexão) sempre explica o motivo, mesmo com textos escondidos.
    val texts = TileText(
        name = name.takeIf { dimmed || ws.shows(WidgetPart.NAME) },
        status = status.takeIf { dimmed || ws.shows(WidgetPart.STATE) },
        info = info?.takeIf { ws.shows(WidgetPart.INFO) && it.isNotBlank() },
    )
    BoxWithConstraints(modifier.fillMaxSize().alpha(if (dimmed) 0.55f else 1f)) {
        val wide = maxWidth >= maxHeight * 2.2f
        if (wide) {
            val bubble = min(maxHeight * (if (shownFooter != null) 0.5f else 0.78f), 64.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (shownIcon != null) {
                        IconBubble(shownIcon, active, bubble, iconTint)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        TileTexts(texts, ws)
                    }
                    if (shownTrailing != null) {
                        Spacer(Modifier.width(8.dp))
                        shownTrailing()
                    }
                }
                if (shownFooter != null) {
                    Spacer(Modifier.height(6.dp))
                    shownFooter()
                }
            }
        } else {
            val bubble = min(min(maxHeight * 0.34f, maxWidth * 0.34f), 56.dp)
            Column(Modifier.fillMaxSize()) {
                if (shownIcon != null || shownTrailing != null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (shownIcon != null) IconBubble(shownIcon, active, bubble, iconTint)
                        Spacer(Modifier.weight(1f))
                        shownTrailing?.invoke()
                    }
                    Spacer(Modifier.weight(0.15f))
                }
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Bottom) {
                    TileTexts(texts, ws)
                }
                if (shownFooter != null) {
                    Spacer(Modifier.height(6.dp))
                    shownFooter()
                }
            }
        }
    }
}

private data class TileText(val name: String?, val status: String?, val info: String?)

@Composable
private fun ColumnScope.TileTexts(t: TileText, ws: ResolvedWidgetStyle) {
    if (t.name != null) {
        AutoSizeText(
            t.name, Modifier.fillMaxWidth().weight(1f),
            TextStyle(fontFamily = ws.fontFamily, fontWeight = FontWeight.SemiBold), ws.text,
            maxFontSize = if (t.status == null) 32.sp else 24.sp, scale = ws.textScale,
            contentAlignment = if (t.status == null && t.info == null) Alignment.CenterStart else Alignment.BottomStart,
        )
    }
    if (t.status != null) {
        AutoSizeText(
            t.status, Modifier.fillMaxWidth().weight(0.85f),
            TextStyle(fontFamily = ws.fontFamily, fontWeight = if (t.name == null) FontWeight.SemiBold else null),
            if (t.name == null) ws.text else ws.muted,
            maxFontSize = if (t.name == null) 32.sp else 19.sp, scale = ws.textScale,
            contentAlignment = if (t.name == null) Alignment.CenterStart else Alignment.TopStart,
        )
    }
    if (t.info != null) {
        AutoSizeText(
            t.info, Modifier.fillMaxWidth().weight(0.6f),
            TextStyle(fontFamily = ws.fontFamily), ws.muted.copy(alpha = 0.8f),
            maxFontSize = 14.sp, scale = ws.textScale, contentAlignment = Alignment.TopStart,
        )
    }
}

/** "Alterado há 5 min" a partir do `last_changed` da entidade; atualiza a cada minuto. */
@Composable
fun changedAgo(entity: EntityState, prefix: String = "Alterado"): String? {
    if (entity.lastChanged <= 0.0) return null
    val now by rememberNow(TickPrecision.MINUTE)
    val minutes = ((now.toEpochSecond() - entity.lastChanged) / 60).toLong()
    return when {
        minutes < 1 -> "$prefix agora"
        minutes < 60 -> "$prefix há $minutes min"
        minutes < 48 * 60 -> "$prefix há ${minutes / 60} h"
        else -> "$prefix há ${minutes / (24 * 60)} dias"
    }
}

/** Ícone a mostrar: o escolhido pelo usuário ou o padrão; null se o usuário escondeu o ícone. */
@Composable
fun shownIcon(default: ImageVector): ImageVector? {
    val ws = LocalWidgetStyle.current
    return if (ws.shows(WidgetPart.ICON)) ws.iconOverride ?: default else null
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
