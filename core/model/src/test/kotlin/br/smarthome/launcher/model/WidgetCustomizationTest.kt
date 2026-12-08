package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCustomizationTest {

    @Test
    fun `nível de detalhe define as partes até o usuário escolher uma a uma`() {
        val simple = WidgetStyle().withDetail(WidgetDetail.SIMPLE)
        assertTrue(simple.shows(WidgetPart.NAME))
        assertFalse(simple.shows(WidgetPart.CONTROLS))

        val custom = simple.togglePart(WidgetPart.CONTROLS).togglePart(WidgetPart.ICON)
        assertTrue(custom.shows(WidgetPart.CONTROLS))
        assertFalse(custom.shows(WidgetPart.ICON))

        // Trocar o nível descarta as escolhas avulsas.
        val full = custom.withDetail(WidgetDetail.FULL)
        assertNull(full.parts)
        assertTrue(WidgetPart.entries.all(full::shows))
    }

    @Test
    fun `padrão mantém o visual de antes`() {
        val style = WidgetStyle()
        assertEquals(WidgetDetail.STANDARD, style.detail)
        assertFalse("detalhes extras só no completo", style.shows(WidgetPart.INFO))
        assertTrue(style.shows(WidgetPart.CONTROLS) && style.shows(WidgetPart.BAR))
    }

    @Test
    fun `cartão combinado adiciona, move, troca e remove itens`() {
        var card = StackSpec(items = emptyList())
        card = card.add(StackItem.Clock("a")).add(StackItem.Weather("b", "weather.casa")).add(StackItem.Text("c", text = "Oi"))
        assertEquals(listOf("weather.casa"), card.entityIds)
        card = card.move("c", -2)
        assertEquals(listOf("c", "a", "b"), card.items.map { it.id })
        card = card.replace(StackItem.Text("c", ItemSize.LARGE, "Olá"))
        assertEquals("Olá", (card.items.first() as StackItem.Text).text)
        card = card.remove("a")
        assertEquals(listOf("c", "b"), card.items.map { it.id })
        assertEquals(card, card.move("zz", 1))
    }

    @Test
    fun `novos campos sobrevivem ao JSON e layouts antigos abrem iguais`() {
        val widget = Widget(
            "w", Frame(0f, 0f, 0.5f, 0.2f), Frame(0f, 0f, 0.3f, 0.3f),
            StackSpec(items = listOf(StackItem.Clock("a", bold = true), StackItem.Entity("b", "sensor.t", icon = "thermometer", showName = false), StackItem.Greeting("g", name = "Ana"))),
            WidgetStyle(icon = "sofa", detail = WidgetDetail.SIMPLE, parts = setOf(WidgetPart.NAME)),
        )
        val json = ModelJson.encodeToString(Widget.serializer(), widget)
        assertEquals(widget, ModelJson.decodeFromString(Widget.serializer(), json))

        val clock = ClockSpec(weatherEntityId = "weather.casa", greeting = true, dateStyle = DateStyle.NUMERIC, style = ClockStyle.DIGITAL_GLOW)
        assertEquals(listOf("weather.casa"), clock.entityIds)
        assertEquals(clock, ModelJson.decodeFromString(WidgetSpec.serializer(), ModelJson.encodeToString(WidgetSpec.serializer(), clock)))

        val old = ModelJson.decodeFromString(WidgetSpec.serializer(), """{"type":"clock","style":"DIGITAL_BOLD","showDate":true}""") as ClockSpec
        assertEquals(DateStyle.LONG, old.dateStyle)
        assertNull(old.weatherEntityId)
        assertEquals(TextAlignment.CENTER, old.alignment)
    }

    @Test
    fun `cada tipo oferece só as partes que tem`() {
        assertTrue(WidgetCatalog.parts(WidgetKind.CLOCK).isEmpty())
        assertTrue(WidgetPart.BAR in WidgetCatalog.parts(WidgetKind.LIGHT))
        assertFalse(WidgetPart.BAR in WidgetCatalog.parts(WidgetKind.TOGGLE))
        assertFalse("na cortina os botões são o rodapé", WidgetPart.BAR in WidgetCatalog.parts(WidgetKind.COVER))
        assertTrue(WidgetCatalog.iconCustomizable(WidgetKind.SENSOR))
        assertFalse(WidgetCatalog.iconCustomizable(WidgetKind.CAMERA))
        assertEquals(WidgetKind.STACK, WidgetCatalog.kindOf(StackSpec()))
    }

    @Test
    fun `apps escolhidos sem repetir, com ordem e grade automática`() {
        val tv = AppShortcut("a", "com.tv", "com.tv.Main", "TV")
        var spec = AppsSpec().add(tv).add(AppShortcut("b", "com.mapa", "com.mapa.Main", "Mapa")).add(tv.copy(id = "c"))
        assertEquals(listOf("a", "b"), spec.apps.map { it.id })
        spec = spec.move("b", -1)
        assertEquals(listOf("b", "a"), spec.apps.map { it.id })
        assertEquals(listOf("a"), spec.remove("b").apps.map { it.id })
        // Faixa larga: tudo numa linha; quadrado com 4: 2 × 2.
        assertEquals(4, AppGrid.columns(4, 800f, 200f))
        assertEquals(2, AppGrid.columns(4, 400f, 400f))
        assertEquals(3, AppGrid.columns(4, 400f, 400f, requested = 3))
        assertFalse("gaveta desligada por padrão", LauncherBehavior().appDrawerEnabled)
    }
}
