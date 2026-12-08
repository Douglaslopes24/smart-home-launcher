package br.smarthome.launcher.feature.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.data.PinCheck
import br.smarthome.launcher.data.SystemScreen
import br.smarthome.launcher.data.SystemScreens
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PinDialog
import br.smarthome.launcher.designsystem.WallpaperBackground
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.designsystem.rememberSecondsLeft
import br.smarthome.launcher.feature.launcher.alerts.AlertOverlay
import br.smarthome.launcher.feature.launcher.alerts.AlertOverlayActions
import br.smarthome.launcher.feature.launcher.camera.CameraCenter
import br.smarthome.launcher.feature.launcher.camera.CameraViewer
import br.smarthome.launcher.feature.launcher.controls.EntityControlsSheet
import br.smarthome.launcher.feature.launcher.drawer.AppDrawer
import br.smarthome.launcher.feature.launcher.editor.EditableCanvas
import br.smarthome.launcher.feature.launcher.editor.EditorActions
import br.smarthome.launcher.feature.launcher.editor.EditorChrome
import br.smarthome.launcher.feature.launcher.editor.EditorChromeState
import br.smarthome.launcher.feature.launcher.editor.EditorMessage
import br.smarthome.launcher.feature.launcher.editor.EditorPanel
import br.smarthome.launcher.feature.launcher.editor.EditorViewModel
import br.smarthome.launcher.feature.launcher.panels.LockState
import br.smarthome.launcher.feature.launcher.panels.NamedTarget
import br.smarthome.launcher.feature.launcher.panels.QuickPanel
import br.smarthome.launcher.feature.launcher.panels.QuickPanelActions
import br.smarthome.launcher.feature.launcher.panels.QuickPanelState
import br.smarthome.launcher.feature.launcher.panels.SideHandle
import br.smarthome.launcher.feature.launcher.panels.SidePanel
import br.smarthome.launcher.feature.launcher.panels.SidePanelHost
import br.smarthome.launcher.feature.launcher.panels.sidePanelTransitions
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.feature.launcher.widgets.TickPrecision
import br.smarthome.launcher.feature.launcher.widgets.orientationOf
import br.smarthome.launcher.feature.launcher.widgets.rememberNow
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertAction
import br.smarthome.launcher.model.AlertSettings
import br.smarthome.launcher.model.CameraSettings
import br.smarthome.launcher.model.DisplaySettings
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.HandleAction
import br.smarthome.launcher.model.OledProtection
import br.smarthome.launcher.model.PanelAction
import br.smarthome.launcher.model.PixelShift
import br.smarthome.launcher.model.ProtectedAction
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.Screensaver as ScreensaverMotion
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.ThemeMode
import br.smarthome.launcher.model.WallpaperKind
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Tela inicial. Gestos:
 * - deslizar para cima: gaveta de apps;
 * - deslizar para os lados: páginas;
 * - toque longo: menu da tela inicial (apps, editar, configurações).
 *
 * No modo de edição os gestos acima ficam desligados: a página atual vira um canvas editável
 * e a navegação entre páginas passa a ser pelos botões do editor.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    editor: EditorViewModel,
    homePressed: Flow<Unit>,
    onOpenSettings: () -> Unit,
    onOpenHomeAssistantSettings: () -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val draft by editor.draft.collectAsStateWithLifecycle()
    val editing by editor.editing.collectAsStateWithLifecycle()
    val selectedId by editor.selectedId.collectAsStateWithLifecycle()
    val history by editor.history.collectAsStateWithLifecycle()
    val prefs by editor.prefs.collectAsStateWithLifecycle()
    val ui = state
    if (ui == null) {
        Box(Modifier.fillMaxSize().launcherBackground(LauncherTheme.colors))
        return
    }
    // Durante a edição (e até a gravação terminar) a tela mostra o rascunho.
    val pages = (draft?.activeProfile ?: ui.profile).pages
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf(EditorPanel.NONE) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<EditorMessage?>(null) }
    var pendingPage by remember { mutableStateOf<Int?>(null) }
    var controlsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var quickOpen by rememberSaveable { mutableStateOf(false) }
    var cameraCenterOpen by rememberSaveable { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var pinRequest by remember { mutableStateOf<PinRequest?>(null) }
    val security by viewModel.securitySettings.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val effectiveDisplay by viewModel.effectiveDisplay.collectAsStateWithLifecycle()
    val profileList by viewModel.profiles.collectAsStateWithLifecycle()

    /** Executa [block] direto ou depois do PIN, conforme o modo bloqueado. */
    fun guarded(action: ProtectedAction, block: () -> Unit) {
        if (viewModel.needsPin(action)) pinRequest = PinRequest(action, block) else block()
    }
    var sideOpen by rememberSaveable { mutableStateOf(false) }
    val appSettings by viewModel.settings.collectAsStateWithLifecycle()
    val sideHandle = appSettings?.sideHandle ?: SideHandleSettings()
    val drawerEnabled = appSettings?.launcher?.appDrawerEnabled == true
    val context = LocalContext.current
    var toast by remember { mutableStateOf<String?>(null) }

    fun closeEditor() {
        panel = EditorPanel.NONE
        preview = false
        message = null
        editor.exit()
    }

    LaunchedEffect(homePressed) {
        homePressed.collect {
            if (editor.editing.value) {
                closeEditor()
                return@collect
            }
            // Botão Home com o launcher já aberto: fecha o que estiver por cima e volta à 1ª página.
            val somethingOpen = drawerOpen || menuOpen || controlsFor != null || quickOpen || sideOpen || cameraCenterOpen || viewer != null
            if (!somethingOpen) scope.launch { pagerState.animateScrollToPage(0) }
            drawerOpen = false
            menuOpen = false
            controlsFor = null
            quickOpen = false
            sideOpen = false
            cameraCenterOpen = false
            viewer = null
        }
    }
    // Saiu do app no meio da edição: grava já, sem esperar o salvamento automático.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { editor.flush() }
    // Voltar fecha o que estiver por cima, um de cada vez (o mais alto primeiro).
    BackHandler(enabled = drawerOpen || menuOpen || controlsFor != null || quickOpen || sideOpen || cameraCenterOpen || viewer != null) {
        when {
            viewer != null -> viewer = null
            controlsFor != null -> controlsFor = null
            menuOpen -> menuOpen = false
            cameraCenterOpen && controlsFor == null -> cameraCenterOpen = false
            drawerOpen -> drawerOpen = false
            sideOpen -> sideOpen = false
            else -> quickOpen = false
        }
    }
    // Alertas: "voltar" fecha o da vez (declarado depois dos outros, tem precedência).
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    BackHandler(enabled = alerts.isNotEmpty()) { alerts.firstOrNull()?.let { viewModel.dismissAlert(it.alert.id) } }
    BackHandler(enabled = pinRequest != null) { pinRequest = null }
    // Tela escura (brilho inteligente): um alerta acende a tela para ser visto.
    LaunchedEffect(alerts.isNotEmpty(), effectiveDisplay.dark) {
        if (alerts.isNotEmpty() && effectiveDisplay.dark) viewModel.wakeScreen()
    }

    fun toggleLock() {
        when {
            !hasPin -> guarded(ProtectedAction.SETTINGS) { quickOpen = false; onOpenSecuritySettings() }
            security.locked -> guarded(ProtectedAction.UNLOCK) { scope.launch { viewModel.unlock() } }
            else -> viewModel.lockNow()
        }
    }

    /** "Retornar ao launcher do Android": libera, solta a fixação e abre a escolha de tela inicial. */
    fun exitToSystemLauncher() = guarded(ProtectedAction.EXIT) {
        scope.launch {
            viewModel.unlock()
            delay(400) // a atividade solta a fixação de tela ao ver o desbloqueio
            SystemScreens.open(context, SystemScreen.HOME_APP)
        }
    }

    fun runHandleAction(action: HandleAction) {
        when (action) {
            HandleAction.SHORTCUTS -> sideOpen = true
            HandleAction.QUICK_PANEL -> quickOpen = true
            // Sem a gaveta (padrão), "apps" abre os atalhos, onde ficam os apps escolhidos.
            HandleAction.APPS -> if (drawerEnabled) guarded(ProtectedAction.APPS) { drawerOpen = true } else sideOpen = true
            HandleAction.CAMERAS -> cameraCenterOpen = true
            HandleAction.NONE -> Unit
        }
    }
    // Falhas ao acionar dispositivos aparecem num aviso curto.
    LaunchedEffect(viewModel) { viewModel.messages.collect { toast = it } }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(4_500)
            toast = null
        }
    }
    BackHandler(enabled = editing) {
        when {
            panel != EditorPanel.NONE -> panel = EditorPanel.NONE
            preview -> preview = false
            selectedId != null -> editor.select(null)
            else -> closeEditor()
        }
    }
    // Navegação pedida pelo editor (nova página, página movida): espera a página existir no pager.
    LaunchedEffect(pendingPage, pages.size) {
        val target = pendingPage ?: return@LaunchedEffect
        if (target in pages.indices) {
            pagerState.animateScrollToPage(target)
            pendingPage = null
        }
    }
    LaunchedEffect(pagerState.currentPage) { if (editor.editing.value) editor.select(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(4_000)
            message = null
        }
    }

    // Proteção OLED: deslocamento em ciclo e protetor de tela depois de um tempo sem toque.
    val oled = appSettings?.oled ?: OledProtection()
    val minuteNow = rememberNow(TickPrecision.MINUTE)
    val shift by remember(oled.pixelShift, oled.shiftMinutes) {
        derivedStateOf {
            if (!oled.pixelShift) 0 to 0 else PixelShift.offsetAt(minuteNow.value.toInstant().toEpochMilli(), oled.shiftMinutes)
        }
    }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var saverOn by remember { mutableStateOf(false) }
    /** Protetor ligado na hora pelo atalho do painel (não depende do tempo sem toque). */
    var manualSaver by remember { mutableStateOf(false) }
    val saverBlocked = editing || viewer != null || cameraCenterOpen || alerts.isNotEmpty() || pinRequest != null
    LaunchedEffect(lastTouch, oled.screensaver, oled.screensaverAfterMinutes, saverBlocked) {
        saverOn = false
        if (!oled.screensaver || saverBlocked) return@LaunchedEffect
        delay(oled.screensaverAfterMinutes * 60_000L)
        saverOn = true
    }

    val currentPage = pages.getOrNull(pagerState.currentPage)
    val selected = currentPage?.widgets?.firstOrNull { it.id == selectedId }

    // Fundo do perfil, trocando sozinho nos horários configurados. derivedStateOf: a tela só
    // recompõe quando o fundo muda, não a cada minuto.
    val now = rememberNow(TickPrecision.MINUTE)
    val wallpaperSettings = (draft?.activeProfile ?: ui.profile).wallpaper
    val wallpaper by remember(wallpaperSettings) {
        derivedStateOf { now.value.let { wallpaperSettings.activeAt(it.hour * 60 + it.minute) } }
    }
    val wallpaperImage by produceState<ImageBitmap?>(null, wallpaper.kind, wallpaper.imageFile) {
        value = wallpaper.imageFile?.takeIf { wallpaper.kind == WallpaperKind.IMAGE }?.let { viewModel.loadWallpaper(it) }
    }

    fun openTarget(target: String) {
        val t = target.trim()
        when {
            t.startsWith("page:") -> t.removePrefix("page:").trim().toIntOrNull()?.let { n ->
                scope.launch { pagerState.animateScrollToPage((n - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0))) }
            }
            t == "panel:quick" -> quickOpen = true
            t == "panel:shortcuts" -> sideOpen = true
            t.startsWith("camera.") -> viewer = listOf(t) to 0
            t == "panel:cameras" -> cameraCenterOpen = true
            '.' in t -> controlsFor = t.removePrefix("entity:")
        }
    }
    // Abre o que o alerta pediu, uma vez por alerta.
    val openedForAlert = remember { mutableSetOf<String>() }
    val topAlert = alerts.firstOrNull()?.alert
    LaunchedEffect(topAlert?.id) {
        val alert = topAlert ?: return@LaunchedEffect
        val target = alert.open ?: return@LaunchedEffect
        if (openedForAlert.add(alert.id)) openTarget(target)
    }

    val environment = remember(viewModel) {
        HomeWidgetEnvironment(
            viewModel,
            openHaSettings = { guarded(ProtectedAction.SETTINGS) { onOpenHomeAssistantSettings() } },
            showControls = { controlsFor = it },
            showCamera = { viewer = listOf(it) to 0 },
            openApp = { app -> guarded(ProtectedAction.APPS) { viewModel.launch(app, null) } },
        )
    }
    CompositionLocalProvider(LocalWidgetEnvironment provides environment) {
        val c = LauncherTheme.colors
        val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
        val swipeDownOpensPanel by rememberUpdatedState(ui.behavior.swipeDownQuickPanel)
        WallpaperBackground(wallpaper, wallpaperImage, Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    // Qualquer toque conta como uso (para o protetor de tela), sem atrapalhar os gestos.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                lastTouch = System.currentTimeMillis()
                            }
                        }
                    }
                    .then(
                        if (editing) Modifier else Modifier
                            .pointerInput(Unit) { detectTapGestures(onLongPress = { menuOpen = true }) }
                            .pointerInput(Unit) {
                                var total = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { total = 0f },
                                    onDragEnd = {
                                        when {
                                            total < -swipeThreshold && drawerEnabled -> guarded(ProtectedAction.APPS) { drawerOpen = true }
                                            total > swipeThreshold && swipeDownOpensPanel -> quickOpen = true
                                        }
                                    },
                                ) { change, dy ->
                                    total += dy
                                    change.consume()
                                }
                            },
                    ),
            ) {
                val orientation = orientationOf(maxWidth, maxHeight)
                // A página ignora o teclado (senão os widgets se reorganizariam ao digitar no editor);
                // as barras do editor sobem com ele.
                val canvasInsets = if (ui.behavior.immersive) WindowInsets(0) else WindowInsets.systemBars.union(WindowInsets.displayCutout)
                val chromeInsets = if (ui.behavior.immersive) WindowInsets(0) else WindowInsets.safeDrawing
                HorizontalPager(
                    state = pagerState,
                    key = { pages.getOrNull(it)?.id ?: it },
                    userScrollEnabled = !editing,
                    modifier = Modifier.fillMaxSize().windowInsetsPadding(canvasInsets).offset(shift.first.dp, shift.second.dp),
                ) { index ->
                    val page = pages.getOrNull(index) ?: return@HorizontalPager
                    if (editing && !preview && index == pagerState.currentPage) {
                        EditableCanvas(
                            page = page,
                            selectedId = selectedId,
                            prefs = prefs,
                            onSelect = editor::select,
                            onCommitFrame = { widgetId, o, frame -> editor.setFrame(page.id, widgetId, o, frame) },
                            onOpenConfig = { editor.select(it); panel = EditorPanel.CONFIGURE },
                        )
                    } else {
                        PageCanvas(page)
                    }
                }

                if (!editing) {
                    Column(
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (security.locked) {
                            Icon(Icons.Filled.Lock, "Modo bloqueado", tint = c.textMuted.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.height(8.dp))
                        }
                        if (ui.behavior.showPageIndicator && pages.size > 1) {
                            PageDots(pages.size, pagerState.currentPage)
                            Spacer(Modifier.height(10.dp))
                        }
                        if (drawerEnabled && ui.behavior.showAppDrawerHandle) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClickLabel = "Abrir apps") { guarded(ProtectedAction.APPS) { drawerOpen = true } }
                                    .padding(horizontal = 22.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, "Abrir apps", tint = c.textMuted.copy(alpha = 0.8f))
                            }
                        }
                    }
                }

                if (editing && currentPage != null) {
                    val actions = object : EditorActions {
                        private val pageId = currentPage.id
                        override fun done() = closeEditor()
                        override fun undo() = editor.undo()
                        override fun redo() = editor.redo()
                        override fun setPreview(enabled: Boolean) {
                            preview = enabled
                            if (enabled) panel = EditorPanel.NONE
                        }
                        override fun goToPage(index: Int) {
                            pendingPage = index.coerceIn(0, pages.lastIndex)
                        }
                        override fun openPanel(panel: EditorPanel) = setPanel(panel)
                        override fun closePanel() = setPanel(EditorPanel.NONE)
                        override fun deselect() = editor.select(null)
                        override fun duplicate() { selected?.let { editor.duplicate(pageId, it.id) } }
                        override fun toggleHidden() { selected?.let { editor.setHidden(pageId, it.id, !it.hidden) } }
                        override fun bringToFront() { selected?.let { editor.bringToFront(pageId, it.id) } }
                        override fun sendToBack() { selected?.let { editor.sendToBack(pageId, it.id) } }
                        override fun delete() {
                            selected?.let {
                                editor.delete(pageId, it.id)
                                message = EditorMessage("Widget excluído", undoable = true)
                            }
                        }
                        override fun addWidget(kind: WidgetKind, entityId: String?) {
                            editor.addWidget(pageId, kind, entityId)
                            setPanel(EditorPanel.NONE)
                        }
                        override fun updateSpec(spec: WidgetSpec, key: String) { selected?.let { editor.setSpec(pageId, it.id, spec, key) } }
                        override fun updateStyle(style: WidgetStyle, key: String) { selected?.let { editor.setStyle(pageId, it.id, style, key) } }
                        override fun resetStyle() { selected?.let { editor.resetStyle(pageId, it.id) } }
                        override fun addPage() {
                            pendingPage = editor.addPage(pagerState.currentPage)
                        }
                        override fun renamePage(pageId: String, name: String) = editor.renamePage(pageId, name)
                        override fun movePage(pageId: String, delta: Int) {
                            val from = pages.indexOfFirst { it.id == pageId }
                            editor.movePage(pageId, delta)
                            // A página atual acompanha o movimento.
                            if (from == pagerState.currentPage) pendingPage = (from + delta).coerceIn(0, pages.lastIndex)
                        }
                        override fun removePage(pageId: String) {
                            editor.removePage(pageId)
                            message = EditorMessage("Página excluída", undoable = true)
                        }
                        override fun copyFrames(pageId: String, from: ScreenOrientation) {
                            editor.copyFrames(pageId, from)
                            message = EditorMessage(
                                if (from == ScreenOrientation.PORTRAIT) "Posições copiadas para paisagem" else "Posições copiadas para retrato",
                                undoable = true,
                            )
                        }
                        override fun updatePrefs(prefs: EditorPrefs) = editor.updatePrefs(prefs)
                        override fun messageUndo() {
                            editor.undo()
                            message = null
                        }
                        private fun setPanel(p: EditorPanel) {
                            panel = p
                        }
                    }
                    EditorChrome(
                        state = EditorChromeState(
                            pages = pages,
                            pageIndex = pagerState.currentPage,
                            orientation = orientation,
                            selected = selected,
                            history = history,
                            prefs = prefs,
                            panel = panel,
                            preview = preview,
                            message = message,
                        ),
                        actions = actions,
                        modifier = Modifier.windowInsetsPadding(chromeInsets),
                    )
                }

                if (!editing && sideHandle.enabled && !drawerOpen && !sideOpen) {
                    SideHandle(
                        sideHandle,
                        onTap = { runHandleAction(sideHandle.tapAction) },
                        onLongPress = { runHandleAction(sideHandle.longPressAction) },
                        onPull = { sideOpen = true },
                        onMove = { position -> viewModel.updateSideHandle { it.withPosition(position) } },
                        modifier = Modifier.windowInsetsPadding(canvasInsets),
                    )
                }

                AnimatedVisibility(quickOpen && !editing, enter = fadeIn(), exit = fadeOut()) {
                    val ha by viewModel.haState.collectAsStateWithLifecycle()
                    val network by viewModel.network.collectAsStateWithLifecycle()
                    val wifi by viewModel.wifi.collectAsStateWithLifecycle()
                    val bluetooth by viewModel.bluetooth.collectAsStateWithLifecycle()
                    val battery by viewModel.battery.collectAsStateWithLifecycle()
                    val powerSave by viewModel.powerSave.collectAsStateWithLifecycle()
                    val systemBrightness by viewModel.systemBrightnessState.collectAsStateWithLifecycle()
                    // A permissão de brilho do sistema é concedida fora do app: relê ao voltar.
                    var canWrite by remember { mutableStateOf(viewModel.canWriteSystemBrightness()) }
                    LifecycleResumeEffect(Unit) {
                        canWrite = viewModel.canWriteSystemBrightness()
                        onPauseOrDispose { }
                    }
                    val addresses = remember(network) { viewModel.localAddresses() }
                    val storage = remember { viewModel.storage() }
                    val panelState = QuickPanelState(
                        ha = ha, network = network, wifi = wifi, bluetooth = bluetooth, battery = battery, powerSave = powerSave,
                        display = appSettings?.display ?: DisplaySettings(), systemBrightness = systemBrightness,
                        canWriteSystemBrightness = canWrite, keepScreenOn = ui.behavior.keepScreenOn,
                        themeMode = ui.profile.theme.mode, device = viewModel.deviceInfo, addresses = addresses, storage = storage,
                        brightnessRule = effectiveDisplay.ruleName,
                        profiles = profileList, activeProfileId = ui.profile.id,
                        lock = when {
                            !hasPin -> LockState.NO_PIN
                            security.locked -> LockState.LOCKED
                            else -> LockState.UNLOCKED
                        },
                    )
                    val actions = remember(viewModel) {
                        object : QuickPanelActions {
                            override fun close() { quickOpen = false }
                            override fun reconnectHomeAssistant() = viewModel.reconnectHomeAssistant()
                            override fun openHomeAssistantSettings() = guarded(ProtectedAction.SETTINGS) { quickOpen = false; onOpenHomeAssistantSettings() }
                            override fun openSystem(screen: SystemScreen) = guarded(ProtectedAction.SYSTEM) { SystemScreens.open(context, screen) }
                            override fun previewBrightness(level: Float) = viewModel.previewBrightness(level)
                            override fun commitBrightness(level: Float) = viewModel.commitBrightness(level)
                            override fun automaticBrightness() = viewModel.automaticBrightness()
                            override fun setSystemWideBrightness(enabled: Boolean) = viewModel.setSystemWideBrightness(enabled)
                            override fun setNightMode(enabled: Boolean) = viewModel.setNightMode(enabled)
                            override fun setKeepScreenOn(enabled: Boolean) = viewModel.setKeepScreenOn(enabled)
                            override fun setThemeMode(mode: ThemeMode) = viewModel.setThemeMode(mode)
                            override fun editHome() = guarded(ProtectedAction.EDIT) { quickOpen = false; controlsFor = null; editor.enter() }
                            override fun openSettings() = guarded(ProtectedAction.SETTINGS) { quickOpen = false; onOpenSettings() }
                            override fun openWallpaper() = guarded(ProtectedAction.SETTINGS) { quickOpen = false; onOpenWallpaperSettings() }
                            override fun toggleLock() = toggleLock()
override fun switchProfile(id: String) = guarded(ProtectedAction.EDIT) { viewModel.activateProfile(id) }
                        }
                    }
                    QuickPanel(
                        panelState, actions,
                        sheetModifier = Modifier.animateEnterExit(enter = slideInVertically { -it }, exit = slideOutVertically { -it }),
                    )
                }

                AnimatedVisibility(sideOpen && !editing, enter = fadeIn(), exit = fadeOut()) {
                    val apps by viewModel.apps.collectAsStateWithLifecycle()
                    val (enter, exit) = remember(sideHandle.side, sideHandle.animation, sideHandle.position) { sidePanelTransitions(sideHandle) }
                    val panelHost = object : SidePanelHost {
                        override val pages get() = pages.map { NamedTarget(it.id, it.name) }
                        override val profiles get() = profileList.map { (id, name) -> NamedTarget(id, name) }
                        override val activeProfileId get() = ui.profile.id
                        override val nightMode get() = appSettings?.display?.nightMode == true
                        override fun goToPage(pageId: String) {
                            val index = pages.indexOfFirst { it.id == pageId }
                            if (index >= 0) scope.launch { pagerState.animateScrollToPage(index) }
                        }
                        override fun switchProfile(profileId: String) = guarded(ProtectedAction.EDIT) { viewModel.activateProfile(profileId) }
                        override fun run(action: PanelAction) {
                            when (action) {
                                PanelAction.QUICK_PANEL -> { sideOpen = false; quickOpen = true }
                                PanelAction.CAMERAS -> { sideOpen = false; cameraCenterOpen = true }
                                PanelAction.NIGHT_MODE -> viewModel.setNightMode(!nightMode)
                                PanelAction.SCREENSAVER -> { sideOpen = false; manualSaver = true }
                                PanelAction.LOCK -> { sideOpen = false; viewModel.lockNow() }
                                PanelAction.FIRST_PAGE -> scope.launch { pagerState.animateScrollToPage(0) }
                                PanelAction.EDIT -> guarded(ProtectedAction.EDIT) { sideOpen = false; controlsFor = null; editor.enter() }
                                PanelAction.SETTINGS -> guarded(ProtectedAction.SETTINGS) { sideOpen = false; onOpenSettings() }
                                PanelAction.RECONNECT -> viewModel.reconnectHomeAssistant()
                            }
                        }
                    }
                    SidePanel(
                        sideHandle, apps, viewModel::loadIcon,
                        onLaunchApp = { app -> guarded(ProtectedAction.APPS) { if (viewModel.launch(app, null)) sideOpen = false } },
                        appDrawerEnabled = drawerEnabled,
                        host = panelHost,
                        onUpdate = viewModel::updateSideHandle,
                        onClose = { sideOpen = false },
                        sheetModifier = Modifier.animateEnterExit(enter = enter, exit = exit),
                        onCustomize = { proceed -> guarded(ProtectedAction.EDIT, proceed) },
                    )
                }

                AnimatedVisibility(controlsFor != null && !editing, enter = fadeIn(), exit = fadeOut()) {
                    // Mantém o último id durante a animação de saída.
                    var lastId by remember { mutableStateOf("") }
                    controlsFor?.let { lastId = it }
                    if (lastId.isNotEmpty()) EntityControlsSheet(lastId, onDismiss = { controlsFor = null })
                }

                if (!editing) {
                    toast?.let { text ->
                        GlassSurface(
                            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 64.dp)
                                .widthIn(max = 520.dp),
                            shape = RoundedCornerShape(18.dp),
                            backgroundAlpha = 0.95f,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            Text(text, style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                    }
                }

                AnimatedVisibility(menuOpen, enter = fadeIn(), exit = fadeOut()) {
                    HomeMenu(
                        locked = security.locked,
                        hasPin = hasPin,
                        onDismiss = { menuOpen = false },
                        onApps = if (drawerEnabled) ({ menuOpen = false; guarded(ProtectedAction.APPS) { drawerOpen = true } }) else null,
                        onEdit = { menuOpen = false; guarded(ProtectedAction.EDIT) { controlsFor = null; editor.enter() } },
                        onQuickPanel = { menuOpen = false; quickOpen = true },
                        onShortcuts = { menuOpen = false; sideOpen = true },
    onCameras = { menuOpen = false; cameraCenterOpen = true },
                        onSettings = { menuOpen = false; guarded(ProtectedAction.SETTINGS) { onOpenSettings() } },
                        onLock = { menuOpen = false; viewModel.lockNow() },
                        onUnlock = { menuOpen = false; guarded(ProtectedAction.UNLOCK) { scope.launch { viewModel.unlock() } } },
                        onExit = { menuOpen = false; exitToSystemLauncher() },
                    )
                }

                AnimatedVisibility(
                    drawerOpen,
                    enter = slideInVertically { it / 4 } + fadeIn(),
                    exit = slideOutVertically { it / 4 } + fadeOut(),
                ) {
                    val apps by viewModel.apps.collectAsStateWithLifecycle()
                    AppDrawer(
                        apps = apps,
                        loadIcon = viewModel::loadIcon,
                        onLaunch = viewModel::launch,
                        onAppInfo = viewModel::openAppInfo,
                        onUninstall = viewModel::uninstall,
                        onOpenSettings = { guarded(ProtectedAction.SETTINGS) { drawerOpen = false; onOpenSettings() } },
                        onClose = { drawerOpen = false },
                    )
                }

                // Alertas por cima de tudo (inclusive do editor e da gaveta).
                val alertActions = remember(viewModel) {
                    object : AlertOverlayActions {
                        override fun dismiss(alert: Alert) = viewModel.dismissAlert(alert.id)
                        override suspend fun run(alert: Alert, action: AlertAction) = viewModel.runAlertAction(alert, action)
                        override fun open(target: String) = openTarget(target)
                        override suspend fun loadImage(pathOrUrl: String) = viewModel.loadHaImage(pathOrUrl)
                    }
                }
                AnimatedVisibility(cameraCenterOpen && !editing, enter = fadeIn(), exit = fadeOut()) {
                    val cameraEntities by viewModel.cameraEntities.collectAsStateWithLifecycle()
                    CameraCenter(
                        cameras = cameraEntities,
                        settings = appSettings?.cameras ?: CameraSettings(),
                        onOpen = { ids, index -> viewer = ids to index },
                        onUpdate = viewModel::updateCameras,
                        onClose = { cameraCenterOpen = false },
                        onCustomize = { proceed -> guarded(ProtectedAction.EDIT, proceed) },
                    )
                }

                viewer?.let { (ids, index) ->
                    val entities by viewModel.entities.collectAsStateWithLifecycle()
                    CameraViewer(
                        cameras = ids, startIndex = index,
                        name = { id -> entities[id]?.friendlyName ?: id },
                        hlsUrl = viewModel::cameraHls,
                        onClose = { viewer = null },
                    )
                }

                if ((saverOn || manualSaver) && !saverBlocked) {
                    Screensaver(minuteNow.value, onWake = { manualSaver = false; lastTouch = System.currentTimeMillis() })
                }

                // Tela escura: preta por cima de tudo, menos dos alertas; um toque acende.
                if (effectiveDisplay.dark && !editing && pinRequest == null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .pointerInput(Unit) { detectTapGestures { viewModel.wakeScreen() } }
                            .semantics { contentDescription = "Tela escura. Toque para acender" },
                    )
                }

                AlertOverlay(alerts, appSettings?.alerts ?: AlertSettings(), alertActions)

                pinRequest?.let { request ->
                    PinPrompt(request, verify = viewModel::verifyPin, onDone = { ok -> pinRequest = null; if (ok) request.onSuccess() })
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    val c = LauncherTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 18.dp else 6.dp, label = "dot")
            Box(
                Modifier.height(6.dp).width(width).clip(CircleShape)
                    .background(if (i == current) c.text.copy(alpha = 0.9f) else c.text.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
private fun HomeMenu(
    locked: Boolean,
    hasPin: Boolean,
    onDismiss: () -> Unit,
    onApps: (() -> Unit)?,
    onEdit: () -> Unit,
    onQuickPanel: () -> Unit,
    onShortcuts: () -> Unit,
    onCameras: () -> Unit,
    onSettings: () -> Unit,
    onLock: () -> Unit,
    onUnlock: () -> Unit,
    onExit: () -> Unit,
) {
    val c = LauncherTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(true, enter = scaleIn(initialScale = 0.92f) + fadeIn(), exit = scaleOut() + fadeOut()) {
            GlassSurface(Modifier.widthIn(max = 360.dp).padding(24.dp), backgroundAlpha = 0.9f) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tela inicial", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(8.dp))
                    if (onApps != null) MenuItem(Icons.Filled.Apps, "Todos os apps", onApps)
                    MenuItem(Icons.Filled.Dashboard, "Editar tela inicial", onEdit)
                    MenuItem(Icons.Filled.Tune, "Painel rápido", onQuickPanel)
                    MenuItem(Icons.Filled.Widgets, "Atalhos", onShortcuts)
                    MenuItem(Icons.Filled.Videocam, "Câmeras", onCameras)
                    MenuItem(Icons.Filled.Settings, "Configurações", onSettings)
                    when {
                        locked -> {
                            MenuItem(Icons.Filled.LockOpen, "Liberar tela", onUnlock)
                            MenuItem(Icons.AutoMirrored.Filled.ExitToApp, "Retornar ao launcher do Android", onExit)
                        }
                        hasPin -> MenuItem(Icons.Filled.Lock, "Bloquear tela", onLock)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LauncherTheme.colors
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.widthIn(min = 200.dp))
    }
}

/** Ação protegida esperando o PIN. */
private class PinRequest(val action: ProtectedAction, val onSuccess: () -> Unit)

@Composable
private fun PinPrompt(request: PinRequest, verify: suspend (String) -> PinCheck, onDone: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember(request) { mutableStateOf<String?>(null) }
    var attempt by remember(request) { mutableStateOf(0) }
    var waitUntil by remember(request) { mutableStateOf(0L) }
    var checking by remember(request) { mutableStateOf(false) }
    val secondsLeft = rememberSecondsLeft(waitUntil)
    PinDialog(
        title = request.action.label,
        subtitle = "Digite o PIN da central",
        error = if (secondsLeft > 0) "Muitas tentativas. Tente de novo em ${secondsLeft}s." else error,
        enabled = secondsLeft == 0 && !checking,
        attempt = attempt,
        onSubmit = { pin ->
            checking = true
            scope.launch {
                when (val result = verify(pin)) {
                    PinCheck.Ok -> onDone(true)
                    is PinCheck.Wrong -> {
                        attempt++
                        error = if (result.attemptsBeforeWait > 0) "PIN incorreto. Mais ${result.attemptsBeforeWait} tentativa(s) antes de esperar." else "PIN incorreto."
                    }
                    is PinCheck.Wait -> {
                        attempt++
                        waitUntil = result.untilMillis
                    }
                }
                checking = false
            }
        },
        onDismiss = { onDone(false) },
    )
}

/** Protetor de tela OLED: preto, com hora e data pequenas que mudam de lugar a cada minuto. */
@Composable
private fun Screensaver(now: java.time.ZonedDateTime, onWake: () -> Unit) {
    val (fx, fy) = ScreensaverMotion.positionAt(now.toInstant().toEpochMilli())
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onWake() } }
            .semantics { contentDescription = "Protetor de tela. Toque para voltar" },
    ) {
        val locale = java.util.Locale.getDefault()
        Column(
            Modifier.offset(x = maxWidth * fx - 70.dp, y = maxHeight * fy - 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("%02d:%02d".format(now.hour, now.minute), style = MaterialTheme.typography.displaySmall, color = Color.White.copy(alpha = 0.45f))
            Text(
                now.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", locale)),
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.35f),
            )
        }
    }
}
