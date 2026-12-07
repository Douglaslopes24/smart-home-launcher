package br.smarthome.launcher

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.resolveColors
import br.smarthome.launcher.feature.launcher.HomeScreen
import br.smarthome.launcher.feature.launcher.HomeViewModel
import br.smarthome.launcher.feature.launcher.editor.EditorViewModel
import br.smarthome.launcher.feature.settings.SettingsRoute
import br.smarthome.launcher.feature.settings.SettingsSection
import br.smarthome.launcher.feature.settings.SettingsViewModel
import br.smarthome.launcher.feature.settings.alerts.AlertsViewModel
import br.smarthome.launcher.feature.settings.brightness.SmartBrightnessViewModel
import br.smarthome.launcher.feature.settings.ha.HomeAssistantSettingsViewModel
import br.smarthome.launcher.feature.settings.profiles.ProfilesViewModel
import br.smarthome.launcher.feature.settings.security.SecurityViewModel
import br.smarthome.launcher.feature.settings.wallpaper.WallpaperViewModel
import br.smarthome.launcher.model.LauncherBehavior
import br.smarthome.launcher.model.OrientationLock
import br.smarthome.launcher.model.ThemeMode
import br.smarthome.launcher.model.ThemeSettings
import kotlinx.coroutines.flow.Flow

private enum class Screen { HOME, SETTINGS }

@Composable
fun LauncherRoot(container: AppContainer, homePressed: Flow<Unit>) {
    val homeViewModel: HomeViewModel = viewModel(factory = viewModelFactory {
        initializer {
            HomeViewModel(
                container.layoutRepository, container.settingsRepository, container.networkMonitor, container.installedApps,
                container.homeAssistant, container.deviceStatus, container.systemBrightness, container.wallpapers,
                container.alertCenter, container.security, container.brightness, container.cameras,
            )
        }
    })
    val editorViewModel: EditorViewModel = viewModel(factory = viewModelFactory {
        initializer { EditorViewModel(container.layoutRepository, container.settingsRepository, container.appScope) }
    })
    val settingsViewModel: SettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { SettingsViewModel(container.layoutRepository, container.settingsRepository) }
    })
    val haSettingsViewModel: HomeAssistantSettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { HomeAssistantSettingsViewModel(container.homeAssistant, container.haDiscovery, container.deviceStatus.info.model) }
    })
    val alertsViewModel: AlertsViewModel = viewModel(factory = viewModelFactory {
        initializer { AlertsViewModel(container.settingsRepository, container.alertCenter, container.deviceStatus.info.model) }
    })
    val profilesViewModel: ProfilesViewModel = viewModel(factory = viewModelFactory {
        initializer { ProfilesViewModel(container.layoutRepository, container.backups) }
    })
    val brightnessViewModel: SmartBrightnessViewModel = viewModel(factory = viewModelFactory {
        initializer { SmartBrightnessViewModel(container.settingsRepository, container.brightness, container.homeAssistant) }
    })
    val securityViewModel: SecurityViewModel = viewModel(factory = viewModelFactory {
        initializer { SecurityViewModel(container.security, container.kiosk) }
    })
    val wallpaperViewModel: WallpaperViewModel = viewModel(factory = viewModelFactory {
        initializer { WallpaperViewModel(container.layoutRepository, container.wallpapers) }
    })

    val document by container.layoutRepository.document.collectAsStateWithLifecycle()
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()
    val profileTheme = document?.activeProfile?.theme ?: ThemeSettings()
    // Brilho e modo noturno: manual + regras do brilho inteligente.
    val display by container.brightness.effective.collectAsStateWithLifecycle()
    // Modo noturno: preto absoluto, sem mexer no tema escolhido (volta igual ao desligar).
    val theme = if (display.nightMode) profileTheme.copy(mode = ThemeMode.AMOLED) else profileTheme
    val brightnessPreview by homeViewModel.brightnessPreview.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var settingsSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    LaunchedEffect(homePressed) { homePressed.collect { screen = Screen.HOME } }
    // Na tela inicial, "voltar" não tem para onde ir: um launcher nunca se fecha.
    BackHandler(enabled = screen == Screen.HOME) { }

    settings?.let { ApplyWindowBehavior(it.launcher, theme, brightnessPreview ?: display.windowBrightness) }

    LauncherTheme(theme) {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(
                homeViewModel, editorViewModel, homePressed,
                onOpenSettings = { settingsSection = null; screen = Screen.SETTINGS },
                onOpenHomeAssistantSettings = { settingsSection = SettingsSection.HOME_ASSISTANT; screen = Screen.SETTINGS },
                onOpenWallpaperSettings = { settingsSection = SettingsSection.WALLPAPER; screen = Screen.SETTINGS },
onOpenSecuritySettings = { settingsSection = SettingsSection.SECURITY; screen = Screen.SETTINGS },
            )
            AnimatedVisibility(
                visible = screen == Screen.SETTINGS,
                enter = slideInVertically { it / 8 } + fadeIn(),
                exit = slideOutVertically { it / 8 } + fadeOut(),
            ) {
                SettingsRoute(settingsViewModel, haSettingsViewModel, wallpaperViewModel, alertsViewModel, securityViewModel, brightnessViewModel, profilesViewModel, settingsSection, onExit = { screen = Screen.HOME })
            }
        }
    }
}

/** Aplica à janela o que o usuário escolheu: tela cheia, tela sempre ligada, orientação e brilho. */
@Composable
private fun ApplyWindowBehavior(behavior: LauncherBehavior, theme: ThemeSettings, brightness: Float?) {
    val activity = LocalContext.current as? Activity ?: return
    val window = activity.window
    val isDark = resolveColors(theme).isDark

    // Reaplica ao voltar para a central: outros apps podem ter mostrado as barras.
    LifecycleResumeEffect(behavior.immersive, isDark) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
        if (behavior.immersive) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onPauseOrDispose { }
    }
    LaunchedEffect(behavior.keepScreenOn) {
        if (behavior.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    // Brilho próprio da central (null = o do sistema). Vale só para esta janela.
    LaunchedEffect(brightness) {
        window.attributes = window.attributes.also {
            it.screenBrightness = brightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }
    LaunchedEffect(behavior.orientation) {
        activity.requestedOrientation = when (behavior.orientation) {
            OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}
