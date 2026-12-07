package br.smarthome.launcher.feature.launcher.alerts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherColors
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.model.ActiveAlert
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertAction
import br.smarthome.launcher.model.AlertAnimation
import br.smarthome.launcher.model.AlertPosition
import br.smarthome.launcher.model.AlertPriority
import br.smarthome.launcher.model.AlertSettings
import br.smarthome.launcher.model.AlertStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** O que a camada de alertas pede à tela. */
interface AlertOverlayActions {
    fun dismiss(alert: Alert)

    /** Executa o botão; a falha volta para ser mostrada no próprio alerta. */
    suspend fun run(alert: Alert, action: AlertAction): Result<Unit>

    /** "light.sala", "camera.x", "page:2", "panel:quick"… */
    fun open(target: String)

    suspend fun loadImage(pathOrUrl: String): ImageBitmap?
}

/** Cor do alerta: a enviada pelo HA ou a da prioridade. */
fun alertColor(alert: Alert, c: LauncherColors): Color = alert.color?.let { Color(it) } ?: when (alert.priority) {
    AlertPriority.LOW -> c.textMuted
    AlertPriority.NORMAL -> c.accent
    AlertPriority.HIGH -> c.warning
    AlertPriority.CRITICAL -> c.danger
}

/** Ícone a partir do nome mandado pelo HA ("mdi:motion-sensor", "porta"…). */
fun alertIcon(alert: Alert): ImageVector {
    val name = alert.icon?.lowercase().orEmpty()
    fun has(vararg keys: String) = keys.any { it in name }
    return when {
        has("motion", "movimento", "run", "walk") -> Icons.AutoMirrored.Filled.DirectionsRun
        has("doorbell", "campainha", "bell") -> Icons.Filled.NotificationsActive
        has("garage", "garagem") -> Icons.Filled.Garage
        has("door", "porta") -> Icons.Filled.MeetingRoom
        has("smoke", "fire", "fumaca", "fogo") -> Icons.Filled.Whatshot
        has("thermo", "temperat") -> Icons.Filled.Thermostat
        has("water", "leak", "agua", "vazamento") -> Icons.Filled.WaterDrop
        has("lock", "fechadura", "trava") -> Icons.Filled.Lock
        has("shield", "alarm", "security", "seguranca") -> Icons.Filled.Shield
        has("cam", "cctv") -> Icons.Filled.Videocam
        has("light", "lamp", "luz") -> Icons.Filled.Lightbulb
        has("info") -> Icons.Filled.Info
        has("alert", "warn", "aviso") -> Icons.Filled.Warning
        alert.priority == AlertPriority.CRITICAL -> Icons.Filled.Warning
        else -> Icons.Filled.NotificationsActive
    }
}

/**
 * Alertas por cima de tudo: o mais importante aparece (faixa, cartão ou tela cheia, conforme o
 * alerta e as preferências); os demais esperam a vez — o número aparece no canto.
 */
@Composable
fun AlertOverlay(alerts: List<ActiveAlert>, settings: AlertSettings, actions: AlertOverlayActions) {
    val top = alerts.firstOrNull()
    if (LocalInspectionMode.current) {
        // Capturas e pré-visualizações: o estado final, sem a animação de entrada.
        top?.let { ShowAlert(it, alerts.size - 1, settings, actions) }
        return
    }
    AnimatedContent(
        targetState = top,
        contentKey = { it?.alert?.id },
        transitionSpec = {
            val animation = targetState?.alert?.animation ?: initialState?.alert?.animation ?: settings.animation
            when (animation) {
                AlertAnimation.SLIDE -> (slideInVertically { if (settings.position == AlertPosition.BOTTOM) it else -it } + fadeIn()) togetherWith
                    (slideOutVertically { if (settings.position == AlertPosition.BOTTOM) it else -it } + fadeOut())
                AlertAnimation.FADE, AlertAnimation.PULSE -> fadeIn() togetherWith fadeOut()
                AlertAnimation.SCALE -> (scaleIn(initialScale = 0.85f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.9f) + fadeOut())
            }
        },
        label = "alerta",
    ) { active ->
        if (active == null) {
            Box(Modifier)
            return@AnimatedContent
        }
        ShowAlert(active, alerts.size - 1, settings, actions)
    }
}

@Composable
private fun ShowAlert(active: ActiveAlert, waiting: Int, settings: AlertSettings, actions: AlertOverlayActions) {
    when (settings.styleFor(active.alert)) {
        AlertStyle.FULLSCREEN -> FullScreenAlert(active, waiting, settings, actions)
        AlertStyle.CARD -> PositionedAlert(settings.position) { CardAlert(active, waiting, settings, actions) }
        AlertStyle.BANNER -> PositionedAlert(settings.position) { BannerAlert(active, waiting, settings, actions) }
    }
}

@Composable
private fun PositionedAlert(position: AlertPosition, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),
        contentAlignment = when (position) {
            AlertPosition.TOP -> Alignment.TopCenter
            AlertPosition.CENTER -> Alignment.Center
            AlertPosition.BOTTOM -> Alignment.BottomCenter
        },
    ) { content() }
}

/** Escala que "pulsa" (animação PULSE); 1 nas outras. */
@Composable
private fun pulse(alert: Alert, settings: AlertSettings): Float {
    if ((alert.animation ?: settings.animation) != AlertAnimation.PULSE || LocalInspectionMode.current) return 1f
    val transition = rememberInfiniteTransition(label = "pulso")
    val scale by transition.animateFloat(1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulso")
    return scale
}

@Composable
private fun AlertIcon(alert: Alert, settings: AlertSettings, size: androidx.compose.ui.unit.Dp) {
    val color = alertColor(alert, LauncherTheme.colors)
    val scale = pulse(alert, settings)
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.background(color.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(alertIcon(alert), null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

/** Barra que encolhe até o alerta sair sozinho. */
@Composable
private fun TimeBar(active: ActiveAlert, color: Color) {
    val expires = active.expiresAt ?: return
    val total = (expires - active.alert.receivedAt).coerceAtLeast(1)
    val progress = remember(active.alert.id) {
        Animatable(((expires - System.currentTimeMillis()).toFloat() / total).coerceIn(0f, 1f))
    }
    if (!LocalInspectionMode.current) {
        LaunchedEffect(active.alert.id) {
            val remaining = (expires - System.currentTimeMillis()).coerceAtLeast(0).toInt()
            progress.animateTo(0f, tween(remaining, easing = LinearEasing))
        }
    }
    Box(Modifier.fillMaxWidth().height(3.dp).background(color.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(progress.value).height(3.dp).background(color))
    }
}

@Composable
private fun Waiting(count: Int) {
    if (count <= 0) return
    val c = LauncherTheme.colors
    Text(
        "+$count",
        style = MaterialTheme.typography.labelMedium, color = c.text,
        modifier = Modifier.background(c.text.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun BannerAlert(active: ActiveAlert, waiting: Int, settings: AlertSettings, actions: AlertOverlayActions) {
    val alert = active.alert
    val c = LauncherTheme.colors
    val color = alertColor(alert, c)
    GlassSurface(
        Modifier.widthIn(max = 760.dp).fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        backgroundAlpha = 1f, // opaco: o alerta precisa ser lido sem nada vazando por trás
        highlight = color,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column {
            Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AlertIcon(alert, settings, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (alert.title.isNotBlank()) Text(alert.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (alert.message.isNotBlank()) Text(alert.message, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Waiting(waiting)
                IconCircleButton(Icons.Filled.Close, "Fechar alerta", { actions.dismiss(alert) }, size = 36.dp)
            }
            ActionButtons(alert, actions, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp), compact = true)
            TimeBar(active, color)
        }
    }
}

@Composable
private fun CardAlert(active: ActiveAlert, waiting: Int, settings: AlertSettings, actions: AlertOverlayActions) {
    val alert = active.alert
    val c = LauncherTheme.colors
    val color = alertColor(alert, c)
    GlassSurface(
        Modifier.widthIn(max = 540.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        backgroundAlpha = 1f,
        highlight = color,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 18.dp, end = 10.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                AlertIcon(alert, settings, 48.dp)
                Spacer(Modifier.width(14.dp))
                Text(
                    alert.title.ifBlank { "Home Assistant" }, style = MaterialTheme.typography.titleLarge, color = c.text,
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Waiting(waiting)
                IconCircleButton(Icons.Filled.Close, "Fechar alerta", { actions.dismiss(alert) }, size = 40.dp)
            }
            if (alert.message.isNotBlank()) {
                Text(alert.message, style = MaterialTheme.typography.bodyLarge, color = c.textMuted, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp))
            }
            AlertMedia(alert, actions, Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp))
            ActionButtons(alert, actions, Modifier.padding(18.dp), compact = false)
            TimeBar(active, color)
        }
    }
}

@Composable
private fun FullScreenAlert(active: ActiveAlert, waiting: Int, settings: AlertSettings, actions: AlertOverlayActions) {
    val alert = active.alert
    val c = LauncherTheme.colors
    val color = alertColor(alert, c)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .background(color.copy(alpha = 0.12f))
            // Toques no fundo não passam para a tela inicial.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        val wide = maxWidth > maxHeight
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(alert.priority.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = color, modifier = Modifier.weight(1f))
                Waiting(waiting)
            }
            AlertIcon(alert, settings, if (wide) 96.dp else 112.dp)
            Text(
                alert.title.ifBlank { "Home Assistant" }, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.text, textAlign = TextAlign.Center,
            )
            if (alert.message.isNotBlank()) {
                Text(alert.message, style = MaterialTheme.typography.titleMedium, color = c.textMuted, textAlign = TextAlign.Center)
            }
            AlertMedia(alert, actions, Modifier.widthIn(max = 720.dp).fillMaxWidth())
            ActionButtons(alert, actions, Modifier.widthIn(max = 720.dp), compact = false, center = true)
            PillButton("Fechar", onClick = { actions.dismiss(alert) }, icon = Icons.Filled.Close, style = PillStyle.OUTLINE)
            Box(Modifier.widthIn(max = 720.dp).clip(CircleShape)) { TimeBar(active, color) }
        }
    }
}

/** Imagem enviada e/ou câmera (atualizada a cada 2 s enquanto o alerta está na tela). */
@Composable
private fun AlertMedia(alert: Alert, actions: AlertOverlayActions, modifier: Modifier) {
    val camera = alert.camera ?: alert.open?.takeIf { it.startsWith("camera.") }
    val inspection = LocalInspectionMode.current
    val picture by produceState<ImageBitmap?>(null, alert.image) {
        if (!inspection) value = alert.image?.let { actions.loadImage(it) }
    }
    val cameraFrame by produceState<ImageBitmap?>(null, camera) {
        if (camera == null || inspection) return@produceState
        while (true) {
            actions.loadImage("/api/camera_proxy/$camera")?.let { value = it }
            delay(2_000)
        }
    }
    val shown = cameraFrame ?: picture
    val c = LauncherTheme.colors
    if (shown == null && camera == null && alert.image == null) return
    Box(
        modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(c.text.copy(alpha = 0.06f))
            .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (shown != null) {
            Image(shown, alert.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(if (camera != null) "Carregando câmera…" else "Carregando imagem…", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        if (camera != null) {
            Text(
                "Câmera · atualiza a cada 2 s", style = MaterialTheme.typography.labelSmall, color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun ActionButtons(alert: Alert, actions: AlertOverlayActions, modifier: Modifier, compact: Boolean, center: Boolean = false) {
    if (alert.actions.isEmpty()) return
    val c = LauncherTheme.colors
    val scope = rememberCoroutineScope()
    var running by remember(alert.id) { mutableStateOf<Int?>(null) }
    var error by remember(alert.id) { mutableStateOf<String?>(null) }
    Column(modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
        ) {
            alert.actions.forEachIndexed { index, action ->
                PillButton(
                    if (running == index) "…" else action.title,
                    onClick = {
                        if (running != null) return@PillButton
                        running = index
                        error = null
                        scope.launch {
                            actions.run(alert, action)
                                .onSuccess { action.open?.let(actions::open) }
                                .onFailure { error = "Não foi possível: ${it.message ?: "erro no Home Assistant"}" }
                            running = null
                        }
                    },
                    style = if (index == 0) PillStyle.FILLED else PillStyle.TONAL,
                    modifier = if (compact) Modifier else Modifier.weight(1f, fill = false),
                )
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(top = 6.dp)) }
    }
}
