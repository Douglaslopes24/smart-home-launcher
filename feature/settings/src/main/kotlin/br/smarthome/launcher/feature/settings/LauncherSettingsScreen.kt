package br.smarthome.launcher.feature.settings

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.model.OrientationLock

fun isDefaultLauncher(context: Context): Boolean {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
    return resolved?.activityInfo?.packageName == context.packageName
}

private fun openHomeSettings(context: Context) {
    val intents = listOf(Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
    Toast.makeText(context, "Abra Configurações > Apps > Apps padrão > Tela inicial", Toast.LENGTH_LONG).show()
}

@Composable
fun LauncherSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val behavior = settings?.launcher ?: return
    val sideHandle = settings?.sideHandle ?: return
    var isDefault by remember { mutableStateOf(isDefaultLauncher(context)) }
    LifecycleResumeEffect(Unit) {
        isDefault = isDefaultLauncher(context)
        onPauseOrDispose { }
    }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = isDefaultLauncher(context)
        // Algumas fabricantes ignoram o pedido de papel: cai para a tela do sistema.
        if (!isDefault) openHomeSettings(context)
    }

    ScreenScaffold(title = "Launcher", onBack = onBack) {
        SettingsGroup("Tela inicial do Android") {
            if (isDefault) {
                SettingsRow(
                    title = "Este é o launcher padrão",
                    subtitle = "O botão Início e a inicialização do aparelho abrem esta central.",
                    icon = Icons.Filled.CheckCircle, iconTint = LauncherTheme.colors.success,
                )
            } else {
                SettingsRow(
                    title = "Definir como launcher padrão",
                    subtitle = "Faz o botão Início e a inicialização do aparelho abrirem esta central.",
                    icon = Icons.Filled.Home,
                ) {
                    PillButton("Definir", onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val rm = context.getSystemService(RoleManager::class.java)
                            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                                roleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                            } else {
                                openHomeSettings(context)
                            }
                        } else {
                            openHomeSettings(context)
                        }
                    })
                }
            }
            RowDivider()
            SettingsRow(title = "Escolher outro launcher", subtitle = "Abre a configuração do sistema", onClick = { openHomeSettings(context) })
        }
        SettingsGroup("Comportamento") {
            SwitchRow(
                "Tela cheia", behavior.immersive, { v -> viewModel.updateLauncher { it.copy(immersive = v) } },
                subtitle = "Oculta as barras do sistema. Deslize da borda para mostrá-las.",
            )
            RowDivider()
            SwitchRow(
                "Manter tela ligada", behavior.keepScreenOn, { v -> viewModel.updateLauncher { it.copy(keepScreenOn = v) } },
                subtitle = "Enquanto a central estiver visível. Ideal para painéis de parede na tomada.",
            )
            RowDivider()
            ChoiceRow("Orientação", OrientationLock.entries, behavior.orientation, { it.label }, { o -> viewModel.updateLauncher { it.copy(orientation = o) } })
            RowDivider()
            SwitchRow("Indicador de páginas", behavior.showPageIndicator, { v -> viewModel.updateLauncher { it.copy(showPageIndicator = v) } })
            RowDivider()
            SwitchRow(
                "Gaveta com todos os apps", behavior.appDrawerEnabled, { v -> viewModel.updateLauncher { it.copy(appDrawerEnabled = v) } },
                subtitle = if (behavior.appDrawerEnabled) {
                    "Deslizar para cima abre a lista de todos os apps do aparelho."
                } else {
                    "Desligada: a central mostra só os apps que você escolher (widget Apps na tela e atalhos da seta)."
                },
            )
            if (behavior.appDrawerEnabled) {
                RowDivider()
                SwitchRow(
                    "Puxador da gaveta de apps", behavior.showAppDrawerHandle, { v -> viewModel.updateLauncher { it.copy(showAppDrawerHandle = v) } },
                    subtitle = "Deslizar para cima continua abrindo a gaveta mesmo sem ele.",
                )
            }
        }
        SettingsGroup("Painéis") {
            SwitchRow(
                "Puxar para baixo abre o painel rápido", behavior.swipeDownQuickPanel,
                { v -> viewModel.updateLauncher { it.copy(swipeDownQuickPanel = v) } },
                subtitle = "Brilho, tema, conexão com o Home Assistant, rede e aparelho. Também pelo menu da tela inicial.",
            )
            RowDivider()
            SwitchRow(
                "Seta de atalhos na lateral", sideHandle.enabled, { v -> viewModel.updateSideHandle { it.copy(enabled = v) } },
                subtitle = "Na seta: Personalizar muda lado, tamanho, aparência e atalhos. Sem ela, os atalhos abrem pelo menu da tela inicial.",
            )
        }
        if (!isDefault) {
            PillButton("Abrir configurações do sistema", onClick = { openHomeSettings(context) }, style = PillStyle.OUTLINE)
        }
    }
}
