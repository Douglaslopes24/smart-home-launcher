package br.smarthome.launcher.feature.launcher.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle

enum class EditorPanel { NONE, CONFIGURE, ADD_WIDGET, PAGES, GRID }

/** Aviso curto no rodapé do editor, opcionalmente com "Desfazer". */
@Immutable
data class EditorMessage(val text: String, val undoable: Boolean, val id: Long = System.nanoTime())

@Immutable
internal data class EditorChromeState(
    val pages: List<Page>,
    val pageIndex: Int,
    val orientation: ScreenOrientation,
    val selected: Widget?,
    val history: EditorHistory,
    val prefs: EditorPrefs,
    val panel: EditorPanel,
    val preview: Boolean,
    val message: EditorMessage?,
)

/** Tudo o que a interface do editor pode pedir. Implementado pela tela inicial. */
internal interface EditorActions {
    fun done()
    fun undo()
    fun redo()
    fun setPreview(enabled: Boolean)
    fun goToPage(index: Int)
    fun openPanel(panel: EditorPanel)
    fun closePanel()
    fun deselect()
    fun duplicate()
    fun toggleHidden()
    fun bringToFront()
    fun sendToBack()
    fun delete()
    /** [entityId] é obrigatório para os tipos do Home Assistant ([WidgetKind.needsEntity]). */
    fun addWidget(kind: WidgetKind, entityId: String?)
    fun updateSpec(spec: WidgetSpec, key: String)
    fun updateStyle(style: WidgetStyle, key: String)
    fun resetStyle()
    fun addPage()
    fun renamePage(pageId: String, name: String)
    fun movePage(pageId: String, delta: Int)
    fun removePage(pageId: String)
    fun copyFrames(pageId: String, from: ScreenOrientation)
    fun updatePrefs(prefs: EditorPrefs)
    fun messageUndo()
}

/**
 * Barras e painéis do editor, por cima da página editada. Em retrato, os painéis ocupam a
 * metade de baixo (ou a de cima, se o widget selecionado estiver embaixo); em paisagem,
 * uma coluna lateral do lado oposto ao widget — a pré-visualização fica sempre visível.
 */
@Composable
internal fun EditorChrome(state: EditorChromeState, actions: EditorActions, modifier: Modifier = Modifier) {
    if (state.preview) {
        Box(modifier.fillMaxSize()) {
            PillButton(
                "Voltar à edição", onClick = { actions.setPreview(false) }, icon = Icons.Filled.Edit,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
            )
        }
        return
    }
    val panel = if (state.panel == EditorPanel.CONFIGURE && state.selected == null) EditorPanel.NONE else state.panel
    val selectedFrame = state.selected?.frame(state.orientation)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val sidePanelWidth = minOf(420.dp, maxWidth * 0.46f)
        val bottomPanelMaxHeight = maxHeight * 0.5f
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            EditorTopBar(state.history, actions)
            if (panel == EditorPanel.NONE) {
                Spacer(Modifier.weight(1f))
                state.message?.let { MessageBar(it, actions) }
                EditorBottomBar(state, actions)
            } else if (landscape) {
                val atStart = (selectedFrame?.centerX ?: 0f) > 0.5f && panel == EditorPanel.CONFIGURE
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                    PanelSurface(
                        panel, state, actions,
                        Modifier.align(if (atStart) Alignment.TopStart else Alignment.TopEnd)
                            .width(sidePanelWidth),
                    )
                }
            } else {
                val atTop = (selectedFrame?.centerY ?: 0f) > 0.55f && panel == EditorPanel.CONFIGURE
                val panelModifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)
                    .fillMaxWidth().heightIn(max = bottomPanelMaxHeight)
                if (atTop) PanelSurface(panel, state, actions, panelModifier)
                Spacer(Modifier.weight(1f))
                if (!atTop) PanelSurface(panel, state, actions, panelModifier)
            }
        }
    }
}

@Composable
private fun EditorTopBar(history: EditorHistory, actions: EditorActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSurface(shape = RoundedCornerShape(50), backgroundAlpha = 0.9f, contentPadding = PaddingValues(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconCircleButton(Icons.AutoMirrored.Filled.Undo, "Desfazer", actions::undo, size = 40.dp, enabled = history.canUndo)
                IconCircleButton(Icons.AutoMirrored.Filled.Redo, "Refazer", actions::redo, size = 40.dp, enabled = history.canRedo)
                IconCircleButton(Icons.Filled.Visibility, "Visualizar sem as ferramentas", { actions.setPreview(true) }, size = 40.dp)
            }
        }
        Spacer(Modifier.weight(1f))
        PillButton("Concluir", onClick = actions::done, icon = Icons.Filled.Check)
    }
}

@Composable
private fun EditorBottomBar(state: EditorChromeState, actions: EditorActions) {
    val c = LauncherTheme.colors
    GlassSurface(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
        backgroundAlpha = 0.9f,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val selected = state.selected
            if (selected == null) {
                val page = state.pages.getOrNull(state.pageIndex)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircleButton(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Página anterior",
                        { actions.goToPage(state.pageIndex - 1) }, size = 36.dp, enabled = state.pageIndex > 0,
                    )
                    Text(
                        "${page?.name ?: "Página"} · ${state.pageIndex + 1} de ${state.pages.size}",
                        style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 120.dp, max = 220.dp).padding(horizontal = 8.dp),
                    )
                    IconCircleButton(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima página",
                        { actions.goToPage(state.pageIndex + 1) }, size = 36.dp, enabled = state.pageIndex < state.pages.lastIndex,
                    )
                }
                ToolRow {
                    ToolButton(Icons.Filled.Add, "Widget") { actions.openPanel(EditorPanel.ADD_WIDGET) }
                    ToolButton(Icons.Filled.ViewCarousel, "Páginas") { actions.openPanel(EditorPanel.PAGES) }
                    ToolButton(Icons.Filled.GridOn, "Grade", active = state.prefs.gridEnabled) { actions.openPanel(EditorPanel.GRID) }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        WidgetCatalog.kindOf(selected.spec).label + if (selected.hidden) " · oculto" else "",
                        style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f),
                    )
                    IconCircleButton(Icons.Filled.Close, "Desmarcar", actions::deselect, size = 34.dp)
                }
                ToolRow {
                    ToolButton(Icons.Filled.Tune, "Configurar") { actions.openPanel(EditorPanel.CONFIGURE) }
                    ToolButton(Icons.Filled.ContentCopy, "Duplicar", onClick = actions::duplicate)
                    if (selected.hidden) ToolButton(Icons.Filled.Visibility, "Mostrar", onClick = actions::toggleHidden)
                    else ToolButton(Icons.Filled.VisibilityOff, "Ocultar", onClick = actions::toggleHidden)
                    ToolButton(Icons.Filled.FlipToFront, "Frente", onClick = actions::bringToFront)
                    ToolButton(Icons.Filled.FlipToBack, "Trás", onClick = actions::sendToBack)
                    ToolButton(Icons.Filled.DeleteOutline, "Excluir", tint = c.danger, onClick = actions::delete)
                }
            }
        }
    }
}

@Composable
private fun ToolRow(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) { content() }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, active: Boolean = false, tint: Color? = null, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    val color = tint ?: if (active) c.accent else c.text
    Column(
        Modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun MessageBar(message: EditorMessage, actions: EditorActions) {
    val c = LauncherTheme.colors
    GlassSurface(
        Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp).fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        backgroundAlpha = 0.95f,
        contentPadding = PaddingValues(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            if (message.undoable) PillButton("Desfazer", onClick = actions::messageUndo, style = PillStyle.TONAL)
        }
    }
}

@Composable
private fun PanelSurface(panel: EditorPanel, state: EditorChromeState, actions: EditorActions, modifier: Modifier) {
    val title = when (panel) {
        EditorPanel.CONFIGURE -> state.selected?.let { WidgetCatalog.kindOf(it.spec).label } ?: ""
        EditorPanel.ADD_WIDGET -> "Adicionar widget"
        EditorPanel.PAGES -> "Páginas"
        EditorPanel.GRID -> "Grade e alinhamento"
        EditorPanel.NONE -> ""
    }
    EditorPanelSurface(title, onClose = actions::closePanel, modifier = modifier) {
        when (panel) {
            EditorPanel.CONFIGURE -> state.selected?.let { WidgetConfigContent(it, actions) }
            EditorPanel.ADD_WIDGET -> AddWidgetContent(actions)
            EditorPanel.PAGES -> PagesContent(state, actions)
            EditorPanel.GRID -> GridContent(state.prefs, actions)
            EditorPanel.NONE -> Unit
        }
    }
}

@Composable
internal fun EditorPanelSurface(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LauncherTheme.colors
    GlassSurface(modifier, backgroundAlpha = 0.95f, contentPadding = PaddingValues(0.dp)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                PillButton("Pronto", onClick = onClose, style = PillStyle.TONAL)
            }
            HorizontalDivider(thickness = 0.5.dp, color = c.cardBorder)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 12.dp), content = content)
        }
    }
}

/** Título de seção dentro de um painel do editor. */
@Composable
internal fun PanelSection(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LauncherTheme.colors.textMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 2.dp),
    )
}
