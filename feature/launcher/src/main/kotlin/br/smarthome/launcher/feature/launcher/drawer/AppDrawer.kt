package br.smarthome.launcher.feature.launcher.drawer

import android.graphics.Bitmap
import android.graphics.Rect
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

private fun String.normalized(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace("\\p{Mn}+".toRegex(), "").lowercase()

/** Gaveta com todos os apps instalados — indispensável para um launcher padrão. */
@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onLaunch: (AppEntry, Rect?) -> Boolean,
    onAppInfo: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Boolean,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LauncherTheme.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().normalized()
        if (q.isEmpty()) apps else apps.filter { it.label.normalized().contains(q) || it.packageName.contains(q) }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.94f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(c.text.copy(alpha = 0.08f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Buscar apps", color = c.textMuted, style = MaterialTheme.typography.bodyLarge)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = {
                                filtered.firstOrNull()?.let { if (onLaunch(it, null)) onClose() }
                                focus.clearFocus()
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Filled.Close, "Limpar busca", tint = c.textMuted,
                            modifier = Modifier.size(20.dp).clip(CircleShape).clickable { query = "" },
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                IconCircleButton(Icons.Filled.Settings, "Configurações", onOpenSettings)
                Spacer(Modifier.width(8.dp))
                IconCircleButton(Icons.Filled.Close, "Fechar", onClose)
            }

            if (filtered.isEmpty()) {
                Text(
                    if (apps.isEmpty()) "Carregando apps…" else "Nenhum app encontrado",
                    color = c.textMuted, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp), textAlign = TextAlign.Center,
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(92.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.key }) { entry ->
                    AppTile(
                        entry = entry,
                        loadIcon = loadIcon,
                        onClick = { bounds -> if (onLaunch(entry, bounds)) onClose() else Toast.makeText(context, "Não foi possível abrir ${entry.label}", Toast.LENGTH_SHORT).show() },
                        onAppInfo = { onAppInfo(entry) },
                        onUninstall = {
                            if (!onUninstall(entry)) Toast.makeText(context, "Desinstalação indisponível", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    entry: AppEntry,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onClick: (Rect?) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val c = LauncherTheme.colors
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<ComposeRect?>(null) }
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .onGloballyPositioned { bounds = it.boundsInWindow() }
                .combinedClickable(
                    onClick = { onClick(bounds?.let { Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }) },
                    onLongClick = { menu = true },
                    onLongClickLabel = "Opções do app",
                )
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                AppIcon(entry, 56.dp, loadIcon)
                if (entry.isWorkProfile) {
                    Icon(Icons.Filled.Work, "Perfil de trabalho", tint = c.accent, modifier = Modifier.size(16.dp).align(Alignment.BottomEnd))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                entry.label, color = c.text, style = MaterialTheme.typography.bodySmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Informações do app") },
                leadingIcon = { Icon(Icons.Filled.Info, null) },
                onClick = { menu = false; onAppInfo() },
            )
            DropdownMenuItem(
                text = { Text("Desinstalar") },
                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                onClick = { menu = false; onUninstall() },
            )
        }
    }
}

@Composable
fun AppIcon(entry: AppEntry, size: Dp, loadIcon: (AppEntry, Int) -> Bitmap?, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    // Nas prévias (sem corrotinas rodando), carrega na hora.
    val initial = if (LocalInspectionMode.current) loadIcon(entry, px)?.asImageBitmap() else null
    val image by produceState(initial, entry.key, px) {
        value = withContext(Dispatchers.IO) { loadIcon(entry, px)?.asImageBitmap() }
    }
    val img = image
    if (img != null) {
        Image(img, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size).clip(CircleShape).background(LauncherTheme.colors.text.copy(alpha = 0.08f)))
    }
}
