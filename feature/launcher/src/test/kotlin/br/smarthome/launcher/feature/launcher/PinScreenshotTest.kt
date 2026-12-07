package br.smarthome.launcher.feature.launcher

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.PinDialog
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.model.DefaultLayouts
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class PinScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    @Test
    fun pedidoDePinComErro() {
        paparazzi.snapshot {
            ScreenshotFrame {
                PageCanvas(DefaultLayouts.document().activeProfile.pages.first())
                PinDialog(
                    title = "Abrir as configurações", subtitle = "Digite o PIN da central",
                    error = "PIN incorreto. Mais 3 tentativa(s) antes de esperar.", onSubmit = {}, onDismiss = {},
                )
            }
        }
    }
}
