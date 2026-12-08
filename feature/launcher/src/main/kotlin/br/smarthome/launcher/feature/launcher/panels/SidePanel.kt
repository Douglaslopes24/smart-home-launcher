package br.smarthome.launcher.feature.launcher.panels

import android.graphics.Bitmap
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.feature.launcher.drawer.AppIcon
import br.smarthome.launcher.feature.launcher.editor.PanelSection
import br.smarthome.launcher.feature.launcher.picker.AppPicker
import br.smarthome.launcher.feature.launcher.picker.EntityPicker
import br.smarthome.launcher.feature.launcher.widgets.SpecView
import br.smarthome.launcher.feature.launcher.widgets.TapCard
import br.smarthome.launcher.feature.launcher.widgets.rememberEntity
import br.smarthome.launcher.model.AppShortcut
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.EntityShortcut
import br.smarthome.launcher.model.EntityWidgetSpec
import br.smarthome.launcher.model.HandleAction
import br.smarthome.launcher.model.HandleSide
import br.smarthome.launcher.model.HandleSize
import br.smarthome.launcher.model.HandleStyle
import br.smarthome.launcher.model.PanelAnimation
import br.smarthome.launcher.model.Shortcut
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetStyle

private enum class SideMode { VIEW, EDIT, PICK_ENTITY, PICK_APP }

/** Domínios que podem virar atalho: os que têm widget próprio. */
private val SHORTCUT_DOMAINS: Set<String> = WidgetKind.entries.flatMapTo(LinkedHashSet()) { it.domains }

/** Tipos que ocupam a largura toda do painel (têm mais informação). */
private val WIDE_KINDS = setOf(WidgetKind.WEATHER, WidgetKind.CLIMATE, WidgetKind.MEDIA, WidgetKind.CAMERA)

/** O app de um atalho na lista atual de apps; null se foi desinstalado. */
internal fun matchApp(apps: List<AppEntry>, shortcut: AppShortcut): AppEntry? =
    apps.firstOrNull { it.packageName == shortcut.packageName && it.component.className == shortcut.className && it.userSerial == shortcut.userSerial }
        ?: apps.firstOrNull { it.packageName == shortcut.packageName && it.userSerial == shortcut.userSerial }

/** Animação de entrada/saída do painel conforme a escolha do usuário e o lado da seta. */
fun sidePanelTransitions(settings: SideHandleSettings): Pair<EnterTransition, ExitTransition> {
    val right = settings.side == HandleSide.RIGHT
    return when (settings.animation) {
        PanelAnimation.SLIDE -> slideInHorizontally { if (right) it else -it } to slideOutHorizontally { if (right) it else -it }
        PanelAnimation.FADE -> fadeIn() to fadeOut()
        PanelAnimation.SCALE -> {
            val origin = TransformOrigin(if (right) 1f else 0f, settings.position)
            (scaleIn(initialScale = 0.6f, transformOrigin = origin) + fadeIn()) to (scaleOut(targetScale = 0.6f, transformOrigin = origin) + fadeOut())
        }
    }
}

/**
 * Painel lateral de atalhos: entidades do Home Assistant (desenhadas com o widget do seu tipo,
 * com os mesmos toques) e apps. "Personalizar" edita os atalhos e a aparência da seta.
 */
@Composable
fun SidePanel(
    settings: SideHandleSettings,
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onUpdate: ((SideHandleSettings) -> SideHandleSettings) -> Unit,
    onClose: () -> Unit,
    sheetModifier: Modifier = Modifier,
    startEditing: Boolean = false,
    /** Chamado antes de entrar em "Personalizar" (pode pedir o PIN); executa o bloco se liberado. */
    onCustomize: (proceed: () -> Unit) -> Unit = { it() },
    /** Gaveta com todos os apps ligada (senão "Abrir apps" não aparece nas ações da seta). */
    appDrawerEnabled: Boolean = false,
) {
    val c = LauncherTheme.colors
    var mode by rememberSaveable { mutableStateOf(if (startEditing) SideMode.EDIT else SideMode.VIEW) }
    val right = settings.side == HandleSide.RIGHT
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        GlassSurface(
            sheetModifier
                .align(if (right) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
                .systemBarsPadding()
                .padding(12.dp)
                .width(min(400.dp, maxWidth * 0.9f))
                .fillMaxHeight()
                .pointerInput(Unit) { detectTapGestures { } },
            backgroundAlpha = 0.96f,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (mode == SideMode.VIEW) "Atalhos" else "Personalizar",
                        style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f),
                    )
                    when (mode) {
                        SideMode.VIEW -> PillButton("Personalizar", onClick = { onCustomize { mode = SideMode.EDIT } }, icon = Icons.Filled.Tune, style = PillStyle.TONAL)
                        SideMode.EDIT -> PillButton("Concluir", onClick = { mode = SideMode.VIEW }, style = PillStyle.TONAL)
                        else -> Unit
                    }
                    Spacer(Modifier.width(8.dp))
                    IconCircleButton(Icons.Filled.Close, "Fechar", onClose, size = 40.dp)
                }
                HorizontalDivider(thickness = 0.5.dp, color = c.cardBorder)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
                    when (mode) {
                        SideMode.VIEW -> ShortcutGrid(settings.shortcuts, apps, loadIcon, onLaunchApp, onAdd = { onCustomize { mode = SideMode.EDIT } })
                        SideMode.EDIT -> EditContent(settings, apps, loadIcon, onUpdate, onPick = { mode = it }, appDrawerEnabled = appDrawerEnabled)
                        SideMode.PICK_ENTITY -> EntityPicker(
                            "Atalho: escolha a entidade", SHORTCUT_DOMAINS, current = null,
                            onPick = { id ->
                                onUpdate { it.addShortcut(EntityShortcut(DefaultLayouts.newId(), id)) }
                                mode = SideMode.EDIT
                            },
                            onBack = { mode = SideMode.EDIT },
                        )
                        SideMode.PICK_APP -> AppPicker(
                            apps, loadIcon,
                            exclude = { app -> settings.shortcuts.any { it is AppShortcut && matchApp(listOf(app), it) != null } },
                            onPick = { app ->
                                onUpdate {
                                    it.addShortcut(AppShortcut(DefaultLayouts.newId(), app.packageName, app.component.className, app.label, app.userSerial))
                                }
                                mode = SideMode.EDIT
                            },
                            onBack = { mode = SideMode.EDIT },
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ atalhos

private sealed interface GridItem {
    val wide: Boolean
}

private data class EntityItem(val shortcut: EntityShortcut, val kind: WidgetKind?) : GridItem {
    override val wide get() = kind in WIDE_KINDS
}

private data class AppItem(val shortcut: AppShortcut) : GridItem {
    override val wide get() = false
}

@Composable
private fun ShortcutGrid(
    shortcuts: List<Shortcut>,
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onAdd: () -> Unit,
) {
    val c = LauncherTheme.colors
    if (shortcuts.isEmpty()) {
        Text(
            "Nenhum atalho ainda. Adicione luzes, cenas, ar-condicionado, mídia e apps para usá-los de qualquer página.",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
        PillButton("Adicionar atalhos", onClick = onAdd, icon = Icons.Filled.Tune, style = PillStyle.TONAL, modifier = Modifier.padding(horizontal = 20.dp))
        return
    }
    val items = shortcuts.map { s ->
        when (s) {
            is EntityShortcut -> EntityItem(s, WidgetCatalog.kindForDomain(s.entityId.substringBefore('.')))
            is AppShortcut -> AppItem(s)
        }
    }
    // Linhas na ordem escolhida: itens largos ocupam a linha toda; os demais, em pares.
    val rows = buildList {
        var pending: GridItem? = null
        for (item in items) {
            if (item.wide) {
                pending?.let { add(listOf(it)) }
                pending = null
                add(listOf(item))
            } else if (pending == null) {
                pending = item
            } else {
                add(listOf(pending, item))
                pending = null
            }
        }
        pending?.let { add(listOf(it)) }
    }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { item ->
                    val modifier = Modifier.weight(1f).height(itemHeight(item))
                    when (item) {
                        is EntityItem -> EntityTile(item, modifier)
                        is AppItem -> AppTile(item.shortcut, matchApp(apps, item.shortcut), loadIcon, onLaunchApp, modifier)
                    }
                }
                if (row.size == 1 && !row[0].wide) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun itemHeight(item: GridItem): Dp = when ((item as? EntityItem)?.kind) {
    WidgetKind.WEATHER -> 156.dp
    WidgetKind.CAMERA -> 190.dp
    WidgetKind.CLIMATE -> 116.dp
    WidgetKind.MEDIA -> 92.dp
    else -> 124.dp
}

private val TILE_STYLE = WidgetStyle(paddingDp = 12f)

@Composable
private fun EntityTile(item: EntityItem, modifier: Modifier) {
    val kind = item.kind
    if (kind == null) {
        // Tipo sem widget (não deveria acontecer: o seletor só oferece tipos suportados).
        TapCard(TILE_STYLE, onTap = null, modifier = modifier.alpha(0.55f)) {
            Text(item.shortcut.title ?: item.shortcut.entityId, color = LauncherTheme.colors.text)
        }
        return
    }
    val spec = remember(item) {
        val base = WidgetCatalog.defaultSpec(kind, item.shortcut.entityId)
        if (base is EntityWidgetSpec) base.withTitle(item.shortcut.title) else base
    }
    SpecView(spec, WidgetCatalog.defaultStyle(kind).copy(paddingDp = 12f), modifier)
}

@Composable
private fun AppTile(
    shortcut: AppShortcut,
    app: AppEntry?,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    modifier: Modifier,
) {
    val c = LauncherTheme.colors
    TapCard(TILE_STYLE, onTap = app?.let { { onLaunchApp(it) } }, modifier = modifier.alpha(if (app == null) 0.55f else 1f)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (app != null) {
                AppIcon(app, 48.dp, loadIcon)
            } else {
                Box(Modifier.size(48.dp).background(c.text.copy(alpha = 0.08f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Apps, null, tint = c.textMuted)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                app?.label ?: shortcut.label, style = MaterialTheme.typography.labelLarge, color = c.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            if (app == null) Text("Não instalado", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
    }
}

// ------------------------------------------------------------------ personalizar

@Composable
private fun EditContent(
    settings: SideHandleSettings,
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onUpdate: ((SideHandleSettings) -> SideHandleSettings) -> Unit,
    onPick: (SideMode) -> Unit,
    appDrawerEnabled: Boolean,
) {
    val actions = HandleAction.entries.filter { it != HandleAction.APPS || appDrawerEnabled }
    PanelSection("Atalhos")
    settings.shortcuts.forEachIndexed { index, s ->
        if (index > 0) RowDivider()
        ShortcutRow(s, index, settings.shortcuts.size, apps, loadIcon, onUpdate)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("Home Assistant", onClick = { onPick(SideMode.PICK_ENTITY) }, icon = Icons.Filled.Home, style = PillStyle.TONAL)
        PillButton("App", onClick = { onPick(SideMode.PICK_APP) }, icon = Icons.Filled.Apps, style = PillStyle.TONAL)
    }

    PanelSection("Seta")
    SwitchRow(
        "Mostrar a seta", settings.enabled, { v -> onUpdate { it.copy(enabled = v) } },
        subtitle = "Sem ela, os atalhos abrem pelo menu da tela inicial (toque longo na tela)",
    )
    ChoiceRow("Lado", HandleSide.entries, settings.side, { it.label }, { v -> onUpdate { it.copy(side = v) } })
    ChoiceRow("Tamanho", HandleSize.entries, settings.size, { it.label }, { v -> onUpdate { it.copy(size = v) } })
    ChoiceRow("Aparência", HandleStyle.entries, settings.style, { it.label }, { v -> onUpdate { it.copy(style = v) } })
    CommitSlider("Opacidade", settings.opacity, 0.2f..1f, { "${(it * 100).toInt()}%" }) { v -> onUpdate { it.copy(opacity = v) } }
    CommitSlider("Posição na borda", settings.position, 0.08f..0.92f, { "${(it * 100).toInt()}% da altura" }) { v -> onUpdate { it.withPosition(v) } }
    Text(
        "Dá para arrastar a seta ao longo da borda.",
        style = MaterialTheme.typography.bodySmall, color = LauncherTheme.colors.textMuted,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    ChoiceRow("Animação do painel", PanelAnimation.entries, settings.animation, { it.label }, { v -> onUpdate { it.copy(animation = v) } })
    ChoiceRow("Ao tocar na seta", actions, settings.tapAction, { it.label }, { v -> onUpdate { it.copy(tapAction = v) } })
    ChoiceRow(
        "Ao segurar a seta", actions, settings.longPressAction, { it.label }, { v -> onUpdate { it.copy(longPressAction = v) } },
        subtitle = "Arrastar a seta para dentro sempre abre os atalhos",
    )
}

/** Controle deslizante que grava só ao soltar (não um arquivo por pixel arrastado). */
@Composable
private fun CommitSlider(title: String, stored: Float, range: ClosedFloatingPointRange<Float>, label: (Float) -> String, onCommit: (Float) -> Unit) {
    var local by remember { mutableFloatStateOf(stored) }
    LaunchedEffect(stored) { local = stored }
    SliderRow(title, local, { local = it }, valueRange = range, valueLabel = label, onValueChangeFinished = { onCommit(local) })
}

@Composable
private fun ShortcutRow(
    shortcut: Shortcut,
    index: Int,
    count: Int,
    apps: List<AppEntry>,
    loadIcon: (AppEntry, Int) -> Bitmap?,
    onUpdate: ((SideHandleSettings) -> SideHandleSettings) -> Unit,
) {
    val c = LauncherTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val title: String
        val subtitle: String
        when (shortcut) {
            is EntityShortcut -> {
                val entity = rememberEntity(shortcut.entityId)
                Icon(
                    EntityIcons.forEntity(shortcut.entityId.substringBefore('.'), entity?.deviceClass), null,
                    tint = c.accent, modifier = Modifier.size(28.dp),
                )
                title = shortcut.title ?: entity?.friendlyName ?: shortcut.entityId
                subtitle = shortcut.entityId
            }
            is AppShortcut -> {
                val app = matchApp(apps, shortcut)
                if (app != null) AppIcon(app, 28.dp, loadIcon) else Icon(Icons.Filled.Apps, null, tint = c.textMuted, modifier = Modifier.size(28.dp))
                title = app?.label ?: shortcut.label
                subtitle = if (app == null) "App não instalado" else if (app.isWorkProfile) "App · trabalho" else "App"
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconCircleButton(Icons.Filled.ArrowUpward, "Mover para cima", { onUpdate { it.moveShortcut(shortcut.id, -1) } }, size = 34.dp, enabled = index > 0)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.ArrowDownward, "Mover para baixo", { onUpdate { it.moveShortcut(shortcut.id, 1) } }, size = 34.dp, enabled = index < count - 1)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.DeleteOutline, "Remover atalho", { onUpdate { it.removeShortcut(shortcut.id) } }, size = 34.dp)
    }
}
