package br.smarthome.launcher.feature.launcher.panels

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.EntityFormatting
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.EntityIcons
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.StatusDot
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.feature.launcher.drawer.AppIcon
import br.smarthome.launcher.feature.launcher.editor.PanelSection
import br.smarthome.launcher.feature.launcher.picker.AppPicker
import br.smarthome.launcher.feature.launcher.picker.EntityPicker
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.SpecView
import br.smarthome.launcher.feature.launcher.widgets.TapCard
import br.smarthome.launcher.feature.launcher.widgets.TickPrecision
import br.smarthome.launcher.feature.launcher.widgets.WeatherChip
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.feature.launcher.widgets.entityTapAction
import br.smarthome.launcher.feature.launcher.widgets.findApp
import br.smarthome.launcher.feature.launcher.widgets.formatDate
import br.smarthome.launcher.feature.launcher.widgets.rememberEntity
import br.smarthome.launcher.feature.launcher.widgets.rememberNow
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.isOn
import br.smarthome.launcher.model.ActionShortcut
import br.smarthome.launcher.model.AppShortcut
import br.smarthome.launcher.model.DateStyle
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.EntityShortcut
import br.smarthome.launcher.model.EntityWidgetSpec
import br.smarthome.launcher.model.HandleAction
import br.smarthome.launcher.model.HandleSide
import br.smarthome.launcher.model.HandleSize
import br.smarthome.launcher.model.HandleStyle
import br.smarthome.launcher.model.PageShortcut
import br.smarthome.launcher.model.PanelAction
import br.smarthome.launcher.model.PanelAnimation
import br.smarthome.launcher.model.PanelWidth
import br.smarthome.launcher.model.ProfileShortcut
import br.smarthome.launcher.model.SectionLayout
import br.smarthome.launcher.model.Shortcut
import br.smarthome.launcher.model.ShortcutSection
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetStyle

/** Página ou perfil, para os atalhos de navegação. */
data class NamedTarget(val id: String, val name: String)

/** O que o painel precisa da tela inicial: navegar e executar as ações da central. */
@Stable
interface SidePanelHost {
    val pages: List<NamedTarget> get() = emptyList()
    val profiles: List<NamedTarget> get() = emptyList()
    val activeProfileId: String? get() = null
    val nightMode: Boolean get() = false
    fun goToPage(pageId: String) = Unit
    fun switchProfile(profileId: String) = Unit
    fun run(action: PanelAction) = Unit
}

/** Sem tela inicial por trás (prévias e testes). */
object NoSidePanelHost : SidePanelHost

/** Telas do painel: atalhos, personalização e os seletores (para qual seção vai o item). */
private sealed interface SideMode {
    data object View : SideMode
    data object Edit : SideMode
    data class PickEntity(val sectionId: String) : SideMode
    data class PickApp(val sectionId: String) : SideMode
    data class PickPage(val sectionId: String) : SideMode
    data class PickProfile(val sectionId: String) : SideMode
    data class PickAction(val sectionId: String) : SideMode
    data object PickHeaderWeather : SideMode
}

/** Domínios que podem virar atalho: os que têm widget próprio. */
private val SHORTCUT_DOMAINS: Set<String> = WidgetKind.entries.flatMapTo(LinkedHashSet()) { it.domains }

/** Tipos que ocupam a largura toda do painel (têm mais informação). */
private val WIDE_KINDS = setOf(WidgetKind.WEATHER, WidgetKind.CLIMATE, WidgetKind.MEDIA, WidgetKind.CAMERA)

/** O app de um atalho na lista atual de apps; null se foi desinstalado. */
internal fun matchApp(apps: List<AppEntry>, shortcut: AppShortcut): AppEntry? = findApp(apps, shortcut)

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
 * Painel lateral de atalhos: cabeçalho com hora, data, tempo e conexão; seções com nome e
 * formato próprios (cartões, lista, ícones ou grandes), em sequência ou em abas. Os itens podem
 * ser entidades do Home Assistant (desenhadas com o widget do tipo, com os mesmos toques), apps,
 * páginas, perfis e ações da central. "Personalizar" edita tudo isso e a aparência da seta.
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
    host: SidePanelHost = NoSidePanelHost,
) {
    val c = LauncherTheme.colors
    var mode by remember { mutableStateOf<SideMode>(if (startEditing) SideMode.Edit else SideMode.View) }
    val right = settings.side == HandleSide.RIGHT
    val ctx = PanelContext(apps, loadIcon, host, settings.closeAfterAction, onClose, onLaunchApp)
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
                .width(min(settings.panelWidth.dp.dp, maxWidth * 0.92f))
                .fillMaxHeight()
                .pointerInput(Unit) { detectTapGestures { } },
            backgroundAlpha = 0.96f,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (mode == SideMode.View) "Atalhos" else "Personalizar",
                        style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f),
                    )
                    when (mode) {
                        SideMode.View -> PillButton("Personalizar", onClick = { onCustomize { mode = SideMode.Edit } }, icon = Icons.Filled.Tune, style = PillStyle.TONAL)
                        SideMode.Edit -> PillButton("Concluir", onClick = { mode = SideMode.View }, style = PillStyle.TONAL)
                        else -> Unit
                    }
                    Spacer(Modifier.width(8.dp))
                    IconCircleButton(Icons.Filled.Close, "Fechar", onClose, size = 40.dp)
                }
                HorizontalDivider(thickness = 0.5.dp, color = c.cardBorder)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
                    when (val m = mode) {
                        SideMode.View -> PanelView(settings, ctx, onAdd = { onCustomize { mode = SideMode.Edit } })
                        SideMode.Edit -> EditContent(settings, ctx, onUpdate, onPick = { mode = it }, appDrawerEnabled = appDrawerEnabled)
                        is SideMode.PickEntity -> EntityPicker(
                            "Atalho: escolha a entidade", SHORTCUT_DOMAINS, current = null,
                            onPick = { id ->
                                onUpdate { it.addToSection(m.sectionId, EntityShortcut(DefaultLayouts.newId(), id)) }
                                mode = SideMode.Edit
                            },
                            onBack = { mode = SideMode.Edit },
                        )
                        is SideMode.PickApp -> AppPicker(
                            apps, loadIcon,
                            exclude = { app ->
                                settings.effectiveSections.firstOrNull { it.id == m.sectionId }?.items.orEmpty()
                                    .any { it is AppShortcut && matchApp(listOf(app), it) != null }
                            },
                            onPick = { app ->
                                onUpdate {
                                    it.addToSection(m.sectionId, AppShortcut(DefaultLayouts.newId(), app.packageName, app.component.className, app.label, app.userSerial))
                                }
                                mode = SideMode.Edit
                            },
                            onBack = { mode = SideMode.Edit },
                        )
                        is SideMode.PickPage -> TargetPicker(
                            "Atalho para uma página", host.pages, "Sem páginas no perfil atual.",
                            iconFor = { Icons.Filled.Dashboard },
                            onPick = { page -> onUpdate { it.addToSection(m.sectionId, PageShortcut(DefaultLayouts.newId(), page.id)) }; mode = SideMode.Edit },
                            onBack = { mode = SideMode.Edit },
                        )
                        is SideMode.PickProfile -> TargetPicker(
                            "Atalho para um perfil", host.profiles, "Nenhum perfil.",
                            iconFor = { Icons.Filled.SwitchAccount },
                            onPick = { profile -> onUpdate { it.addToSection(m.sectionId, ProfileShortcut(DefaultLayouts.newId(), profile.id)) }; mode = SideMode.Edit },
                            onBack = { mode = SideMode.Edit },
                        )
                        is SideMode.PickAction -> TargetPicker(
                            "Ação da central", PanelAction.entries.map { NamedTarget(it.name, it.label) }, "",
                            iconFor = { actionIcon(PanelAction.valueOf(it.id)) },
                            onPick = { a -> onUpdate { it.addToSection(m.sectionId, ActionShortcut(DefaultLayouts.newId(), PanelAction.valueOf(a.id))) }; mode = SideMode.Edit },
                            onBack = { mode = SideMode.Edit },
                        )
                        SideMode.PickHeaderWeather -> EntityPicker(
                            "Tempo no cabeçalho", setOf("weather"), current = settings.headerWeatherEntityId,
                            onPick = { id -> onUpdate { it.copy(headerWeatherEntityId = id) }; mode = SideMode.Edit },
                            onBack = { mode = SideMode.Edit },
                        )
                    }
                }
            }
        }
    }
}

/** Dependências dos itens, para não passar a mesma lista de parâmetros adiante. */
private class PanelContext(
    val apps: List<AppEntry>,
    val loadIcon: (AppEntry, Int) -> Bitmap?,
    val host: SidePanelHost,
    val closeAfterAction: Boolean,
    val close: () -> Unit,
    val launchApp: (AppEntry) -> Unit,
) {
    fun afterNavigation() {
        if (closeAfterAction) close()
    }
}

// ------------------------------------------------------------------ visualizar

@Composable
private fun PanelView(settings: SideHandleSettings, ctx: PanelContext, onAdd: () -> Unit) {
    val c = LauncherTheme.colors
    if (settings.showHeader) PanelHeader(settings.headerWeatherEntityId)
    val sections = settings.effectiveSections.filter { it.items.isNotEmpty() }
    if (sections.isEmpty()) {
        Text(
            "Nenhum atalho ainda. Adicione luzes, cenas, câmeras, apps, páginas e ações da central, organizados em seções.",
            style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
        PillButton("Adicionar atalhos", onClick = onAdd, icon = Icons.Filled.Tune, style = PillStyle.TONAL, modifier = Modifier.padding(horizontal = 20.dp))
        return
    }
    if (settings.useTabs && sections.size > 1) {
        var selected by remember { mutableStateOf(sections.first().id) }
        val current = sections.firstOrNull { it.id == selected } ?: sections.first()
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEach { s ->
                val on = s.id == current.id
                Text(
                    s.title.ifBlank { "Atalhos" },
                    style = MaterialTheme.typography.labelLarge, color = if (on) c.onAccent else c.text,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) c.accent else c.text.copy(alpha = 0.07f))
                        .clickable(role = Role.Tab) { selected = s.id }.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
        SectionView(current, ctx, showTitle = false)
    } else {
        sections.forEach { SectionView(it, ctx, showTitle = it.title.isNotBlank()) }
    }
}

/** Hora grande, data, tempo (opcional) e o estado da conexão com a casa. */
@Composable
private fun PanelHeader(weatherEntityId: String?) {
    val c = LauncherTheme.colors
    val env = LocalWidgetEnvironment.current
    val now by rememberNow(TickPrecision.MINUTE)
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val ha by env.haState.collectAsStateWithLifecycle()
    val time = if (is24) "%02d:%02d".format(now.hour, now.minute) else "%d:%02d %s".format((now.hour + 11) % 12 + 1, now.minute, if (now.hour < 12) "AM" else "PM")
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(time, style = MaterialTheme.typography.displaySmall, color = c.text, maxLines = 1)
                Text(formatDate(now, DateStyle.LONG), style = MaterialTheme.typography.bodyMedium, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (weatherEntityId != null) {
                // O chip usa o estilo de widget (fonte e escala); aqui, o do tema, sem cartão.
                WidgetContainer(WidgetStyle(showBackground = false, paddingDp = 0f), Modifier.width(120.dp).height(44.dp)) {
                    WeatherChip(weatherEntityId, Modifier.fillMaxSize(), c.text, Alignment.CenterEnd)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val (level, label) = when (ha) {
            is HaConnectionState.Connected -> c.success to "Casa conectada"
            is HaConnectionState.Connecting -> c.accent to "Conectando à casa…"
            HaConnectionState.NotConfigured -> c.textMuted to "Home Assistant não configurado"
            is HaConnectionState.AuthFailed -> c.danger to "Acesso negado pelo Home Assistant"
            is HaConnectionState.Disconnected -> c.warning to "Sem conexão com a casa"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(level, pulsing = ha is HaConnectionState.Connecting, size = 8.dp)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
    }
}

@Composable
private fun SectionView(section: ShortcutSection, ctx: PanelContext, showTitle: Boolean) {
    val c = LauncherTheme.colors
    if (showTitle) {
        Text(
            section.title.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 2.dp),
        )
    }
    when (section.layout) {
        SectionLayout.GRID -> CardGrid(section.items, ctx, large = false)
        SectionLayout.LARGE -> CardGrid(section.items, ctx, large = true)
        SectionLayout.LIST -> ItemList(section.items, ctx)
        SectionLayout.ICONS -> IconGrid(section.items, ctx)
    }
}

/** Cartões: entidades com o widget do tipo; largos (tempo, clima, mídia, câmera) na linha toda. */
@Composable
private fun CardGrid(items: List<Shortcut>, ctx: PanelContext, large: Boolean) {
    fun wide(item: Shortcut) = large || (item is EntityShortcut && WidgetCatalog.kindForDomain(item.entityId.substringBefore('.')) in WIDE_KINDS)
    // Linhas na ordem escolhida: itens largos ocupam a linha toda; os demais, em pares.
    val rows = buildList {
        var pending: Shortcut? = null
        for (item in items) {
            if (wide(item)) {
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
                    val modifier = Modifier.weight(1f).height(cardHeight(item, large))
                    if (item is EntityShortcut) EntityCard(item, modifier) else ItemCard(rememberItem(item, ctx), ctx, modifier)
                }
                if (row.size == 1 && !wide(row[0])) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun cardHeight(item: Shortcut, large: Boolean): Dp {
    val kind = (item as? EntityShortcut)?.let { WidgetCatalog.kindForDomain(it.entityId.substringBefore('.')) }
    return when {
        kind == WidgetKind.CAMERA -> if (large) 240.dp else 190.dp
        kind == WidgetKind.WEATHER -> if (large) 180.dp else 156.dp
        kind == WidgetKind.CLIMATE -> if (large) 150.dp else 116.dp
        kind == WidgetKind.MEDIA -> if (large) 120.dp else 92.dp
        item !is EntityShortcut -> if (large) 84.dp else 110.dp
        else -> if (large) 132.dp else 124.dp
    }
}

private val TILE_STYLE = WidgetStyle(paddingDp = 12f)

@Composable
private fun EntityCard(item: EntityShortcut, modifier: Modifier) {
    val kind = WidgetCatalog.kindForDomain(item.entityId.substringBefore('.'))
    if (kind == null) {
        // Tipo sem widget (não deveria acontecer: o seletor só oferece tipos suportados).
        TapCard(TILE_STYLE, onTap = null, modifier = modifier.alpha(0.55f)) {
            Text(item.title ?: item.entityId, color = LauncherTheme.colors.text)
        }
        return
    }
    val spec = remember(item) {
        val base = WidgetCatalog.defaultSpec(kind, item.entityId)
        if (base is EntityWidgetSpec) base.withTitle(item.title) else base
    }
    SpecView(spec, WidgetCatalog.defaultStyle(kind).copy(paddingDp = 12f), modifier)
}

/** Como um item aparece fora do formato de widget (lista, ícones, cartões de navegação). */
private class ItemView(
    val title: String,
    val subtitle: String?,
    val icon: ImageVector?,
    val app: AppEntry?,
    val active: Boolean,
    val missing: Boolean,
    val onTap: (() -> Unit)?,
    val onLongPress: (() -> Unit)? = null,
)

@Composable
private fun rememberItem(item: Shortcut, ctx: PanelContext): ItemView {
    val env = LocalWidgetEnvironment.current
    return when (item) {
        is EntityShortcut -> {
            val entity = rememberEntity(item.entityId)
            val domain = item.entityId.substringBefore('.')
            ItemView(
                title = item.title ?: entity?.friendlyName ?: item.entityId,
                subtitle = entity?.let { if (domain == "sensor" || domain == "binary_sensor") EntityFormatting.sensor(it, null) else EntityFormatting.state(it) } ?: "Não encontrada",
                icon = EntityIcons.forEntity(domain, entity?.deviceClass),
                app = null,
                active = entity?.isOn == true,
                missing = entity == null,
                onTap = entity?.let { entityTapAction(it, env) },
                onLongPress = entity?.let { { env.openControls(it.entityId) } },
            )
        }
        is AppShortcut -> {
            val app = matchApp(ctx.apps, item)
            ItemView(
                app?.label ?: item.label, if (app == null) "Não instalado" else if (app.isWorkProfile) "Trabalho" else null,
                if (app == null) Icons.Filled.Apps else null, app, active = false, missing = app == null,
                onTap = app?.let { { ctx.launchApp(it); ctx.afterNavigation() } },
            )
        }
        is PageShortcut -> {
            val page = ctx.host.pages.firstOrNull { it.id == item.pageId }
            ItemView(
                page?.name ?: "Página", if (page == null) "Não existe neste perfil" else "Página",
                Icons.Filled.Dashboard, null, active = false, missing = page == null,
                onTap = page?.let { { ctx.host.goToPage(it.id); ctx.afterNavigation() } },
            )
        }
        is ProfileShortcut -> {
            val profile = ctx.host.profiles.firstOrNull { it.id == item.profileId }
            val current = item.profileId == ctx.host.activeProfileId
            ItemView(
                profile?.name ?: "Perfil", when { profile == null -> "Não existe mais"; current -> "Perfil atual"; else -> "Perfil" },
                Icons.Filled.SwitchAccount, null, active = current, missing = profile == null,
                onTap = profile?.takeIf { !current }?.let { { ctx.host.switchProfile(it.id); ctx.afterNavigation() } },
            )
        }
        is ActionShortcut -> {
            val toggle = item.action == PanelAction.NIGHT_MODE
            ItemView(
                item.action.label, if (toggle) (if (ctx.host.nightMode) "Ligado" else "Desligado") else null,
                actionIcon(item.action), null, active = toggle && ctx.host.nightMode, missing = false,
                // O modo noturno é um liga/desliga: o painel continua aberto para ver o resultado.
                onTap = { ctx.host.run(item.action); if (!toggle) ctx.afterNavigation() },
            )
        }
    }
}

internal fun actionIcon(action: PanelAction): ImageVector = when (action) {
    PanelAction.QUICK_PANEL -> Icons.Filled.Tune
    PanelAction.CAMERAS -> Icons.Filled.Videocam
    PanelAction.NIGHT_MODE -> Icons.Filled.Bedtime
    PanelAction.SCREENSAVER -> Icons.Filled.DarkMode
    PanelAction.LOCK -> Icons.Filled.Lock
    PanelAction.FIRST_PAGE -> Icons.Filled.Home
    PanelAction.EDIT -> Icons.Filled.Edit
    PanelAction.SETTINGS -> Icons.Filled.Settings
    PanelAction.RECONNECT -> Icons.Filled.Sync
}

@Composable
private fun ItemIcon(view: ItemView, size: Dp, ctx: PanelContext) {
    val c = LauncherTheme.colors
    val app = view.app
    if (app != null) {
        AppIcon(app, size, ctx.loadIcon)
    } else {
        Box(
            Modifier.size(size).background(if (view.active) c.accent.copy(alpha = 0.22f) else c.text.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(view.icon ?: Icons.Filled.TouchApp, null, tint = if (view.active) c.accent else c.text.copy(alpha = 0.85f), modifier = Modifier.size(size * 0.54f))
        }
    }
}

/** Cartão para apps, páginas, perfis e ações (formatos "cartões" e "grandes"). */
@Composable
private fun ItemCard(view: ItemView, ctx: PanelContext, modifier: Modifier) {
    val c = LauncherTheme.colors
    TapCard(TILE_STYLE, onTap = view.onTap, modifier = modifier.alpha(if (view.missing) 0.5f else 1f)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight * 2.2f
            if (wide) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(view, 44.dp, ctx)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(view.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        view.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1) }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    ItemIcon(view, 44.dp, ctx)
                    Spacer(Modifier.height(8.dp))
                    Text(view.title, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    view.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1) }
                }
            }
        }
    }
}

/** Lista compacta: ícone, nome e estado; toque aciona, toque longo abre os controles. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemList(items: List<Shortcut>, ctx: PanelContext) {
    val c = LauncherTheme.colors
    GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), backgroundAlpha = 0.5f, contentPadding = PaddingValues(vertical = 4.dp)) {
        Column {
            items.forEachIndexed { i, item ->
                if (i > 0) RowDivider()
                val view = rememberItem(item, ctx)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(enabled = view.onTap != null || view.onLongPress != null, onClick = { view.onTap?.invoke() }, onLongClick = view.onLongPress)
                        .alpha(if (view.missing) 0.5f else 1f)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ItemIcon(view, 36.dp, ctx)
                    Spacer(Modifier.width(12.dp))
                    Text(view.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    view.subtitle?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = if (view.active) c.accent else c.textMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Ícones redondos, quatro por linha, com o nome embaixo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IconGrid(items: List<Shortcut>, ctx: PanelContext) {
    val c = LauncherTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    val view = rememberItem(item, ctx)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(enabled = view.onTap != null || view.onLongPress != null, onClick = { view.onTap?.invoke() }, onLongClick = view.onLongPress)
                            .alpha(if (view.missing) 0.5f else 1f)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ItemIcon(view, 52.dp, ctx)
                        Spacer(Modifier.height(6.dp))
                        Text(view.title, style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ------------------------------------------------------------------ personalizar

@Composable
private fun EditContent(
    settings: SideHandleSettings,
    ctx: PanelContext,
    onUpdate: ((SideHandleSettings) -> SideHandleSettings) -> Unit,
    onPick: (SideMode) -> Unit,
    appDrawerEnabled: Boolean,
) {
    val actions = HandleAction.entries.filter { it != HandleAction.APPS || appDrawerEnabled }
    var expanded by remember { mutableStateOf(settings.effectiveSections.firstOrNull()?.id) }

    PanelSection("Painel")
    SwitchRow("Cabeçalho", settings.showHeader, { v -> onUpdate { it.copy(showHeader = v) } }, subtitle = "Hora, data e estado da conexão com a casa")
    if (settings.showHeader) {
        val weather = settings.headerWeatherEntityId?.let { rememberEntity(it) }
        SettingsRow(
            "Tempo no cabeçalho",
            subtitle = when {
                settings.headerWeatherEntityId == null -> "Desligado · toque para escolher"
                weather != null -> weather.friendlyName
                else -> "${settings.headerWeatherEntityId} · não encontrada"
            },
            icon = Icons.Filled.Cloud, onClick = { onPick(SideMode.PickHeaderWeather) },
        )
        if (settings.headerWeatherEntityId != null) {
            PillButton(
                "Tirar o tempo", onClick = { onUpdate { it.copy(headerWeatherEntityId = null) } }, style = PillStyle.OUTLINE,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
    }
    ChoiceRow("Largura", PanelWidth.entries, settings.panelWidth, { it.label }, { v -> onUpdate { it.copy(panelWidth = v) } })
    SwitchRow("Seções em abas", settings.useTabs, { v -> onUpdate { it.copy(useTabs = v) } }, subtitle = "Uma seção por vez, escolhida no topo do painel")
    SwitchRow(
        "Fechar ao abrir", settings.closeAfterAction, { v -> onUpdate { it.copy(closeAfterAction = v) } },
        subtitle = "Depois de abrir um app, uma página, um perfil ou uma ação. Entidades mantêm o painel aberto.",
    )

    PanelSection("Seções")
    val sections = settings.effectiveSections
    sections.forEachIndexed { index, section ->
        if (index > 0) RowDivider()
        SectionEditor(
            section, index, sections.size, expanded == section.id, ctx,
            onToggle = { expanded = if (expanded == section.id) null else section.id },
            onUpdate = onUpdate, onPick = onPick,
        )
    }
    PillButton(
        "Nova seção", icon = Icons.Filled.Add, style = PillStyle.TONAL,
        onClick = {
            val id = DefaultLayouts.newId()
            onUpdate { it.addSection(ShortcutSection(id, "Seção ${it.effectiveSections.size + 1}")) }
            expanded = id
        },
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )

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

@Composable
private fun SectionEditor(
    section: ShortcutSection,
    index: Int,
    count: Int,
    expanded: Boolean,
    ctx: PanelContext,
    onToggle: () -> Unit,
    onUpdate: ((SideHandleSettings) -> SideHandleSettings) -> Unit,
    onPick: (SideMode) -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsRow(
        section.title.ifBlank { "Sem título" },
        subtitle = "${section.items.size} ${if (section.items.size == 1) "atalho" else "atalhos"} · ${section.layout.label.lowercase()}",
        onClick = onToggle, showChevron = false,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconCircleButton(Icons.Filled.ArrowUpward, "Subir seção", { onUpdate { it.moveSection(section.id, -1) } }, size = 34.dp, enabled = index > 0)
                IconCircleButton(Icons.Filled.ArrowDownward, "Descer seção", { onUpdate { it.moveSection(section.id, 1) } }, size = 34.dp, enabled = index < count - 1)
                IconCircleButton(Icons.Filled.DeleteOutline, "Excluir seção", { onUpdate { it.removeSection(section.id) } }, size = 34.dp)
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = c.textMuted)
            }
        },
    )
    if (!expanded) return
    Column(Modifier.fillMaxWidth().padding(start = 12.dp)) {
        var title by remember(section.id) { mutableStateOf(section.title) }
        LaunchedEffect(section.title) { if (section.title != title) title = section.title }
        LabeledTextField(
            "Nome da seção", title, { title = it; onUpdate { s -> s.renameSection(section.id, it) } },
            placeholder = "Ex.: Favoritos, Sala, Cenas", modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        ChoiceRow("Formato", SectionLayout.entries, section.layout, { it.label }, { v -> onUpdate { it.setSectionLayout(section.id, v) } })
        section.items.forEachIndexed { i, item ->
            ItemEditRow(
                item, i, section.items.size, ctx,
                onMove = { d -> onUpdate { it.moveInSection(section.id, item.id, d) } },
                onRemove = { onUpdate { it.removeFromSection(section.id, item.id) } },
            )
        }
        Text(
            "Adicionar a esta seção", style = MaterialTheme.typography.labelMedium, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 4.dp),
        )
        listOf(
            "Dispositivo" to SideMode.PickEntity(section.id), "App" to SideMode.PickApp(section.id),
            "Página" to SideMode.PickPage(section.id), "Perfil" to SideMode.PickProfile(section.id),
            "Ação" to SideMode.PickAction(section.id),
        ).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, mode) ->
                    PillButton(label, onClick = { onPick(mode) }, icon = Icons.Filled.Add, style = PillStyle.TONAL, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ItemEditRow(item: Shortcut, index: Int, count: Int, ctx: PanelContext, onMove: (Int) -> Unit, onRemove: () -> Unit) {
    val c = LauncherTheme.colors
    val view = rememberItem(item, ctx)
    val kind = when (item) {
        is EntityShortcut -> item.entityId
        is AppShortcut -> "App"
        is PageShortcut -> "Página"
        is ProfileShortcut -> "Perfil"
        is ActionShortcut -> "Ação da central"
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        ItemIcon(view, 30.dp, ctx)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(view.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (view.missing) "$kind · não encontrado" else kind, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconCircleButton(Icons.Filled.ArrowUpward, "Mover para cima", { onMove(-1) }, size = 32.dp, enabled = index > 0)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.ArrowDownward, "Mover para baixo", { onMove(1) }, size = 32.dp, enabled = index < count - 1)
        Spacer(Modifier.width(4.dp))
        IconCircleButton(Icons.Filled.DeleteOutline, "Remover atalho", onRemove, size = 32.dp)
    }
}

/** Lista simples para escolher uma página, um perfil ou uma ação. */
@Composable
private fun TargetPicker(
    title: String,
    targets: List<NamedTarget>,
    empty: String,
    iconFor: (NamedTarget) -> ImageVector,
    onPick: (NamedTarget) -> Unit,
    onBack: () -> Unit,
) {
    val c = LauncherTheme.colors
    SettingsRow("Voltar", subtitle = title, icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack, showChevron = false)
    RowDivider()
    if (targets.isEmpty()) {
        Text(empty, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    }
    targets.forEachIndexed { i, t ->
        if (i > 0) RowDivider()
        SettingsRow(t.name, icon = iconFor(t), onClick = { onPick(t) }, showChevron = false)
    }
}

@Composable
private fun CommitSlider(title: String, stored: Float, range: ClosedFloatingPointRange<Float>, label: (Float) -> String, onCommit: (Float) -> Unit) {
    var local by remember { mutableFloatStateOf(stored) }
    LaunchedEffect(stored) { local = stored }
    SliderRow(title, local, { local = it }, valueRange = range, valueLabel = label, onValueChangeFinished = { onCommit(local) })
}
