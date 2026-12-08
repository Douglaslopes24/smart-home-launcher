package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.data.BatteryStatus
import br.smarthome.launcher.data.DeviceInfo
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.RadioState
import br.smarthome.launcher.data.StorageStatus
import br.smarthome.launcher.data.SystemBrightnessState
import br.smarthome.launcher.data.SystemScreen
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.feature.launcher.panels.HandleVisual
import br.smarthome.launcher.feature.launcher.panels.QuickPanel
import br.smarthome.launcher.feature.launcher.panels.QuickPanelActions
import br.smarthome.launcher.feature.launcher.panels.QuickPanelState
import br.smarthome.launcher.feature.launcher.panels.SideHandle
import br.smarthome.launcher.feature.launcher.panels.SidePanel
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.AppShortcut
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.DisplaySettings
import br.smarthome.launcher.model.EntityShortcut
import br.smarthome.launcher.model.HandleSide
import br.smarthome.launcher.model.HandleStyle
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.ThemeMode
import com.android.resources.ScreenOrientation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Painel rápido, painel de atalhos e a seta lateral. Dados fixos, só para as capturas. */
class PanelsScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private object NoActions : QuickPanelActions {
        override fun close() {}
        override fun reconnectHomeAssistant() {}
        override fun openHomeAssistantSettings() {}
        override fun openSystem(screen: SystemScreen) {}
        override fun previewBrightness(level: Float) {}
        override fun commitBrightness(level: Float) {}
        override fun automaticBrightness() {}
        override fun setSystemWideBrightness(enabled: Boolean) {}
        override fun setNightMode(enabled: Boolean) {}
        override fun setKeepScreenOn(enabled: Boolean) {}
        override fun setThemeMode(mode: ThemeMode) {}
        override fun editHome() {}
        override fun openSettings() {}
        override fun openWallpaper() {}
        override fun toggleLock() {}
        override fun switchProfile(id: String) {}
    }

    private fun state(
        ha: HaConnectionState = HaConnectionState.Connected("http://192.168.0.10:8123", "2026.12.0"),
        display: DisplaySettings = DisplaySettings(brightness = 0.62f),
        canWrite: Boolean = false,
    ) = QuickPanelState(
        ha = ha,
        network = NetworkStatus(Transport.WIFI, internet = true, signalLevel = 4),
        wifi = RadioState.ON,
        bluetooth = RadioState.OFF,
        battery = BatteryStatus(percent = 82, charging = true, plugged = true),
        powerSave = false,
        display = display,
        systemBrightness = SystemBrightnessState(level = 0.4f, automatic = true),
        canWriteSystemBrightness = canWrite,
        keepScreenOn = true,
        themeMode = ThemeMode.DARK,
        device = DeviceInfo("Google Pixel Tablet", "Android 15 (API 35)"),
        addresses = listOf("192.168.0.23"),
        storage = StorageStatus(freeBytes = 23_400_000_000, totalBytes = 64_000_000_000),
    )

    @Test
    fun painelRapido() {
        val page = DefaultLayouts.document().activeProfile.pages.first()
        paparazzi.snapshot {
            ScreenshotFrame {
                PageCanvas(page)
                QuickPanel(state(), NoActions)
            }
        }
    }

    @Test
    fun painelRapidoTabletDesconectadoModoNoturno() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE))
        val ha = HaConnectionState.Disconnected("Servidor recusou a conexão", retryAtMillis = null)
        paparazzi.snapshot {
            ScreenshotFrame {
                QuickPanel(state(ha = ha, display = DisplaySettings(nightMode = true), canWrite = true), NoActions)
            }
        }
    }

    private val shortcuts = SideHandleSettings(
        shortcuts = listOf(
            EntityShortcut("1", "light.sala"),
            EntityShortcut("2", "scene.cinema"),
            EntityShortcut("3", "climate.ar_quarto"),
            EntityShortcut("4", "switch.cafeteira", title = "Café"),
            AppShortcut("5", "com.exemplo.cameras", "com.exemplo.cameras.Main", "Câmeras"),
        ),
    )

    private fun entity(id: String, state: String, attributes: String) =
        EntityState(id, state, Json.parseToJsonElement(attributes).jsonObject, 0.0, 0.0)

    private val env = TestEnvironment(
        entityMap = listOf(
            entity("light.sala", "on", """{"friendly_name":"Luz da sala","brightness":200,"supported_color_modes":["brightness"]}"""),
            entity("scene.cinema", "2026-12-07T20:00:00+00:00", """{"friendly_name":"Modo cinema"}"""),
            entity(
                "climate.ar_quarto", "cool",
                """{"friendly_name":"Ar do quarto","hvac_modes":["off","cool"],"temperature":22,"current_temperature":24,"hvac_action":"cooling",
                   "min_temp":16,"max_temp":30,"target_temp_step":1,"supported_features":385}""",
            ),
            entity("switch.cafeteira", "on", """{"friendly_name":"Cafeteira"}"""),
        ).associateBy { it.entityId },
    )

    @Test
    fun painelDeAtalhos() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                SidePanel(shortcuts, apps = emptyList(), loadIcon = { _, _ -> null }, onLaunchApp = {}, onUpdate = {}, onClose = {})
            }
        }
    }

    @Test
    fun personalizarAtalhos() {
        paparazzi.snapshot {
            ScreenshotFrame(env = env) {
                SidePanel(
                    shortcuts.copy(side = HandleSide.LEFT), apps = emptyList(), loadIcon = { _, _ -> null },
                    onLaunchApp = {}, onUpdate = {}, onClose = {}, startEditing = true,
                )
            }
        }
    }

    private val host = object : br.smarthome.launcher.feature.launcher.panels.SidePanelHost {
        override val pages = listOf(br.smarthome.launcher.feature.launcher.panels.NamedTarget("p1", "Início"), br.smarthome.launcher.feature.launcher.panels.NamedTarget("p2", "Segurança"))
        override val profiles = listOf(br.smarthome.launcher.feature.launcher.panels.NamedTarget("dia", "Dia"), br.smarthome.launcher.feature.launcher.panels.NamedTarget("noite", "Noite"))
        override val activeProfileId = "dia"
        override val nightMode = true
    }

    private val sections = SideHandleSettings(
        headerWeatherEntityId = "weather.casa",
        sections = listOf(
            br.smarthome.launcher.model.ShortcutSection(
                "rapido", "Rápido", br.smarthome.launcher.model.SectionLayout.ICONS,
                listOf(
                    br.smarthome.launcher.model.ActionShortcut("a1", br.smarthome.launcher.model.PanelAction.NIGHT_MODE),
                    br.smarthome.launcher.model.ActionShortcut("a2", br.smarthome.launcher.model.PanelAction.CAMERAS),
                    br.smarthome.launcher.model.ActionShortcut("a3", br.smarthome.launcher.model.PanelAction.LOCK),
                    br.smarthome.launcher.model.EntityShortcut("e1", "scene.cinema"),
                ),
            ),
            br.smarthome.launcher.model.ShortcutSection(
                "sala", "Sala", br.smarthome.launcher.model.SectionLayout.LIST,
                listOf(EntityShortcut("l1", "light.sala"), EntityShortcut("l2", "switch.cafeteira", title = "Café"), EntityShortcut("l3", "climate.ar_quarto")),
            ),
            br.smarthome.launcher.model.ShortcutSection(
                "ir", "Ir para", br.smarthome.launcher.model.SectionLayout.GRID,
                listOf(
                    br.smarthome.launcher.model.PageShortcut("g1", "p2"),
                    br.smarthome.launcher.model.ProfileShortcut("g2", "noite"),
                    br.smarthome.launcher.model.PageShortcut("g3", "apagada"),
                ),
            ),
        ),
    )

    private val withWeather = TestEnvironment(
        entityMap = env.entities.value + (
            "weather.casa" to entity("weather.casa", "sunny", """{"friendly_name":"Casa","temperature":28,"temperature_unit":"°C"}""")
            ),
    )

    @Test
    fun painelComSecoes() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        paparazzi.snapshot {
            ScreenshotFrame(env = withWeather) {
                SidePanel(sections, apps = emptyList(), loadIcon = { _, _ -> null }, onLaunchApp = {}, onUpdate = {}, onClose = {}, host = host)
            }
        }
    }

    @Test
    fun painelEmAbas() {
        paparazzi.snapshot {
            ScreenshotFrame(env = withWeather) {
                SidePanel(
                    sections.copy(useTabs = true, panelWidth = br.smarthome.launcher.model.PanelWidth.WIDE, showHeader = false),
                    apps = emptyList(), loadIcon = { _, _ -> null }, onLaunchApp = {}, onUpdate = {}, onClose = {}, host = host,
                )
            }
        }
    }

    @Test
    fun personalizarSecoes() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(screenHeight = 3400))
        paparazzi.snapshot {
            ScreenshotFrame(env = withWeather) {
                SidePanel(sections, apps = emptyList(), loadIcon = { _, _ -> null }, onLaunchApp = {}, onUpdate = {}, onClose = {}, startEditing = true, host = host)
            }
        }
    }

    @Test
    fun aparenciasDaSeta() {
        paparazzi.snapshot {
            ScreenshotFrame {
                val page = DefaultLayouts.document().activeProfile.pages.first()
                PageCanvas(page)
                SideHandle(SideHandleSettings(position = 0.62f), onTap = {}, onLongPress = {}, onPull = {}, onMove = {})
                Column(Modifier.fillMaxWidth().padding(top = 520.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    HandleStyle.entries.forEach { style ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                HandleVisual(SideHandleSettings(side = HandleSide.LEFT, style = style), Modifier.align(AbsoluteAlignment.CenterLeft))
                            }
                            Text(style.label, color = LauncherTheme.colors.text)
                            Box(Modifier.weight(1f)) {
                                HandleVisual(SideHandleSettings(style = style), Modifier.align(AbsoluteAlignment.CenterRight))
                            }
                        }
                    }
                }
            }
        }
    }
}
