package br.smarthome.launcher.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ChoiceRow
import br.smarthome.launcher.designsystem.ColorSwatchRow
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SliderRow
import br.smarthome.launcher.designsystem.SwitchRow
import br.smarthome.launcher.model.Accents
import br.smarthome.launcher.model.FontChoice
import br.smarthome.launcher.model.OledProtection
import br.smarthome.launcher.model.ThemeMode

private val backgroundPresets = listOf(0xFF000000, 0xFF0B0C0F, 0xFF111827, 0xFF0F172A, 0xFF1C1917, 0xFF052E2B, 0xFFF5F5F4, 0xFFE2E8F0)
private val cardPresets = listOf(0xFF1B1E24, 0xFF101114, 0xFF1F2937, 0xFF1E293B, 0xFF292524, 0xFF0F3D3A, 0xFFFFFFFF, 0xFFF1F5F9)
private val textPresets = listOf(0xFFF2F4F7, 0xFFFFFFFF, 0xFFE5E7EB, 0xFFFDE68A, 0xFF14171C, 0xFF0F172A)

@Composable
fun AppearanceScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val t = theme ?: return
    val oled = settings?.oled ?: OledProtection()
    ScreenScaffold(title = "Aparência", subtitle = "Vale para o perfil ativo", onBack = onBack) {
        SettingsGroup("Tema") {
            ChoiceRow("Modo", ThemeMode.entries, t.mode, { it.label }, { m -> viewModel.updateTheme { it.copy(mode = m) } })
            RowDivider()
            ColorSwatchRow("Cor de destaque", Accents.all, t.accent, { a -> viewModel.updateTheme { it.copy(accent = a) } })
        }
        if (t.mode == ThemeMode.CUSTOM) {
            SettingsGroup("Cores personalizadas") {
                ColorSwatchRow("Fundo", backgroundPresets, t.customBackground, { v -> viewModel.updateTheme { it.copy(customBackground = v) } })
                RowDivider()
                ColorSwatchRow("Cartões", cardPresets, t.customCard, { v -> viewModel.updateTheme { it.copy(customCard = v) } })
                RowDivider()
                ColorSwatchRow("Texto", textPresets, t.customText, { v -> viewModel.updateTheme { it.copy(customText = v) } })
            }
        }
        SettingsGroup("Tipografia") {
            ChoiceRow("Fonte padrão", FontChoice.entries, t.font, { it.label }, { f -> viewModel.updateTheme { it.copy(font = f) } })
        }
        SettingsGroup("Cartões") {
            CommittedSlider("Opacidade do fundo", t.cardAlpha, 0f..1f, { "${(it * 100).toInt()}%" }) { v ->
                viewModel.updateTheme { it.copy(cardAlpha = v) }
            }
            RowDivider()
            CommittedSlider("Arredondamento", t.cornerRadiusDp, 0f..48f, { "${it.toInt()} dp" }) { v ->
                viewModel.updateTheme { it.copy(cornerRadiusDp = v) }
            }
        }
        SettingsGroup("Proteção da tela (OLED)") {
            SwitchRow(
                "Deslocar a tela aos poucos", oled.pixelShift, { v -> viewModel.updateOled { it.copy(pixelShift = v) } },
                subtitle = "Move a tela inicial 3 dp a cada ${oled.shiftMinutes} min, em ciclo, para nada ficar sempre no mesmo pixel",
            )
            RowDivider()
            SwitchRow(
                "Protetor de tela", oled.screensaver, { v -> viewModel.updateOled { it.copy(screensaver = v) } },
                subtitle = "Sem toques, a tela fica preta com um relógio pequeno que muda de lugar; um toque volta",
            )
            if (oled.screensaver) {
                ChoiceRow(
                    "Depois de", listOf(2, 5, 10, 30, 60), oled.screensaverAfterMinutes, { if (it < 60) "$it min" else "1 h" },
                    { v -> viewModel.updateOled { it.copy(screensaverAfterMinutes = v) } },
                )
            }
        }
    }
}

/** Slider que mostra o valor ao vivo, mas só grava ao soltar (evita uma escrita em disco por pixel). */
@Composable
fun CommittedSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: (Float) -> String,
    steps: Int = 0,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    SliderRow(
        title = title, value = local, valueRange = range, steps = steps, valueLabel = label,
        onValueChange = { local = it }, onValueChangeFinished = { onCommit(local) },
    )
}
