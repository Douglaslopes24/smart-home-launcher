package br.smarthome.launcher.feature.launcher.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.CameraGrid
import br.smarthome.launcher.model.CameraLayout
import br.smarthome.launcher.model.CameraSettings
import br.smarthome.launcher.model.CameraStream
import br.smarthome.launcher.model.DefaultLayouts

private const val ALL = "todas"

/**
 * Central de câmeras: mosaicos de monitoramento (escolhidos pelo usuário) e "Todas". Cada
 * quadro é ao vivo; tocar abre em tela cheia, com setas para as outras câmeras do mosaico.
 */
@Composable
fun CameraCenter(
    cameras: List<EntityState>,
    settings: CameraSettings,
    onOpen: (List<String>, Int) -> Unit,
    onUpdate: ((CameraSettings) -> CameraSettings) -> Unit,
    onClose: () -> Unit,
    /** Antes de editar mosaicos (pode pedir o PIN). */
    onCustomize: (proceed: () -> Unit) -> Unit = { it() },
) {
    val c = LauncherTheme.colors
    var selected by rememberSaveable { mutableStateOf(settings.layouts.firstOrNull()?.id ?: ALL) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(settings.layouts.map { it.id }) {
        if (selected != ALL && settings.layouts.none { it.id == selected }) selected = settings.layouts.firstOrNull()?.id ?: ALL
    }
    val layout = settings.layouts.firstOrNull { it.id == selected }
    val names = cameras.associate { it.entityId to it.friendlyName }
    val ids = layout?.cameras ?: cameras.map { it.entityId }

    Box(Modifier.fillMaxSize().launcherBackground(c).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { }) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Câmeras", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f).padding(start = 8.dp))
                if (layout != null) {
                    PillButton("Editar mosaico", onClick = { onCustomize { editing = layout.id } }, icon = Icons.Filled.Edit, style = PillStyle.TONAL)
                    Spacer(Modifier.width(8.dp))
                }
                IconCircleButton(Icons.Filled.Close, "Fechar câmeras", onClose, size = 44.dp)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Tab("Todas", selected == ALL) { selected = ALL }
                settings.layouts.forEach { l -> Tab(l.name, selected == l.id) { selected = l.id } }
                PillButton("Novo mosaico", onClick = {
                    onCustomize {
                        val new = CameraLayout(DefaultLayouts.newId(), "Mosaico ${settings.layouts.size + 1}")
                        onUpdate { it.upsert(new) }
                        selected = new.id
                        editing = new.id
                    }
                }, icon = Icons.Filled.Add, style = PillStyle.OUTLINE)
            }
            if (ids.isEmpty()) {
                Text(
                    if (cameras.isEmpty()) "Nenhuma câmera encontrada no Home Assistant (ou ele não está conectado)."
                    else "Este mosaico está vazio. Toque em \"Editar mosaico\" e escolha as câmeras.",
                    style = MaterialTheme.typography.bodyLarge, color = c.textMuted, modifier = Modifier.padding(24.dp),
                )
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth > maxHeight
                    val columns = CameraGrid.columns(ids.size, wide, layout?.columns ?: 0)
                    val rows = ids.chunked(columns)
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { row ->
                            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { id ->
                                    val i = ids.indexOf(id)
                                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Abrir em tela cheia") { onOpen(ids, i) }) {
                                        // Tempo real até 4 câmeras; acima disso, imagens ao vivo (cada vídeo
                                        // WebRTC ocupa um decodificador de hardware, e eles são poucos).
                                        CameraFeed(
                                            id, if (ids.size <= MAX_REALTIME_TILES) CameraStream.REALTIME else CameraStream.MJPEG,
                                            modifier = Modifier.fillMaxSize(), maxSide = if (columns > 2) 480 else 720,
                                        )
                                        Text(
                                            names[id] ?: id, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                                                .padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                                        )
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        editing?.let { id ->
            settings.layouts.firstOrNull { it.id == id }?.let { l ->
                LayoutEditor(l, cameras, onUpdate = { new -> onUpdate { it.upsert(new) } }, onDelete = {
                    onUpdate { it.remove(l.id) }
                    editing = null
                }, onDone = { editing = null })
            }
        }
    }
}

@Composable
private fun Tab(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onAccent else c.text,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) c.accent else c.text.copy(alpha = 0.08f))
            .clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
private fun LayoutEditor(layout: CameraLayout, cameras: List<EntityState>, onUpdate: (CameraLayout) -> Unit, onDelete: () -> Unit, onDone: () -> Unit) {
    val c = LauncherTheme.colors
    Box(
        Modifier.fillMaxSize().background(c.background.copy(alpha = 0.7f))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 520.dp).fillMaxWidth()
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { },
            backgroundAlpha = 1f, contentPadding = PaddingValues(0.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Mosaico", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
                    PillButton("Pronto", onClick = onDone, style = PillStyle.TONAL)
                }
                var name by remember(layout.id) { mutableStateOf(layout.name) }
                LabeledTextField("Nome", name, { name = it; onUpdate(layout.copy(name = it.trim().ifEmpty { "Mosaico" })) }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                ChoiceRow("Colunas", listOf(0, 1, 2, 3, 4), layout.columns, { if (it == 0) "Automático" else "$it" }, { onUpdate(layout.copy(columns = it)) })
                Text("Câmeras (em ordem)", style = MaterialTheme.typography.labelLarge, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp))
                val ordered = layout.cameras.mapNotNull { id -> cameras.firstOrNull { it.entityId == id } } + cameras.filter { it.entityId !in layout.cameras }
                if (cameras.isEmpty()) {
                    Text("Nenhuma câmera no Home Assistant.", color = c.textMuted, modifier = Modifier.padding(20.dp))
                }
                ordered.forEachIndexed { i, cam ->
                    if (i > 0) RowDivider()
                    val inLayout = cam.entityId in layout.cameras
                    val pos = layout.cameras.indexOf(cam.entityId)
                    Row(
                        Modifier.fillMaxWidth().clickable { onUpdate(layout.toggle(cam.entityId)) }.padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (inLayout) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null, tint = if (inLayout) c.accent else c.textMuted)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cam.friendlyName, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(cam.entityId, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1)
                        }
                        if (inLayout) {
                            IconCircleButton(Icons.Filled.ArrowUpward, "Antes", { onUpdate(layout.move(cam.entityId, -1)) }, size = 32.dp, enabled = pos > 0)
                            IconCircleButton(Icons.Filled.ArrowDownward, "Depois", { onUpdate(layout.move(cam.entityId, 1)) }, size = 32.dp, enabled = pos < layout.cameras.lastIndex)
                        }
                    }
                }
                PillButton("Excluir mosaico", onClick = onDelete, icon = Icons.Filled.DeleteOutline, style = PillStyle.OUTLINE, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

private const val MAX_REALTIME_TILES = 4
