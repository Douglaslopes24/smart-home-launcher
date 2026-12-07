package br.smarthome.launcher.feature.launcher

import androidx.compose.ui.graphics.ImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.feature.launcher.alerts.AlertOverlay
import br.smarthome.launcher.feature.launcher.alerts.AlertOverlayActions
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.model.ActiveAlert
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertAction
import br.smarthome.launcher.model.AlertPosition
import br.smarthome.launcher.model.AlertPriority
import br.smarthome.launcher.model.AlertSettings
import br.smarthome.launcher.model.AlertStyle
import br.smarthome.launcher.model.DefaultLayouts
import com.android.resources.ScreenOrientation
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Os três estilos de alerta sobre a tela inicial. Alertas fixos, só para as capturas. */
class AlertsScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private object NoActions : AlertOverlayActions {
        override fun dismiss(alert: Alert) {}
        override suspend fun run(alert: Alert, action: AlertAction) = Result.success(Unit)
        override fun open(target: String) {}
        override suspend fun loadImage(pathOrUrl: String): ImageBitmap? = null
    }

    private val page = DefaultLayouts.document().activeProfile.pages.first()

    private fun snapshot(alerts: List<ActiveAlert>, settings: AlertSettings) {
        paparazzi.snapshot {
            ScreenshotFrame {
                PageCanvas(page)
                AlertOverlay(alerts, settings, NoActions)
            }
        }
    }

    @Test
    fun faixaNoTopoComFila() {
        val movement = Alert(
            id = "m", title = "Movimento detectado", message = "Quintal · sensor da varanda", icon = "mdi:motion-sensor",
            priority = AlertPriority.NORMAL, receivedAt = 0,
        )
        val other = Alert(id = "o", title = "Lavanderia", message = "A máquina terminou", priority = AlertPriority.LOW, receivedAt = 0)
        snapshot(listOf(ActiveAlert(movement, expiresAt = 20_000), ActiveAlert(other, null)), AlertSettings(defaultStyle = AlertStyle.BANNER))
    }

    @Test
    fun cartaoComCameraEBotoes() {
        val door = Alert(
            id = "p", title = "Porta aberta", message = "A porta da frente está aberta há 5 minutos.", icon = "mdi:door-open",
            camera = "camera.entrada", priority = AlertPriority.HIGH, receivedAt = 0,
            actions = listOf(AlertAction("Trancar", service = "lock.lock"), AlertAction("Ignorar")),
        )
        snapshot(listOf(ActiveAlert(door, expiresAt = null)), AlertSettings(defaultStyle = AlertStyle.CARD, position = AlertPosition.CENTER))
    }

    @Test
    fun criticoEmTelaCheiaNoTablet() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE))
        val smoke = Alert(
            id = "f", title = "Fumaça na cozinha", message = "Detector da cozinha disparou às 21:42.", icon = "mdi:smoke-detector",
            priority = AlertPriority.CRITICAL, receivedAt = 0,
            actions = listOf(AlertAction("Desligar fogão", service = "switch.turn_off"), AlertAction("Alarme falso")),
        )
        snapshot(listOf(ActiveAlert(smoke, null)), AlertSettings())
    }
}
