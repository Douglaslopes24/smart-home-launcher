package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.feature.launcher.camera.CameraCenter
import br.smarthome.launcher.feature.launcher.camera.CameraViewer
import br.smarthome.launcher.feature.launcher.widgets.WidgetBody
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.CameraLayout
import br.smarthome.launcher.model.CameraSettings
import br.smarthome.launcher.model.CameraSpec
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import com.android.resources.ScreenOrientation
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Central de câmeras e widget. Sem rede nos testes: os quadros mostram "Conectando…". */
class CamerasScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private fun cam(id: String, name: String) = EntityState(id, "idle", buildJsonObject { put("friendly_name", JsonPrimitive(name)) }, 0.0, 0.0)

    private val cameras = listOf(cam("camera.portao", "Portão"), cam("camera.garagem", "Garagem"), cam("camera.quintal", "Quintal"), cam("camera.sala", "Sala"))
    private val layouts = CameraSettings(listOf(CameraLayout("frente", "Frente", listOf("camera.portao", "camera.garagem", "camera.quintal"))))
    private val env = TestEnvironment(entityMap = cameras.associateBy { it.entityId })

    @Test
    fun mosaicoNoTablet() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE))
        paparazzi.snapshot {
            ScreenshotFrame(env = env) { CameraCenter(cameras, layouts, onOpen = { _, _ -> }, onUpdate = {}, onClose = {}) }
        }
    }

    @Test
    fun visualizadorEmTelaCheia() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                CameraViewer(listOf("camera.portao", "camera.garagem"), 0, name = { "Portão" }, hlsUrl = { null }, onClose = {})
            }
        }
    }

    @Test
    fun widgetDeCamera() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                WidgetContainer(WidgetCatalog.defaultStyle(WidgetKind.CAMERA), Modifier.padding(16.dp).fillMaxWidth().height(220.dp)) {
                    WidgetBody(CameraSpec("camera.portao"))
                }
            }
        }
    }
}
