package br.smarthome.launcher.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.feature.settings.alerts.AlertsScreen
import br.smarthome.launcher.feature.settings.alerts.AlertsViewModel
import br.smarthome.launcher.feature.settings.brightness.SmartBrightnessScreen
import br.smarthome.launcher.feature.settings.brightness.SmartBrightnessViewModel
import br.smarthome.launcher.feature.settings.ha.EntitiesScreen
import br.smarthome.launcher.feature.settings.ha.HomeAssistantScreen
import br.smarthome.launcher.feature.settings.ha.HomeAssistantSettingsViewModel
import br.smarthome.launcher.feature.settings.profiles.BackupScreen
import br.smarthome.launcher.feature.settings.profiles.ProfilesScreen
import br.smarthome.launcher.feature.settings.profiles.ProfilesViewModel
import br.smarthome.launcher.feature.settings.security.SecurityScreen
import br.smarthome.launcher.feature.settings.security.SecurityViewModel
import br.smarthome.launcher.feature.settings.wallpaper.WallpaperScreen
import br.smarthome.launcher.feature.settings.wallpaper.WallpaperViewModel

/** Seções da central de configurações. Só entram aqui seções já funcionais. */
enum class SettingsSection(val title: String, val subtitle: String, val icon: ImageVector) {
    APPEARANCE("Aparência", "Tema, cor de destaque, fontes e cartões", Icons.Filled.Palette),
    WALLPAPER("Papel de parede", "Fotos, fundos do app, desfoque, brilho e troca por horário", Icons.Filled.Wallpaper),
    HOME_ASSISTANT("Home Assistant", "Servidor, token, estado da conexão e entidades", Icons.Filled.Hub),
    ALERTS("Alertas", "Aparência, entrega com o app fechado, histórico e teste", Icons.Filled.NotificationsActive),
    BRIGHTNESS("Brilho inteligente", "Regras por horário, luz ambiente, entidades do HA e bateria", Icons.Filled.BrightnessAuto),
    LAUNCHER("Launcher", "Launcher padrão, tela cheia, orientação", Icons.Filled.Home),
    SECURITY("Segurança", "PIN, modo bloqueado e quiosque", Icons.Filled.Security),
    PROFILES("Perfis", "Conjuntos de páginas, tema e fundos; troca rápida", Icons.Filled.People),
    BACKUP("Backup", "Salvar e restaurar a configuração da central", Icons.Filled.Backup),
    ABOUT("Informações do app", "Versão, aparelho e licença", Icons.Filled.Info),
}

/**
 * Raiz das configurações, com navegação própria entre seções.
 * [onExit] é chamado ao voltar da lista principal.
 */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    haViewModel: HomeAssistantSettingsViewModel,
    wallpaperViewModel: WallpaperViewModel,
    alertsViewModel: AlertsViewModel,
    securityViewModel: SecurityViewModel,
    brightnessViewModel: SmartBrightnessViewModel,
    profilesViewModel: ProfilesViewModel,
    initialSection: SettingsSection?,
    onExit: () -> Unit,
) {
    var section by rememberSaveable { mutableStateOf(initialSection) }
    var showEntities by rememberSaveable { mutableStateOf(false) }
    BackHandler {
        when {
            showEntities -> showEntities = false
            // Aberta direto numa seção (ex.: tocando no estado do HA): voltar retorna à tela inicial.
            section != null && section != initialSection -> section = null
            else -> onExit()
        }
    }

    AnimatedContent(
        targetState = section,
        transitionSpec = { (slideInHorizontally { it / 6 } + fadeIn()) togetherWith fadeOut() },
        label = "settings",
    ) { current ->
        val back = { if (initialSection != null && current == initialSection) onExit() else section = null }
        when (current) {
            null -> SettingsHome(onSelect = { section = it }, onBack = onExit)
            SettingsSection.APPEARANCE -> AppearanceScreen(viewModel, back)
            SettingsSection.WALLPAPER -> WallpaperScreen(wallpaperViewModel, back)
            SettingsSection.HOME_ASSISTANT -> if (showEntities) {
                EntitiesScreen(haViewModel, onBack = { showEntities = false })
            } else {
                HomeAssistantScreen(haViewModel, back, onOpenEntities = { showEntities = true })
            }
            SettingsSection.ALERTS -> AlertsScreen(alertsViewModel, back, onShowTest = { alertsViewModel.showTest(); onExit() })
            SettingsSection.BRIGHTNESS -> SmartBrightnessScreen(brightnessViewModel, back)
            SettingsSection.LAUNCHER -> LauncherSettingsScreen(viewModel, back)
            SettingsSection.SECURITY -> SecurityScreen(securityViewModel, back)
            SettingsSection.PROFILES -> ProfilesScreen(profilesViewModel, back)
            SettingsSection.BACKUP -> BackupScreen(profilesViewModel, back)
            SettingsSection.ABOUT -> AboutScreen(back)
        }
    }
}

@Composable
private fun SettingsHome(onSelect: (SettingsSection) -> Unit, onBack: () -> Unit) {
    ScreenScaffold(title = "Configurações", onBack = onBack) {
        SettingsGroup {
            SettingsSection.entries.forEachIndexed { index, s ->
                if (index > 0) RowDivider()
                SettingsRow(title = s.title, subtitle = s.subtitle, icon = s.icon, onClick = { onSelect(s) })
            }
        }
    }
}
