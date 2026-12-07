package br.smarthome.launcher.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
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

/** Seções da central de configurações. Só entram aqui seções já funcionais. */
enum class SettingsSection(val title: String, val subtitle: String, val icon: ImageVector) {
    APPEARANCE("Aparência", "Tema, cor de destaque, fontes e cartões", Icons.Filled.Palette),
    LAUNCHER("Launcher", "Launcher padrão, tela cheia, orientação", Icons.Filled.Home),
    ABOUT("Informações do app", "Versão, aparelho e licença", Icons.Filled.Info),
}

/**
 * Raiz das configurações, com navegação própria entre seções.
 * [onExit] é chamado ao voltar da lista principal.
 */
@Composable
fun SettingsRoute(viewModel: SettingsViewModel, onExit: () -> Unit) {
    var section by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    BackHandler { if (section != null) section = null else onExit() }

    AnimatedContent(
        targetState = section,
        transitionSpec = { (slideInHorizontally { it / 6 } + fadeIn()) togetherWith fadeOut() },
        label = "settings",
    ) { current ->
        val back = { section = null }
        when (current) {
            null -> SettingsHome(onSelect = { section = it }, onBack = onExit)
            SettingsSection.APPEARANCE -> AppearanceScreen(viewModel, back)
            SettingsSection.LAUNCHER -> LauncherSettingsScreen(viewModel, back)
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
