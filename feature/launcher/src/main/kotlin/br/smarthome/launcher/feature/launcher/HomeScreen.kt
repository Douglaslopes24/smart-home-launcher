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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.feature.launcher.drawer.AppDrawer
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Tela inicial. Gestos:
 * - deslizar para cima: gaveta de apps;
 * - deslizar para os lados: páginas;
 * - toque longo: menu da tela inicial.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    homePressed: Flow<Unit>,
    onOpenSettings: () -> Unit,
    onOpenHomeAssistantSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ui = state
    if (ui == null) {
        Box(Modifier.fillMaxSize().launcherBackground(LauncherTheme.colors))
        return
    }
    val pages = ui.profile.pages
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(homePressed) {
        homePressed.collect {
            // Botão Home com o launcher já aberto: fecha o que estiver por cima e volta à 1ª página.
            if (!drawerOpen && !menuOpen) scope.launch { pagerState.animateScrollToPage(0) }
            drawerOpen = false
            menuOpen = false
        }
    }
    BackHandler(enabled = drawerOpen || menuOpen) {
        drawerOpen = false
        menuOpen = false
    }

    val environment = remember(viewModel) { HomeWidgetEnvironment(viewModel) { onOpenHomeAssistantSettings() } }
    CompositionLocalProvider(LocalWidgetEnvironment provides environment) {
        val c = LauncherTheme.colors
        val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .launcherBackground(c)
                .pointerInput(Unit) { detectTapGestures(onLongPress = { menuOpen = true }) }
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total < -swipeThreshold) drawerOpen = true },
                    ) { change, dy ->
                        total += dy
                        change.consume()
                    }
                },
        ) {
            val insets = if (ui.behavior.immersive) WindowInsets(0) else WindowInsets.safeDrawing
            HorizontalPager(
                state = pagerState,
                key = { pages.getOrNull(it)?.id ?: it },
                modifier = Modifier.fillMaxSize().windowInsetsPadding(insets),
            ) { index ->
                pages.getOrNull(index)?.let { PageCanvas(it) }
            }

            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (ui.behavior.showPageIndicator && pages.size > 1) {
                    PageDots(pages.size, pagerState.currentPage)
                    Spacer(Modifier.height(10.dp))
                }
                if (ui.behavior.showAppDrawerHandle) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClickLabel = "Abrir apps") { drawerOpen = true }
                            .padding(horizontal = 22.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Abrir apps", tint = c.textMuted.copy(alpha = 0.8f))
                    }
                }
            }

            AnimatedVisibility(menuOpen, enter = fadeIn(), exit = fadeOut()) {
                HomeMenu(
                    onDismiss = { menuOpen = false },
                    onApps = { menuOpen = false; drawerOpen = true },
                    onSettings = { menuOpen = false; onOpenSettings() },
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
                    onOpenSettings = { drawerOpen = false; onOpenSettings() },
                    onClose = { drawerOpen = false },
                )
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
private fun HomeMenu(onDismiss: () -> Unit, onApps: () -> Unit, onSettings: () -> Unit) {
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
                    MenuItem(Icons.Filled.Apps, "Todos os apps", onApps)
                    MenuItem(Icons.Filled.Settings, "Configurações", onSettings)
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
