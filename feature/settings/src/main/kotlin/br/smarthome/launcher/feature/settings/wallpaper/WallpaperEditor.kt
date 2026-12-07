package br.smarthome.launcher.feature.settings.wallpaper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.designsystem.BuiltinWallpapers
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.WallpaperBackground
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.TimedWallpaper
import br.smarthome.launcher.model.Wallpaper
import br.smarthome.launcher.model.WallpaperKind
import br.smarthome.launcher.model.WallpaperMath
import br.smarthome.launcher.model.WallpaperSettings
import java.util.Locale
import kotlin.math.roundToInt

/** Descrição curta de um fundo ("Aurora", "Foto", "Do tema"). */
internal fun Wallpaper.describe(): String = when (kind) {
    WallpaperKind.BUILTIN -> BuiltinWallpapers.find(builtinId).label
    else -> kind.label
}

/** Conteúdo da central de fundos, sem estado próprio (testável por captura de tela). */
@Composable
fun ColumnScope.WallpaperEditor(
    settings: WallpaperSettings,
    target: String?,
    image: ImageBitmap?,
    hasCamera: Boolean,
    importing: Boolean,
    error: String?,
    /** Largura/altura da tela, para a prévia ter a mesma proporção. */
    previewAspect: Float,
    onSelectTarget: (String?) -> Unit,
    onChange: (WallpaperSettings) -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
) {
    val c = LauncherTheme.colors
    val slot = target?.let { id -> settings.schedule.firstOrNull { it.id == id } }
    val current = slot?.wallpaper ?: settings.main
    fun update(transform: (Wallpaper) -> Wallpaper) = onChange(
        if (slot == null) settings.copy(main = transform(settings.main))
        else settings.updateSlot(slot.id) { it.copy(wallpaper = transform(it.wallpaper)) },
    )

    if (settings.schedule.isNotEmpty()) {
        ChoiceRow(
            "Editando", listOf<String?>(null) + settings.schedule.map { it.id }, slot?.id,
            { id -> settings.schedule.firstOrNull { it.id == id }?.label ?: "Principal" }, onSelectTarget,
        )
    }

    Preview(current, image, previewAspect, onFraming = { framed -> update { framed } })
    if (current.kind != WallpaperKind.THEME) {
        Text(
            "Arraste a prévia para enquadrar; use dois dedos para aproximar.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
    }

    SettingsGroup("Fundo") {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SourceTile("Do tema", current.kind == WallpaperKind.THEME, { update { it.copy(kind = WallpaperKind.THEME) } }) {
                Box(Modifier.fillMaxSize().launcherBackground(c))
            }
            if (current.imageFile != null && image != null) {
                SourceTile("Sua foto", current.kind == WallpaperKind.IMAGE, { update { it.copy(kind = WallpaperKind.IMAGE) } }) {
                    Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            BuiltinWallpapers.all.forEach { b ->
                val selected = current.kind == WallpaperKind.BUILTIN && current.builtinId == b.id
                SourceTile(b.label, selected, { update { it.copy(kind = WallpaperKind.BUILTIN, builtinId = b.id) } }) {
                    Canvas(Modifier.fillMaxSize()) { b.draw(this) }
                }
            }
        }
        RowDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Escolher foto", onClick = onPickPhoto, icon = Icons.Filled.PhotoLibrary, style = PillStyle.TONAL, enabled = !importing)
            if (hasCamera) PillButton("Tirar foto", onClick = onTakePhoto, icon = Icons.Filled.PhotoCamera, style = PillStyle.TONAL, enabled = !importing)
        }
        if (importing) StatusText("Preparando a foto…", c.textMuted)
        error?.let { StatusText(it, c.danger) }
    }

    if (current.kind != WallpaperKind.THEME) {
        SettingsGroup("Ajustes") {
            SliderRow(
                "Zoom", current.zoom, { v -> update { it.withFraming(zoom = v) } }, valueRange = 1f..Wallpaper.MAX_ZOOM,
                valueLabel = { String.format(Locale.getDefault(), "%.1f×", it) },
            )
            PillButton(
                "Centralizar enquadramento", onClick = { update { it.resetFraming() } }, icon = Icons.Filled.CenterFocusStrong,
                style = PillStyle.OUTLINE, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            )
            RowDivider()
            SliderRow("Desfoque", current.blur, { v -> update { it.copy(blur = v) } })
            RowDivider()
            SliderRow(
                "Brilho", current.brightness, { v -> update { it.copy(brightness = v) } }, valueRange = -1f..1f,
                valueLabel = { signedPercent(it) },
            )
            RowDivider()
            SliderRow(
                "Contraste", current.contrast, { v -> update { it.copy(contrast = v) } }, valueRange = 0.5f..1.5f,
                valueLabel = { signedPercent(it - 1f) },
            )
            RowDivider()
            SliderRow("Escurecer", current.dim, { v -> update { it.copy(dim = v) } }, valueRange = 0f..Wallpaper.MAX_DIM)
        }
    } else {
        StatusText("O fundo do tema segue as cores escolhidas em Aparência.", c.textMuted)
    }

    SettingsGroup("Troca por horário") {
        Text(
            "Em cada intervalo vale outro fundo; fora deles, o principal. Cada perfil tem os seus.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        settings.schedule.forEach { s ->
            RowDivider()
            SlotRow(
                s, editing = s.id == slot?.id,
                onEdit = { onSelectTarget(if (s.id == slot?.id) null else s.id) },
                onRemove = {
                    if (s.id == slot?.id) onSelectTarget(null)
                    onChange(settings.removeSlot(s.id))
                },
                onChangeTimes = { start, end -> onChange(settings.updateSlot(s.id) { it.copy(startMinute = start, endMinute = end) }) },
            )
        }
        RowDivider()
        PillButton(
            "Adicionar horário",
            onClick = {
                val new = TimedWallpaper(DefaultLayouts.newId(), 19 * 60, 6 * 60, settings.main)
                onChange(settings.copy(schedule = settings.schedule + new))
                onSelectTarget(new.id)
            },
            icon = Icons.Filled.Add, style = PillStyle.TONAL,
            modifier = Modifier.padding(16.dp),
        )
    }
}

private fun signedPercent(v: Float): String {
    val p = (v * 100).roundToInt()
    return if (p > 0) "+$p%" else "$p%"
}

@Composable
private fun StatusText(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
}

/** Prévia com a proporção da tela, cartões de exemplo (para ver o vidro) e gestos de enquadramento. */
@Composable
private fun Preview(wallpaper: Wallpaper, image: ImageBitmap?, previewAspect: Float, onFraming: (Wallpaper) -> Unit) {
    val c = LauncherTheme.colors
    val aspect = previewAspect.coerceIn(0.4f, 2.2f)
    val latest by rememberUpdatedState(wallpaper)
    val framing by rememberUpdatedState(onFraming)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        val width = if (aspect < 1f) min(maxWidth * 0.62f, 300.dp) else min(maxWidth, 620.dp)
        val shape = RoundedCornerShape(24.dp)
        Box(
            Modifier
                .size(width, width / aspect)
                .clip(shape)
                .border(1.dp, c.cardBorder, shape)
                .pointerInput(wallpaper.kind, image) {
                    if (wallpaper.kind == WallpaperKind.THEME) return@pointerInput
                    detectTransformGestures { _, pan, zoom, _ ->
                        val w = latest
                        val srcW = image?.width?.toFloat()?.takeIf { w.kind == WallpaperKind.IMAGE } ?: size.width.toFloat()
                        val srcH = image?.height?.toFloat()?.takeIf { w.kind == WallpaperKind.IMAGE } ?: size.height.toFloat()
                        val newZoom = (w.zoom * zoom).coerceIn(1f, Wallpaper.MAX_ZOOM)
                        val (fx, fy) = WallpaperMath.pan(srcW, srcH, size.width.toFloat(), size.height.toFloat(), newZoom, w.focusX, w.focusY, pan.x, pan.y)
                        framing(w.withFraming(zoom = newZoom, focusX = fx, focusY = fy))
                    }
                },
        ) {
            WallpaperBackground(wallpaper, image, Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("21:42", fontSize = 40.sp, fontWeight = FontWeight.Light, color = c.text)
                    GlassSurface(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                        Text("Cartão de exemplo", style = MaterialTheme.typography.labelLarge, color = c.text)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) {
                            GlassSurface(Modifier.weight(1f).height(56.dp)) { }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTile(label: String, selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = LauncherTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
        Box(
            Modifier
                .size(64.dp, 104.dp)
                .clip(shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.cardBorder, shape)
                .clickable(role = Role.RadioButton, onClickLabel = label, onClick = onClick),
        ) { content() }
        Spacer(Modifier.height(6.dp))
        Text(
            label, style = MaterialTheme.typography.labelSmall, color = if (selected) c.accent else c.text,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SlotRow(slot: TimedWallpaper, editing: Boolean, onEdit: () -> Unit, onRemove: () -> Unit, onChangeTimes: (Int, Int) -> Unit) {
    val c = LauncherTheme.colors
    Column(Modifier.fillMaxWidth().background(if (editing) c.accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(slot.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                Text(
                    slot.wallpaper.describe() + if (editing) " · editando acima" else "",
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                )
            }
            IconCircleButton(Icons.Filled.Edit, if (editing) "Voltar ao principal" else "Editar este fundo", onEdit, size = 36.dp)
            Spacer(Modifier.width(6.dp))
            IconCircleButton(Icons.Filled.DeleteOutline, "Remover horário", onRemove, size = 36.dp)
        }
        if (editing) {
            TimeStepper("Começa", slot.startMinute) { onChangeTimes(it, slot.endMinute) }
            TimeStepper("Termina", slot.endMinute) { onChangeTimes(slot.startMinute, it) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private const val STEP_MINUTES = 30

@Composable
private fun TimeStepper(title: String, minute: Int, onChange: (Int) -> Unit) {
    val c = LauncherTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
        IconCircleButton(Icons.Filled.Remove, "$title 30 minutos antes", { onChange(Math.floorMod(minute - STEP_MINUTES, 24 * 60)) }, size = 36.dp)
        Text(
            TimedWallpaper.hhmm(minute), style = MaterialTheme.typography.titleMedium, color = c.text,
            modifier = Modifier.width(72.dp).padding(horizontal = 8.dp), maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconCircleButton(Icons.Filled.Add, "$title 30 minutos depois", { onChange(Math.floorMod(minute + STEP_MINUTES, 24 * 60)) }, size = 36.dp)
    }
}
