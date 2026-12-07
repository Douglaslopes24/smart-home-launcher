package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PanelsTest {

    @Test
    fun brilhoDaJanela() {
        assertNull("sem ajuste próprio, vale o do sistema", DisplaySettings().windowBrightness)
        assertEquals(0.4f, DisplaySettings(brightness = 0.4f).windowBrightness)
        assertEquals("nunca apaga a tela", DisplaySettings.MIN_BRIGHTNESS, DisplaySettings(brightness = 0f).windowBrightness)
        assertNull("no modo do aparelho todo, a janela segue o sistema", DisplaySettings(brightness = 0.4f, systemWide = true).windowBrightness)
        assertEquals("modo noturno vale em qualquer caso", 0.08f, DisplaySettings(brightness = 0.9f, systemWide = true, nightMode = true).windowBrightness)
    }

    private val luz = EntityShortcut("a", "light.sala")
    private val app = AppShortcut("b", "com.exemplo", "com.exemplo.Main", "Exemplo")
    private val cena = EntityShortcut("c", "scene.cinema")

    @Test
    fun adicionaSemRepetir() {
        val s = SideHandleSettings().addShortcut(luz).addShortcut(app)
        assertEquals(listOf("a", "b"), s.shortcuts.map { it.id })
        assertSame("mesma entidade com outro id", s, s.addShortcut(EntityShortcut("x", "light.sala")))
        assertSame("mesmo app", s, s.addShortcut(app.copy(id = "y")))
        assertEquals("mesmo app em outro perfil entra", 3, s.addShortcut(app.copy(id = "z", userSerial = 10)).shortcuts.size)
    }

    @Test
    fun moveERemove() {
        val s = SideHandleSettings(shortcuts = listOf(luz, app, cena))
        assertEquals(listOf("b", "a", "c"), s.moveShortcut("a", 1).shortcuts.map { it.id })
        assertEquals(listOf("c", "a", "b"), s.moveShortcut("c", -5).shortcuts.map { it.id })
        assertSame("já está no fim", s, s.moveShortcut("c", 1))
        assertEquals(listOf("a", "c"), s.removeShortcut("b").shortcuts.map { it.id })
    }

    @Test
    fun posicaoFicaLongeDasPontas() {
        assertEquals(0.08f, SideHandleSettings().withPosition(-1f).position)
        assertEquals(0.92f, SideHandleSettings().withPosition(2f).position)
    }

    @Test
    fun configuracoesAntigasContinuamValendo() {
        // Arquivo gravado antes desta etapa: os campos novos assumem o padrão.
        val old = """{"launcher":{"immersive":true},"homeAssistant":{"localUrl":"http://10.0.0.2:8123"}}"""
        val s = ModelJson.decodeFromString(AppSettings.serializer(), old)
        assertEquals(true, s.launcher.immersive)
        assertEquals(true, s.launcher.swipeDownQuickPanel)
        assertEquals(DisplaySettings(), s.display)
        assertEquals(SideHandleSettings(), s.sideHandle)
    }

    @Test
    fun atalhosIdaEVolta() {
        val s = AppSettings(sideHandle = SideHandleSettings(side = HandleSide.LEFT, shortcuts = listOf(luz.copy(title = "Sala"), app)))
        val json = ModelJson.encodeToString(AppSettings.serializer(), s)
        assertEquals(s, ModelJson.decodeFromString(AppSettings.serializer(), json))
        assert("\"type\":\"entity\"" in json && "\"type\":\"app\"" in json) { json }
    }
}
