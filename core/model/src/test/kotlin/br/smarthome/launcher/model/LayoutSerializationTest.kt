package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSerializationTest {

    @Test
    fun `documento padrão sobrevive a ida e volta em JSON`() {
        val doc = DefaultLayouts.document()
        val json = ModelJson.encodeToString(LayoutDocument.serializer(), doc)
        val back = ModelJson.decodeFromString(LayoutDocument.serializer(), json)
        assertEquals(doc, back)
        assertTrue(json.contains("\"type\":\"clock\""))
    }

    @Test
    fun `campos desconhecidos e ausentes não quebram a leitura`() {
        val json = """
            {"activeProfileId":"p","futureField":42,"profiles":[{"id":"p","name":"P","pages":[
              {"id":"g","name":"G","widgets":[
                {"id":"w","portrait":{"x":0,"y":0,"w":0.5,"h":0.2},"landscape":{"x":0,"y":0,"w":0.3,"h":0.3},
                 "spec":{"type":"clock","style":"ANALOG_MINIMAL","novidade":true}}
              ]}
            ]}]}
        """.trimIndent()
        val doc = ModelJson.decodeFromString(LayoutDocument.serializer(), json)
        val widget = doc.activeProfile.pages.single().widgets.single()
        assertEquals(ClockStyle.ANALOG_MINIMAL, (widget.spec as ClockSpec).style)
        assertEquals(WidgetStyle(), widget.style)
    }

    @Test
    fun `frame clamped mantém widget inteiro na tela`() {
        val f = Frame(0.9f, -0.2f, 0.5f, 0.01f).clamped()
        assertEquals(0.5f, f.x, 1e-6f)
        assertEquals(0f, f.y, 1e-6f)
        assertEquals(Frame.MIN_SIZE, f.h, 1e-6f)
    }

    @Test
    fun `duplicar cria novo id e não altera o original`() {
        val page = DefaultLayouts.document().activeProfile.pages.first()
        val original = page.widgets.first()
        val result = page.duplicateWidget(original.id, "novo")
        assertEquals(page.widgets.size + 1, result.widgets.size)
        val dup = result.widgets.last()
        assertEquals("novo", dup.id)
        assertEquals(original.spec, dup.spec)
        assertNotEquals(original.portrait, dup.portrait)
        assertEquals(original, result.widgets.first())
    }

    @Test
    fun `ordem de desenho muda com trazer para frente`() {
        val page = DefaultLayouts.document().activeProfile.pages.first()
        val first = page.widgets.first().id
        assertEquals(first, page.bringToFront(first).widgets.last().id)
        assertEquals(first, page.bringToFront(first).sendToBack(first).widgets.first().id)
    }
}
