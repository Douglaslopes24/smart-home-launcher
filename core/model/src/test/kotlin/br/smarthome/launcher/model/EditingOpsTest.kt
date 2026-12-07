package br.smarthome.launcher.model

import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditingOpsTest {

    private fun page(vararg widgets: Widget) = Page("p", "Início", widgets.toList())

    private fun entityFor(kind: WidgetKind) = if (kind.needsEntity) "${kind.domains.first()}.teste" else null

    @Test
    fun `novo widget entra centralizado e dentro da tela nas duas orientações`() {
        WidgetKind.entries.forEach { kind ->
            val w = WidgetCatalog.create(kind, "id", page(), entityFor(kind))
            listOf(w.portrait, w.landscape).forEach { f ->
                assertTrue("$kind fora da tela: $f", f.x >= 0f && f.y >= 0f && f.right <= 1.0001f && f.bottom <= 1.0001f)
                assertEquals(0.5f, f.centerX, 0.001f)
            }
            assertEquals(kind, WidgetCatalog.kindOf(w.spec))
        }
    }

    @Test
    fun `adicionar duas vezes não sobrepõe exatamente`() {
        val first = WidgetCatalog.create(WidgetKind.TEXT, "a", page())
        val second = WidgetCatalog.create(WidgetKind.TEXT, "b", page(first))
        assertNotEquals(first.portrait.x, second.portrait.x)
        assertNotEquals(first.landscape.y, second.landscape.y)
    }

    @Test
    fun `todos os tipos sobrevivem ao JSON com nome estável`() {
        val p = page(*WidgetKind.entries.map { WidgetCatalog.create(it, it.name, page(), entityFor(it)) }.toTypedArray())
        val json = ModelJson.encodeToString(p)
        assertEquals(p, ModelJson.decodeFromString<Page>(json))
        listOf("clock", "date", "connectivity", "text", "sensor", "weather", "light", "climate", "toggle", "action", "cover", "media", "alarm", "camera")
            .forEach { assertTrue("faltou $it", json.contains("\"type\":\"$it\"")) }
    }

    @Test
    fun `widget do Home Assistant aponta para a entidade e troca de entidade`() {
        val w = WidgetCatalog.create(WidgetKind.LIGHT, "l", page(), "light.sala")
        val spec = w.spec as EntityWidgetSpec
        assertEquals(listOf("light.sala"), spec.entityIds)
        assertEquals("light.quarto", spec.withEntity("light.quarto").entityId)
        assertEquals("Teto", spec.withTitle("Teto").title)
        assertEquals(WidgetKind.LIGHT, WidgetCatalog.kindForDomain("light"))
        assertEquals(WidgetKind.SENSOR, WidgetCatalog.kindForDomain("binary_sensor"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `widget do Home Assistant sem entidade é recusado`() {
        WidgetCatalog.create(WidgetKind.CLIMATE, "x", page())
    }

    @Test
    fun `páginas adicionar, mover, renomear e remover`() {
        var profile = Profile("pr", "Principal", listOf(Page("a", "A"), Page("b", "B")))
        profile = profile.addPage(Page("c", "C"))
        assertEquals(listOf("a", "b", "c"), profile.pages.map { it.id })
        profile = profile.movePage("c", -2)
        assertEquals(listOf("c", "a", "b"), profile.pages.map { it.id })
        profile = profile.movePage("c", -1) // já na ponta
        assertEquals(listOf("c", "a", "b"), profile.pages.map { it.id })
        profile = profile.renamePage("a", "Sala")
        assertEquals("Sala", profile.pages[1].name)
        profile = profile.removePage("c").removePage("a")
        assertEquals(listOf("b"), profile.pages.map { it.id })
        assertEquals(profile, profile.removePage("b")) // nunca fica sem página
    }

    @Test
    fun `copiar posições de retrato para paisagem`() {
        val w = Widget("w", Frame(0.1f, 0.1f, 0.5f, 0.2f), Frame(0.6f, 0.6f, 0.3f, 0.3f), TextSpec())
        val copied = page(w).copyFrames(ScreenOrientation.PORTRAIT).widgets.single()
        assertEquals(w.portrait, copied.landscape)
        assertEquals(w.portrait, copied.portrait)
    }

    @Test
    fun `ocultar e mover widget`() {
        val w = Widget("w", Frame(0.1f, 0.1f, 0.5f, 0.2f), Frame(0.1f, 0.1f, 0.5f, 0.2f), TextSpec())
        val f = Frame(0.2f, 0.3f, 0.4f, 0.1f)
        val p = page(w).setHidden("w", true).setFrame("w", ScreenOrientation.LANDSCAPE, f)
        assertTrue(p.widgets.single().hidden)
        assertEquals(f, p.widgets.single().landscape)
        assertEquals(w.portrait, p.widgets.single().portrait)
    }
}
