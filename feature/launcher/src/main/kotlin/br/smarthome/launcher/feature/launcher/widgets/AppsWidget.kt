package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.HideSource
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.designsystem.AutoSizeText
import br.smarthome.launcher.feature.launcher.drawer.AppIcon
import br.smarthome.launcher.model.AppGrid
import br.smarthome.launcher.model.AppShortcut
import br.smarthome.launcher.model.AppsSpec

/** O app instalado que corresponde a um atalho salvo; null se foi desinstalado. */
fun findApp(apps: List<AppEntry>, shortcut: AppShortcut): AppEntry? =
    apps.firstOrNull { it.packageName == shortcut.packageName && it.component.className == shortcut.className && it.userSerial == shortcut.userSerial }
        ?: apps.firstOrNull { it.packageName == shortcut.packageName && it.userSerial == shortcut.userSerial }

/** Grade com os apps escolhidos: toque abre o app. Desinstalado aparece apagado, com o nome salvo. */
@Composable
fun AppsWidget(spec: AppsSpec) {
    val env = LocalWidgetEnvironment.current
    val ws = LocalWidgetStyle.current
    val installed by env.installedApps.collectAsStateWithLifecycle()
    WidgetTap(onTap = null)
    if (spec.apps.isEmpty()) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.Apps, null, tint = ws.muted, modifier = Modifier.size(28.dp))
            AutoSizeText(
                "  Escolha os apps na configuração do widget", Modifier.weight(1f, fill = false), TextStyle(fontFamily = ws.fontFamily), ws.muted,
                maxFontSize = 18.sp,
            )
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val labelShare = if (spec.showLabels) 0.28f else 0f
        val columns = AppGrid.columns(spec.apps.size, maxWidth.value, maxHeight.value * (1f - labelShare * 0.5f), spec.columns)
        val rows = spec.apps.chunked(columns)
        val cellW = maxWidth / columns
        val cellH = maxHeight / rows.size
        val icon = min(min(cellW * 0.78f, cellH * (1f - labelShare)), 96.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(cellH)) {
                    row.forEach { shortcut ->
                        AppCell(shortcut, findApp(installed, shortcut), icon, spec.showLabels, Modifier.weight(1f).fillMaxSize())
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AppCell(shortcut: AppShortcut, app: AppEntry?, icon: androidx.compose.ui.unit.Dp, showLabel: Boolean, modifier: Modifier) {
    val env = LocalWidgetEnvironment.current
    val ws = LocalWidgetStyle.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .then(if (app != null) Modifier.clickable(role = Role.Button, onClickLabel = "Abrir ${app.label}") { env.launchApp(app) } else Modifier)
            .alpha(if (app == null) 0.45f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (app != null) {
            AppIcon(app, icon, env::appIcon)
        } else {
            Box(Modifier.size(icon).background(ws.text.copy(alpha = 0.08f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.HideSource, "Não instalado", tint = ws.muted, modifier = Modifier.size(icon * 0.5f))
            }
        }
        if (showLabel) {
            AutoSizeText(
                app?.label ?: shortcut.label, Modifier.fillMaxWidth().height(min(icon * 0.32f, 22.dp)),
                TextStyle(fontFamily = ws.fontFamily, textAlign = TextAlign.Center), ws.text,
                maxFontSize = 14.sp, scale = ws.textScale, contentAlignment = Alignment.Center,
            )
        }
    }
}
