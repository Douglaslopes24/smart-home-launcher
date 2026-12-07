package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.brightness.RuleEditor
import br.smarthome.launcher.feature.settings.brightness.SmartBrightnessContent
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.BrightnessAction
import br.smarthome.launcher.model.BrightnessCondition
import br.smarthome.launcher.model.BrightnessDecision
import br.smarthome.launcher.model.BrightnessRule
import br.smarthome.launcher.model.SmartBrightnessSettings
import br.smarthome.launcher.model.ThemeSettings
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Regras de exemplo, só para as capturas. */
class BrightnessScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 5200), showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private val entities = mapOf(
        "light.quarto" to EntityState("light.quarto", "off", buildJsonObject { put("friendly_name", JsonPrimitive("Luz do quarto")) }, 0.0, 0.0),
    )
    private val luz = BrightnessRule("luz", "Luz do quarto acesa", conditions = listOf(BrightnessCondition.EntityIs("light.quarto", "on")), action = BrightnessAction.Level(70))
    private val noite = BrightnessRule(
        "noite", "Noite com a luz apagada",
        conditions = listOf(BrightnessCondition.EntityIs("light.quarto", "off"), BrightnessCondition.Time(22 * 60, 6 * 60)),
        action = BrightnessAction.Level(10),
    )
    private val ambiente = BrightnessRule("amb", "Luz ambiente", action = BrightnessAction.FollowAmbient(5, 100))
    private val settings = SmartBrightnessSettings(rules = listOf(luz, noite, ambiente))

    @Test
    fun listaDeRegras() {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Brilho inteligente", onBack = {}, subtitle = "A primeira regra que vale decide o brilho") {
                    SmartBrightnessContent(
                        settings, BrightnessDecision(noite, 0.1f, night = false, dark = false), lux = 12f, hasLightSensor = true, entities = entities,
                        onChange = {}, onEdit = {}, onAdd = {},
                    )
                }
            }
        }
    }

    @Test
    fun editorDeRegra() {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Regra de brilho", onBack = {}, subtitle = noite.name) {
                    RuleEditor(noite, entities, hasLightSensor = true, lux = 12f, onChange = {}, onDelete = {})
                }
            }
        }
    }
}
