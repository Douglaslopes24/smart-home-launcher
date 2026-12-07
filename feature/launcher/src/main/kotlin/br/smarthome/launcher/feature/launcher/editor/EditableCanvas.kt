package br.smarthome.launcher.feature.launcher.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.feature.launcher.widgets.WidgetView
import br.smarthome.launcher.feature.launcher.widgets.orientationOf
import br.smarthome.launcher.feature.launcher.widgets.toDpRect
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.Frame
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ResizeHandle
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.SnapResult
import br.smarthome.launcher.model.SnapSettings
import br.smarthome.launcher.model.Snapping
import br.smarthome.launcher.model.WidgetCatalog

/** Distância a partir da qual um widget "gruda" numa guia ou na grade. */
private val SNAP_DISTANCE = 10.dp
private val HANDLE_TOUCH = 44.dp

private data class DragPreview(val widgetId: String, val result: SnapResult)

/**
 * Página em modo de edição. Os widgets são desenhados como na tela real (pré-visualização
 * fiel), mas não recebem toques: tocar seleciona, arrastar move, as alças redimensionam e
 * dois toques abrem a configuração. Durante o gesto a posição vive só aqui; ao soltar,
 * ela é confirmada com [onCommitFrame] (um passo de desfazer por gesto).
 */
@Composable
internal fun EditableCanvas(
    page: Page,
    selectedId: String?,
    prefs: EditorPrefs,
    onSelect: (String?) -> Unit,
    onCommitFrame: (widgetId: String, orientation: ScreenOrientation, frame: Frame) -> Unit,
    onOpenConfig: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val c = LauncherTheme.colors
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val orientation = orientationOf(maxWidth, maxHeight)
        val snap = remember(prefs, widthPx, heightPx, density) {
            val distance = with(density) { SNAP_DISTANCE.toPx() }
            SnapSettings(
                gridColumns = if (prefs.gridEnabled) prefs.gridColumns else 0,
                gridRows = if (prefs.gridEnabled) SnapSettings.rowsFor(prefs.gridColumns, widthPx, heightPx) else 0,
                guides = prefs.snapToGuides,
                thresholdX = if (widthPx > 0f) distance / widthPx else 0f,
                thresholdY = if (heightPx > 0f) distance / heightPx else 0f,
            )
        }
        var drag by remember { mutableStateOf<DragPreview?>(null) }
        val select by rememberUpdatedState(onSelect)
        val commit by rememberUpdatedState(onCommitFrame)
        val openConfig by rememberUpdatedState(onOpenConfig)

        fun frameOf(widgetId: String, saved: Frame): Frame =
            drag?.takeIf { it.widgetId == widgetId }?.result?.frame ?: saved

        // Fundo: grade (se ligada) e toque para desmarcar.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { select(null) } }
                .drawBehind {
                    if (snap.gridColumns > 0 && snap.gridRows > 0) {
                        val dot = 1.6.dp.toPx()
                        val color = c.text.copy(alpha = 0.28f)
                        for (i in 0..snap.gridColumns) for (j in 0..snap.gridRows) {
                            drawCircle(color, dot, Offset(size.width * i / snap.gridColumns, size.height * j / snap.gridRows))
                        }
                    }
                },
        )

        if (page.widgets.isEmpty()) {
            Text(
                "Página vazia\nToque em “Widget” para adicionar",
                style = MaterialTheme.typography.titleMedium,
                color = c.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
        }

        page.widgets.forEach { widget ->
            key(widget.id) {
                val saved = widget.frame(orientation)
                val currentSaved by rememberUpdatedState(saved)
                val others by rememberUpdatedState(page.widgets.filter { it.id != widget.id && !it.hidden }.map { it.frame(orientation) })
                val selected = widget.id == selectedId
                val (offset, size) = frameOf(widget.id, saved).toDpRect(maxWidth, maxHeight)
                val label = WidgetCatalog.kindOf(widget.spec).label

                Box(Modifier.offset(offset.x, offset.y).size(size)) {
                    WidgetView(widget, Modifier.fillMaxSize().alpha(if (widget.hidden) 0.35f else 1f))
                    if (widget.hidden) {
                        Box(
                            Modifier.align(Alignment.TopStart).padding(6.dp).size(26.dp)
                                .background(c.background.copy(alpha = 0.8f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.VisibilityOff, "Oculto", tint = c.text, modifier = Modifier.size(16.dp)) }
                    }
                    // Camada de gestos: o conteúdo do widget não recebe toques durante a edição.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = if (selected) "$label selecionado" else label }
                            .outline(
                                selected, c.accent, c.text.copy(alpha = 0.35f),
                                // Acompanha o arredondamento do cartão; sem fundo, um canto discreto.
                                radius = if (widget.style.showBackground) (widget.style.cornerRadiusDp?.dp ?: c.cornerRadius) else 10.dp,
                            )
                            .pointerInput(widget.id) {
                                detectTapGestures(
                                    onTap = { select(widget.id) },
                                    onDoubleTap = { select(widget.id); openConfig(widget.id) },
                                )
                            }
                            .pointerInput(widget.id, snap, orientation, widthPx, heightPx) {
                                var start = saved
                                var total = Offset.Zero
                                detectDragGestures(
                                    onDragStart = {
                                        select(widget.id)
                                        start = currentSaved
                                        total = Offset.Zero
                                    },
                                    onDragEnd = {
                                        drag?.takeIf { it.widgetId == widget.id }?.let { commit(widget.id, orientation, it.result.frame) }
                                        drag = null
                                    },
                                    onDragCancel = { drag = null },
                                ) { change, amount ->
                                    change.consume()
                                    total += amount
                                    val moved = start.copy(x = start.x + total.x / widthPx, y = start.y + total.y / heightPx)
                                    drag = DragPreview(widget.id, Snapping.move(moved, others, snap))
                                }
                            },
                    )
                }
            }
        }

        // Alças por cima de todos os widgets, para nunca ficarem escondidas.
        page.widgets.firstOrNull { it.id == selectedId }?.let { widget ->
            key("handles", widget.id) {
                val saved = widget.frame(orientation)
                val currentSaved by rememberUpdatedState(saved)
                val others by rememberUpdatedState(page.widgets.filter { it.id != widget.id && !it.hidden }.map { it.frame(orientation) })
                val frame = frameOf(widget.id, saved)
                ResizeHandle.entries.forEach { handle ->
                    val px = frame.x + frame.w * handle.fx()
                    val py = frame.y + frame.h * handle.fy()
                    Box(
                        Modifier
                            .offset(maxWidth * px - HANDLE_TOUCH / 2, maxHeight * py - HANDLE_TOUCH / 2)
                            .size(HANDLE_TOUCH)
                            .semantics { contentDescription = "Redimensionar" }
                            .pointerInput(widget.id, handle, snap, orientation, widthPx, heightPx) {
                                var start = saved
                                var total = Offset.Zero
                                detectDragGestures(
                                    onDragStart = { start = currentSaved; total = Offset.Zero },
                                    onDragEnd = {
                                        drag?.takeIf { it.widgetId == widget.id }?.let { commit(widget.id, orientation, it.result.frame) }
                                        drag = null
                                    },
                                    onDragCancel = { drag = null },
                                ) { change, amount ->
                                    change.consume()
                                    total += amount
                                    val r = Snapping.resize(start, handle, total.x / widthPx, total.y / heightPx, others, snap)
                                    drag = DragPreview(widget.id, r)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val corner = handle.left != handle.right && handle.top != handle.bottom
                        Box(
                            Modifier
                                .size(if (corner) 16.dp else 12.dp)
                                .background(c.accent, CircleShape)
                                .border(2.dp, c.background, CircleShape),
                        )
                    }
                }
            }
        }

        // Linhas de alinhamento do gesto em andamento.
        drag?.result?.let { r ->
            if (r.guidesX.isNotEmpty() || r.guidesY.isNotEmpty()) {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val stroke = 1.dp.toPx()
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                        r.guidesX.forEach { gx ->
                            val x = (gx * size.width).coerceIn(stroke, size.width - stroke)
                            drawLine(c.accent, Offset(x, 0f), Offset(x, size.height), stroke, pathEffect = dash)
                        }
                        r.guidesY.forEach { gy ->
                            val y = (gy * size.height).coerceIn(stroke, size.height - stroke)
                            drawLine(c.accent, Offset(0f, y), Offset(size.width, y), stroke, pathEffect = dash)
                        }
                    },
                )
            }
        }
    }
}

/** Posição relativa da alça no retângulo (0 = esquerda/topo, 0.5 = meio, 1 = direita/base). */
private fun ResizeHandle.fx(): Float = if (left) 0f else if (right) 1f else 0.5f
private fun ResizeHandle.fy(): Float = if (top) 0f else if (bottom) 1f else 0.5f

/** Contorno tracejado discreto em todos os widgets; contínuo e na cor de destaque no selecionado. */
private fun Modifier.outline(selected: Boolean, accent: Color, idle: Color, radius: Dp): Modifier =
    drawWithContent {
        drawContent()
        val stroke = (if (selected) 2.dp else 1.dp).toPx()
        val corner = CornerRadius(radius.toPx())
        drawRoundRect(
            color = if (selected) accent else idle,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = corner,
            style = Stroke(stroke, pathEffect = if (selected) null else PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
        )
    }
