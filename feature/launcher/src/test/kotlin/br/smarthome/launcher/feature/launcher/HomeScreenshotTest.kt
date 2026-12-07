package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.feature.launcher.widgets.WidgetBody
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ClockStyle
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.HourFormat
import br.smarthome.launcher.model.WidgetStyle
import com.android.resources.ScreenOrientation
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class HomeScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        showSystemUi = false,
        maxPercentDifference = 0.1,
    )

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    @Test
    fun paginaInicialPadrao() {
        val page = DefaultLayouts.document().activeProfile.pages.first()
        paparazzi.snapshot { ScreenshotFrame { PageCanvas(page) } }
    }

    @Test
    fun paginaInicialTabletPaisagem() {
        paparazzi.unsafeUpdateConfig(
            DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE),
        )
        val page = DefaultLayouts.document().activeProfile.pages.first()
        paparazzi.snapshot { ScreenshotFrame { PageCanvas(page) } }
    }

    @Test
    fun estilosDeRelogio() {
        val styles = ClockStyle.entries
        paparazzi.snapshot {
            ScreenshotFrame {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    styles.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { style ->
                                WidgetContainer(WidgetStyle(), Modifier.weight(1f).fillMaxSize()) {
                                    WidgetBody(ClockSpec(style = style, hourFormat = HourFormat.H24, showSeconds = style.analog, showDate = style == ClockStyle.ANALOG_CLASSIC, animated = false))
                                }
                            }
                            if (pair.size == 1) {
                                WidgetContainer(WidgetStyle(), Modifier.weight(1f).fillMaxSize()) {
                                    WidgetBody(ClockSpec(style = ClockStyle.DIGITAL_THIN, hourFormat = HourFormat.H12, showSeconds = true, animated = false))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
