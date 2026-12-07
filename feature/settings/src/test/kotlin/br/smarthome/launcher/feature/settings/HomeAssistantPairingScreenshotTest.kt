package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.ha.IntegrationPairingSection
import br.smarthome.launcher.feature.settings.ha.PairingFeedback
import br.smarthome.launcher.ha.HaDiscoveredServer
import br.smarthome.launcher.model.ThemeSettings
import org.junit.Rule
import org.junit.Test

class HomeAssistantPairingScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3200), showSystemUi = false, maxPercentDifference = 0.1)

    @Test
    fun pareamentoComServidorEncontrado() {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Home Assistant", subtitle = "Conexão direta, sem abrir o painel web", onBack = {}) {
                    IntegrationPairingSection(
                        discovered = listOf(HaDiscoveredServer("u1", "Casa", "http://192.168.0.10:8123", "2026.12.0")),
                        address = "http://192.168.0.10:8123", onAddressChange = {},
                        code = "ABCD-2345", onCodeChange = {},
                        name = "Painel da Sala", onNameChange = {}, namePlaceholder = "Pixel Tablet",
                        pairing = false,
                        feedback = PairingFeedback(false, "Código expirado: gere outro no Home Assistant"),
                        onPair = {},
                    )
                }
            }
        }
    }

    @Test
    fun pareamentoProcurandoNaRede() {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Home Assistant", subtitle = "Conexão direta, sem abrir o painel web", onBack = {}) {
                    IntegrationPairingSection(
                        discovered = emptyList(),
                        address = "", onAddressChange = {},
                        code = "", onCodeChange = {},
                        name = "", onNameChange = {}, namePlaceholder = "Pixel Tablet",
                        pairing = false, feedback = null, onPair = {},
                    )
                }
            }
        }
    }
}
