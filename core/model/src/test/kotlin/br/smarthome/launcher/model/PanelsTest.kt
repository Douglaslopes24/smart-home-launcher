package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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

    @Test
    fun `atalhos antigos viram a primeira seção ao editar`() {
        val old = SideHandleSettings().addShortcut(luz).addShortcut(app)
        assertEquals(listOf(SideHandleSettings.LEGACY_SECTION_ID), old.effectiveSections.map { it.id })
        assertEquals(listOf("a", "b"), old.effectiveSections.single().items.map { it.id })

        val s = old.addSection(ShortcutSection("cenas", "Cenas", SectionLayout.ICONS))
            .addToSection("cenas", cena)
            .addToSection("cenas", EntityShortcut("x", "scene.cinema"))
        assertEquals(2, s.sections!!.size)
        assertTrue("antigos migrados, sem duplicar", s.shortcuts.isEmpty())
        assertEquals(listOf("c"), s.sections!![1].items.map { it.id })
        assertEquals(listOf("b", "a"), s.moveInSection(SideHandleSettings.LEGACY_SECTION_ID, "a", 1).sections!![0].items.map { it.id })
        assertEquals(listOf("cenas", SideHandleSettings.LEGACY_SECTION_ID), s.moveSection("cenas", -1).sections!!.map { it.id })
        assertEquals("Favoritos", s.renameSection(SideHandleSettings.LEGACY_SECTION_ID, "Favoritos").sections!![0].title)
        assertEquals(SectionLayout.LIST, s.setSectionLayout("cenas", SectionLayout.LIST).sections!![1].layout)
        assertEquals(listOf("cenas"), s.removeSection(SideHandleSettings.LEGACY_SECTION_ID).sections!!.map { it.id })
        assertTrue(s.removeFromSection("cenas", "c").sections!![1].items.isEmpty())
    }

    @Test
    fun `mesmo alvo vale para páginas, perfis e ações`() {
        assertTrue(ActionShortcut("1", PanelAction.LOCK).sameTarget(ActionShortcut("2", PanelAction.LOCK)))
        assertTrue(PageShortcut("1", "p").sameTarget(PageShortcut("2", "p")))
        assertTrue(ProfileShortcut("1", "f").sameTarget(ProfileShortcut("2", "f")))
        val s = SideHandleSettings().addSection(ShortcutSection("n", "Navegar"))
            .addToSection("n", PageShortcut("1", "p")).addToSection("n", PageShortcut("2", "p"))
        assertEquals(1, s.sections!!.single { it.id == "n" }.items.size)
    }

    @Test
    fun `painel com seções sobrevive ao JSON`() {
        val s = SideHandleSettings(
            sections = listOf(ShortcutSection("s", "Sala", SectionLayout.LARGE, listOf(luz, PageShortcut("p", "pg"), ActionShortcut("a", PanelAction.NIGHT_MODE)))),
            headerWeatherEntityId = "weather.casa", panelWidth = PanelWidth.WIDE, useTabs = true,
        )
        assertEquals(s, ModelJson.decodeFromString(SideHandleSettings.serializer(), ModelJson.encodeToString(SideHandleSettings.serializer(), s)))
    }
}
