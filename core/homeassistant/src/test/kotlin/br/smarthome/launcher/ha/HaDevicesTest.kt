package br.smarthome.launcher.ha

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaDevicesTest {

    private fun entity(id: String, state: String, attrs: String = "{}") =
        EntityState(id, state, Json.parseToJsonElement(attrs) as JsonObject, 0.0, 0.0)

    @Test
    fun `luz só liga-desliga não oferece brilho nem cor`() {
        val caps = LightCapabilities.of(entity("light.a", "on", """{"supported_color_modes":["onoff"]}"""))
        assertFalse(caps.brightness)
        assertFalse(caps.colorTemp)
        assertFalse(caps.color)
    }

    @Test
    fun `luz rgb com temperatura de cor`() {
        val e = entity(
            "light.b", "on",
            """{"supported_color_modes":["color_temp","hs"],"brightness":128,"min_color_temp_kelvin":2700,"max_color_temp_kelvin":6000,"rgb_color":[255,200,100]}""",
        )
        val caps = LightCapabilities.of(e)
        assertTrue(caps.brightness && caps.colorTemp && caps.color)
        assertEquals(2700, caps.minKelvin)
        assertEquals(6000, caps.maxKelvin)
        assertEquals(50, e.brightnessPercent())
        assertEquals(Triple(255, 200, 100), e.rgbColor())
    }

    @Test
    fun `luz antiga sem modos mas com brilho é regulável e apagada não tem brilho`() {
        assertTrue(LightCapabilities.of(entity("light.c", "on", """{"brightness":10}""")).brightness)
        assertNull(entity("light.c", "off", """{"brightness":10}""").brightnessPercent())
    }

    @Test
    fun `climatização lê modos conforme recursos e arredonda ao passo`() {
        val e = entity(
            "climate.sala", "cool",
            """{"supported_features":41,"hvac_modes":["off","cool","heat"],"fan_modes":["auto","low"],"swing_modes":["on","off"],
               "preset_modes":["eco"],"temperature":23,"current_temperature":26.4,"min_temp":16,"max_temp":30,"target_temp_step":1}""",
        )
        val info = ClimateInfo.of(e)
        assertTrue(info.supportsTarget)
        assertFalse(info.supportsRange)
        assertEquals(listOf("auto", "low"), info.fanModes)
        assertEquals(listOf("on", "off"), info.swingModes)
        assertTrue(info.presetModes.isEmpty()) // 41 = alvo + ventilador + oscilação, sem predefinições
        assertEquals(24.0, info.clamp(23.6), 0.0)
        assertEquals(30.0, info.clamp(31.0), 0.0)
        assertEquals(16.0, info.clamp(10.0), 0.0)
    }

    @Test
    fun `passo padrão de meio grau`() {
        val info = ClimateInfo.of(entity("climate.q", "heat", """{"supported_features":1,"temperature":21}"""))
        assertEquals(21.5, info.clamp(21.4), 0.0)
    }

    @Test
    fun `alarme com código numérico e modos suportados`() {
        val info = AlarmInfo.of(entity("alarm_control_panel.casa", "armed_away", """{"supported_features":3,"code_format":"number","code_arm_required":false}"""))
        assertTrue(info.armed)
        assertTrue(info.needsCodeToDisarm)
        assertFalse(info.needsCodeToArm)
        assertEquals(listOf(AlarmArmMode.HOME, AlarmArmMode.AWAY), info.armModes)
    }

    @Test
    fun `mídia sem seleção de fonte não lista fontes`() {
        val info = MediaInfo.of(entity("media_player.tv", "playing", """{"supported_features":1,"source_list":["HDMI"],"media_title":"Jornal","volume_level":0.4}"""))
        assertTrue(info.playing)
        assertTrue(info.sources.isEmpty())
        assertEquals("Jornal", info.title)
        assertEquals(0.4f, info.volume!!, 0.001f)
    }

    @Test
    fun `previsão do evento e escolha do tipo`() {
        val event = Json.parseToJsonElement(
            """{"type":"daily","forecast":[{"datetime":"2026-12-08T03:00:00+00:00","condition":"rainy","temperature":28,"templow":19,"precipitation_probability":80},{"condition":"sunny"}]}""",
        ) as JsonObject
        val list = Forecasts.parse(event)
        assertEquals(1, list.size) // item sem data é descartado
        assertEquals("rainy", list[0].condition)
        assertEquals(19.0, list[0].templow!!, 0.0)

        val both = entity("weather.casa", "sunny", """{"supported_features":3}""")
        assertEquals("hourly", Forecasts.typeFor(both, preferHourly = true))
        assertEquals("daily", Forecasts.typeFor(both, preferHourly = false))
        assertEquals("hourly", Forecasts.typeFor(entity("weather.h", "sunny", """{"supported_features":2}"""), preferHourly = false))
        assertNull(Forecasts.typeFor(entity("weather.n", "sunny"), preferHourly = false))
    }

    @Test
    fun `comandos de luz limitam faixa`() {
        assertEquals("""{"brightness_pct":100}""", LightCommands.brightness(150).toString())
        assertEquals("""{"hs_color":[360.0,50.0]}""", LightCommands.hs(400f, 50f).toString())
    }
}
