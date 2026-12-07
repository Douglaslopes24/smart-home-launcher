package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessTest {

    private fun h(hour: Int, minute: Int = 0) = hour * 60 + minute
    private fun rule(id: String, vararg c: BrightnessCondition, action: BrightnessAction = BrightnessAction.Level(50)) =
        BrightnessRule(id, id, conditions = c.toList(), action = action)

    // Os exemplos da especificação.
    private val luzLigada = rule("luz", BrightnessCondition.EntityIs("light.quarto", "on"), action = BrightnessAction.Level(70))
    private val luzApagadaNoite = rule(
        "noite", BrightnessCondition.EntityIs("light.quarto", "off"), BrightnessCondition.Time(h(22), h(6)), action = BrightnessAction.Level(10),
    )
    private val ambiente = rule("ambiente", action = BrightnessAction.FollowAmbient(5, 100))
    private val settings = SmartBrightnessSettings(rules = listOf(luzLigada, luzApagadaNoite, ambiente))

    @Test
    fun exemplosDaEspecificacao() {
        val comLuz = BrightnessRules.evaluate(settings, BrightnessInputs(h(23), mapOf("light.quarto" to "on")))!!
        assertEquals("luz", comLuz.rule.id)
        assertEquals(0.7f, comLuz.level)

        val apagouAs23 = BrightnessRules.evaluate(settings, BrightnessInputs(h(23), mapOf("light.quarto" to "off")))!!
        assertEquals("noite", apagouAs23.rule.id)
        assertEquals(0.1f, apagouAs23.level)

        val apagouAs20 = BrightnessRules.evaluate(settings, BrightnessInputs(h(20), mapOf("light.quarto" to "off"), ambientLux = 300f))!!
        assertEquals("antes das 22h vale a luz ambiente", "ambiente", apagouAs20.rule.id)
    }

    @Test
    fun semDadoACondicaoNaoVale() {
        assertNull(
            "HA fora: a regra da lâmpada não vale",
            BrightnessRules.evaluate(SmartBrightnessSettings(rules = listOf(luzLigada)), BrightnessInputs(h(12))),
        )
        val semSensor = BrightnessRules.evaluate(SmartBrightnessSettings(rules = listOf(ambiente)), BrightnessInputs(h(12)))!!
        assertNull("regra vale, mas sem leitura não muda o brilho", semSensor.level)
    }

    @Test
    fun valoresEBateria() {
        val lux = BrightnessCondition.EntityValue("sensor.lux_sala", above = 100.0, below = 500.0)
        assertTrue(BrightnessRules.matches(lux, BrightnessInputs(0, mapOf("sensor.lux_sala" to "250"))))
        assertFalse(BrightnessRules.matches(lux, BrightnessInputs(0, mapOf("sensor.lux_sala" to "unavailable"))))
        assertFalse(BrightnessRules.matches(lux, BrightnessInputs(0, mapOf("sensor.lux_sala" to "500"))))
        val bat = BrightnessCondition.BatteryLow(20, onlyUnplugged = true)
        assertTrue(BrightnessRules.matches(bat, BrightnessInputs(0, batteryPercent = 15)))
        assertFalse(BrightnessRules.matches(bat, BrightnessInputs(0, batteryPercent = 15, charging = true)))
        assertTrue(BrightnessRules.matches(BrightnessCondition.PowerSave, BrightnessInputs(0, powerSave = true)))
        assertTrue(BrightnessRules.matches(BrightnessCondition.Ambient(belowLux = 5f), BrightnessInputs(0, ambientLux = 2f)))
    }

    @Test
    fun ordemEDesligadas() {
        val s = SmartBrightnessSettings(rules = listOf(luzLigada.copy(enabled = false), ambiente))
        assertEquals("ambiente", BrightnessRules.evaluate(s, BrightnessInputs(h(1), mapOf("light.quarto" to "on")))!!.rule.id)
        assertNull("tudo desligado", BrightnessRules.evaluate(s.copy(enabled = false), BrightnessInputs(h(1))))
        assertEquals(listOf("noite", "luz", "ambiente"), settings.moveRule("noite", -1).rules.map { it.id })
    }

    @Test
    fun curvaDaLuzAmbiente() {
        assertEquals(0.05f, BrightnessRules.ambientLevel(0f, 5, 100), 0.001f)
        assertEquals(1f, BrightnessRules.ambientLevel(5000f, 5, 100), 0.001f)
        val a = BrightnessRules.ambientLevel(10f, 5, 100)
        val b = BrightnessRules.ambientLevel(100f, 5, 100)
        assertTrue("mais luz, mais brilho", a < b)
        assertTrue("logarítmica: 100 lx já passa da metade", b > 0.6f)
    }

    @Test
    fun precedencia() {
        val manual = DisplaySettings(brightness = 0.5f)
        val noite = BrightnessDecision(luzApagadaNoite, 0.1f, night = false, dark = false)
        assertEquals(0.1f, BrightnessRules.effective(manual, noite, awake = false, manualOverride = null).windowBrightness)
        assertEquals("ajuste manual durante a regra", 0.3f, BrightnessRules.effective(manual, noite, false, 0.3f).windowBrightness)
        assertEquals("sem regra, vale o manual", 0.5f, BrightnessRules.effective(manual, null, false, null).windowBrightness)
        val escura = BrightnessDecision(rule("escura", action = BrightnessAction.Dark), DisplaySettings.MIN_BRIGHTNESS, night = false, dark = true)
        assertTrue(BrightnessRules.effective(manual, escura, awake = false, manualOverride = null).dark)
        val acordada = BrightnessRules.effective(manual, escura, awake = true, manualOverride = null)
        assertFalse("um toque acende", acordada.dark)
        assertEquals(0.5f, acordada.windowBrightness)
        val modoNoturnoManual = BrightnessRules.effective(manual.copy(nightMode = true), noite, false, null)
        assertTrue("modo noturno ligado à mão vence", modoNoturnoManual.nightMode)
        assertEquals(manual.nightBrightness, modoNoturnoManual.windowBrightness)
    }

    @Test
    fun idaEVolta() {
        val s = AppSettings(
            brightness = settings.upsert(rule("escura", BrightnessCondition.PowerSave, BrightnessCondition.BatteryLow(), action = BrightnessAction.Dark)),
        )
        val json = ModelJson.encodeToString(AppSettings.serializer(), s)
        assertEquals(s, ModelJson.decodeFromString(AppSettings.serializer(), json))
        assertEquals(setOf("light.quarto"), s.brightness.entityIds)
        assertTrue(s.brightness.usesAmbient)
    }
}
