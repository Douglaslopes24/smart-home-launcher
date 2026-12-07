package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.feature.launcher.controls.EntityControlsSheet
import br.smarthome.launcher.feature.launcher.widgets.WidgetBody
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.model.ActionSpec
import br.smarthome.launcher.model.AlarmSpec
import br.smarthome.launcher.model.ClimateSpec
import br.smarthome.launcher.model.CoverSpec
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.MediaSpec
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.ToggleSpec
import br.smarthome.launcher.model.WeatherSpec
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetSpec
import com.android.resources.ScreenOrientation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/**
 * Capturas dos widgets de dispositivos e dos controles completos. As entidades abaixo são
 * dados de teste no formato que o Home Assistant envia — nunca aparecem no aplicativo.
 */
class DeviceWidgetsScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE),
        showSystemUi = false,
        maxPercentDifference = 0.1,
    )

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private val env = TestEnvironment(entityMap = ENTITIES.associateBy { it.entityId }, forecasts = FORECASTS)

    @Test
    fun widgetsDeDispositivos() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1.15f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(WeatherSpec("weather.casa"), 2f)
                        Tile(ClimateSpec("climate.ar_quarto"), 1.3f)
                        Tile(AlarmSpec("alarm_control_panel.casa"), 1f)
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(LightSpec("light.sala"), 1f)
                        Tile(LightSpec("light.quarto"), 1f)
                        Tile(SensorSpec("sensor.sala_temperatura", decimals = 1), 1f)
                        Tile(SensorSpec("binary_sensor.porta_entrada"), 1f)
                        Tile(CoverSpec("cover.persiana_sala"), 1f)
                    }
                    Row(Modifier.fillMaxWidth().weight(0.62f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(MediaSpec("media_player.tv_sala"), 2.2f)
                        Tile(ToggleSpec("switch.cafeteira"), 1.2f)
                        Tile(ActionSpec("scene.cinema"), 1.2f)
                    }
                    Row(Modifier.fillMaxWidth().weight(0.55f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(SensorSpec("sensor.jardim_umidade"), 1f)
                        Tile(LightSpec("light.varanda"), 1f)
                        Tile(SensorSpec("sensor.sala_temperatura", title = "Sala", showIcon = false), 1f)
                    }
                }
            }
        }
    }

    @Test
    fun controlesDaLuz() = controls("light.sala")

    @Test
    fun controlesDoAr() = controls("climate.ar_quarto")

    @Test
    fun tecladoDoAlarme() = controls("alarm_control_panel.casa")

    @Test
    fun controlesDaMidia() = controls("media_player.tv_sala")

    private fun controls(entityId: String) {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6)
        paparazzi.snapshot { ScreenshotFrame(env = env) { EntityControlsSheet(entityId, onDismiss = {}) } }
    }

    @Composable
    private fun RowScope.Tile(spec: WidgetSpec, weight: Float) {
        WidgetContainer(WidgetCatalog.defaultStyle(WidgetCatalog.kindOf(spec)), Modifier.weight(weight).fillMaxSize()) {
            WidgetBody(spec)
        }
    }

    private companion object {
        fun entity(id: String, state: String, attributes: String) =
            EntityState(id, state, Json.parseToJsonElement(attributes).jsonObject, 0.0, 0.0)

        val ENTITIES = listOf(
            entity("weather.casa", "partlycloudy", """{"friendly_name":"Casa","temperature":27,"humidity":62,"temperature_unit":"°C","supported_features":1}"""),
            entity(
                "climate.ar_quarto", "cool",
                """{"friendly_name":"Ar do quarto","hvac_modes":["off","cool","heat","auto"],"temperature":22,"current_temperature":25.5,
                   "hvac_action":"cooling","min_temp":16,"max_temp":30,"target_temp_step":1,"fan_modes":["auto","low","high"],"fan_mode":"auto",
                   "supported_features":393}""",
            ),
            entity("alarm_control_panel.casa", "armed_away", """{"friendly_name":"Alarme","code_format":"number","code_arm_required":false,"supported_features":3}"""),
            entity(
                "light.sala", "on",
                """{"friendly_name":"Luz da sala","brightness":180,"supported_color_modes":["color_temp","hs"],"color_mode":"hs","hs_color":[32,70],
                   "min_color_temp_kelvin":2200,"max_color_temp_kelvin":6500}""",
            ),
            entity("light.quarto", "off", """{"friendly_name":"Luz do quarto","supported_color_modes":["brightness"]}"""),
            entity("sensor.sala_temperatura", "23.46", """{"friendly_name":"Temperatura da sala","unit_of_measurement":"°C","device_class":"temperature"}"""),
            entity("binary_sensor.porta_entrada", "on", """{"friendly_name":"Porta da entrada","device_class":"door"}"""),
            entity("cover.persiana_sala", "open", """{"friendly_name":"Persiana da sala","current_position":70,"supported_features":15}"""),
            entity(
                "media_player.tv_sala", "playing",
                """{"friendly_name":"TV da sala","device_class":"tv","media_title":"Jornal da noite","source":"Globoplay","source_list":["Globoplay","HDMI 1","YouTube"],
                   "volume_level":0.4,"is_volume_muted":false,"supported_features":18877}""",
            ),
            entity("switch.cafeteira", "off", """{"friendly_name":"Cafeteira"}"""),
            entity("scene.cinema", "2026-12-07T20:00:00+00:00", """{"friendly_name":"Modo cinema"}"""),
            entity("sensor.jardim_umidade", "unavailable", """{"friendly_name":"Umidade do jardim"}"""),
        )

        val FORECASTS = mapOf(
            "weather.casa" to listOf(
                Forecast("2026-12-07T15:00:00+00:00", "partlycloudy", 29.0, 19.0, 10.0),
                Forecast("2026-12-08T15:00:00+00:00", "rainy", 24.0, 18.0, 80.0),
                Forecast("2026-12-09T15:00:00+00:00", "lightning-rainy", 26.0, 19.0, 60.0),
                Forecast("2026-12-10T15:00:00+00:00", "sunny", 31.0, 20.0, 0.0),
                Forecast("2026-12-11T15:00:00+00:00", "cloudy", 28.0, 20.0, 20.0),
            ),
        )
    }
}
