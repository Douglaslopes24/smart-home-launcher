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
import br.smarthome.launcher.feature.launcher.widgets.WidgetBody
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.ClockSpec
import br.smarthome.launcher.model.ClockStyle
import br.smarthome.launcher.model.DateStyle
import br.smarthome.launcher.model.ItemSize
import br.smarthome.launcher.model.LightSpec
import br.smarthome.launcher.model.SensorSpec
import br.smarthome.launcher.model.StackArrangement
import br.smarthome.launcher.model.StackItem
import br.smarthome.launcher.model.StackSpec
import br.smarthome.launcher.model.TextAlignment
import br.smarthome.launcher.model.ToggleSpec
import br.smarthome.launcher.model.WeatherSpec
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetDetail
import br.smarthome.launcher.model.WidgetPart
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle
import com.android.resources.ScreenOrientation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Personalização de widgets: níveis de detalhe, partes, ícones, relógio e cartão combinado. */
class CustomizationScreenshotTest {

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

    private val env = TestEnvironment(entityMap = ENTITIES.associateBy { it.entityId })

    @Test
    fun niveisDeDetalheEIcones() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(LightSpec("light.sala"), WidgetStyle(detail = WidgetDetail.SIMPLE))
                        Tile(LightSpec("light.sala"), WidgetStyle())
                        Tile(LightSpec("light.sala"), WidgetStyle(detail = WidgetDetail.FULL))
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(SensorSpec("sensor.sala_temperatura", decimals = 1), WidgetStyle(detail = WidgetDetail.FULL, icon = "sofa"))
                        Tile(ToggleSpec("switch.cafeteira"), WidgetStyle(icon = "coffee", detail = WidgetDetail.FULL))
                        Tile(ToggleSpec("switch.cafeteira"), WidgetStyle(parts = setOf(WidgetPart.STATE, WidgetPart.CONTROLS)))
                    }
                    Row(Modifier.fillMaxWidth().weight(1.1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(WeatherSpec("weather.casa"), WidgetStyle(detail = WidgetDetail.SIMPLE), 1.4f)
                        Tile(WeatherSpec("weather.casa"), WidgetStyle(detail = WidgetDetail.FULL), 1.6f)
                    }
                }
            }
        }
    }

    @Test
    fun relogioComSaudacaoDataETempo() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(ClockSpec(style = ClockStyle.DIGITAL_GLOW, greeting = true, showDate = true, weatherEntityId = "weather.casa"), WidgetStyle(showBackground = false))
                        Tile(ClockSpec(style = ClockStyle.DIGITAL_SPLIT, showDate = true, dateStyle = DateStyle.SHORT, alignment = TextAlignment.START), WidgetStyle(showBackground = false))
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(ClockSpec(style = ClockStyle.ANALOG_CLASSIC, showDate = true, dateStyle = DateStyle.NUMERIC, weatherEntityId = "weather.casa"), WidgetStyle(showBackground = false))
                        Tile(ClockSpec(style = ClockStyle.DIGITAL_BOLD, weatherEntityId = "weather.casa", alignment = TextAlignment.END), WidgetStyle())
                    }
                }
            }
        }
    }

    @Test
    fun cartaoCombinado() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Tile(
                        StackSpec(
                            items = listOf(
                                StackItem.Greeting("g", name = "Ana"),
                                StackItem.Clock("c"),
                                StackItem.Date("d"),
                                StackItem.Weather("w", "weather.casa", showHumidity = true),
                                StackItem.Entity("t", "sensor.sala_temperatura", title = "Sala", icon = "sofa"),
                                StackItem.Entity("p", "binary_sensor.porta_entrada"),
                            ),
                        ),
                        WidgetCatalog.defaultStyle(WidgetCatalog.kindOf(StackSpec())),
                    )
                    Column(Modifier.weight(1.2f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth().weight(0.6f)) {
                            Tile(
                                StackSpec(
                                    items = listOf(StackItem.Clock("c", ItemSize.LARGE, bold = true), StackItem.Weather("w", "weather.casa", ItemSize.MEDIUM)),
                                    arrangement = StackArrangement.HORIZONTAL, alignment = TextAlignment.CENTER,
                                ),
                                WidgetStyle(),
                            )
                        }
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            Tile(
                                StackSpec(
                                    items = listOf(StackItem.Text("t", ItemSize.MEDIUM, "Cozinha"), StackItem.Entity("l", "light.sala", ItemSize.SMALL), StackItem.Entity("c", "switch.cafeteira", ItemSize.SMALL, showName = false)),
                                    alignment = TextAlignment.CENTER, showIcons = true,
                                ),
                                WidgetStyle(),
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun appsEscolhidos() {
        val apps = listOf(testApp("YouTube", "com.yt"), testApp("Spotify", "com.sp"), testApp("Netflix", "com.nf"), testApp("Câmera", "com.cam"), testApp("Mapas", "com.map"))
        val chosen = apps.mapIndexed { i, a -> br.smarthome.launcher.model.AppShortcut("a$i", a.packageName, a.component.className, a.label) } +
            br.smarthome.launcher.model.AppShortcut("x", "com.removido", "com.removido.Main", "Removido")
        paparazzi.snapshot {
            // Modo de prévia: os ícones carregam na hora (sem corrotinas em segundo plano).
            ScreenshotFrame(env = TestEnvironment(apps = apps)) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalInspectionMode provides true) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().weight(0.7f)) {
                        Tile(br.smarthome.launcher.model.AppsSpec(chosen), WidgetStyle())
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(br.smarthome.launcher.model.AppsSpec(chosen.take(4), showLabels = false), WidgetStyle())
                        Tile(br.smarthome.launcher.model.AppsSpec(chosen.take(1)), WidgetStyle(showBackground = false))
                        Tile(br.smarthome.launcher.model.AppsSpec(emptyList()), WidgetStyle())
                    }
                }
                }
            }
        }
    }

    @Composable
    private fun RowScope.Tile(spec: WidgetSpec, style: WidgetStyle, weight: Float = 1f) {
        WidgetContainer(style, Modifier.weight(weight).fillMaxSize()) { WidgetBody(spec) }
    }

    private companion object {
        /** Alterada 25 min antes do horário fixo dos testes (21:42:30 de 07/12/2026, São Paulo). */
        val CHANGED = FixedTime.now().toEpochSecond() - 25 * 60.0

        fun entity(id: String, state: String, attributes: String) =
            EntityState(id, state, Json.parseToJsonElement(attributes).jsonObject, CHANGED, CHANGED)

        val ENTITIES = listOf(
            entity("weather.casa", "partlycloudy", """{"friendly_name":"Casa","temperature":27,"humidity":62,"wind_speed":12,"wind_speed_unit":"km/h","apparent_temperature":29,"temperature_unit":"°C"}"""),
            entity(
                "light.sala", "on",
                """{"friendly_name":"Luz da sala","brightness":180,"supported_color_modes":["color_temp","hs"],"color_mode":"color_temp","color_temp_kelvin":3000,
                   "min_color_temp_kelvin":2200,"max_color_temp_kelvin":6500}""",
            ),
            entity("sensor.sala_temperatura", "23.46", """{"friendly_name":"Temperatura da sala","unit_of_measurement":"°C","device_class":"temperature"}"""),
            entity("binary_sensor.porta_entrada", "off", """{"friendly_name":"Porta da entrada","device_class":"door"}"""),
            entity("switch.cafeteira", "on", """{"friendly_name":"Cafeteira"}"""),
        )
    }
}
