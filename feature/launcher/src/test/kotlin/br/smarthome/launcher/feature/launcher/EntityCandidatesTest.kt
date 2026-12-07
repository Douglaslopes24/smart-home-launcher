package br.smarthome.launcher.feature.launcher

import br.smarthome.launcher.feature.launcher.editor.entityCandidates
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.WidgetKind
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class EntityCandidatesTest {

    private fun entity(id: String, name: String) =
        EntityState(id, "on", buildJsonObject { put("friendly_name", JsonPrimitive(name)) }, 0.0, 0.0)

    private val all = listOf(
        entity("light.sala", "Luz da sala"),
        entity("light.quarto", "Abajur do quarto"),
        entity("switch.cafeteira", "Cafeteira"),
        entity("input_boolean.ferias", "Modo férias"),
        entity("sensor.sala", "Temperatura da sala"),
    )

    @Test
    fun soOsDominiosDoTipo() {
        assertEquals(listOf("light.quarto", "light.sala"), entityCandidates(all, WidgetKind.LIGHT.domains, emptySet(), "").map { it.entityId })
        assertEquals(
            listOf("switch.cafeteira", "input_boolean.ferias"),
            entityCandidates(all, WidgetKind.TOGGLE.domains, emptySet(), "").map { it.entityId },
        )
    }

    @Test
    fun marcadasNaDescobertaVemPrimeiro() {
        val result = entityCandidates(all, WidgetKind.LIGHT.domains, setOf("light.sala"), "")
        assertEquals(listOf("light.sala", "light.quarto"), result.map { it.entityId })
    }

    @Test
    fun buscaPorNomeOuIdSemDiferenciarMaiusculas() {
        assertEquals(listOf("light.sala"), entityCandidates(all, WidgetKind.LIGHT.domains, emptySet(), "  SALA ").map { it.entityId })
        assertEquals(listOf("light.quarto"), entityCandidates(all, WidgetKind.LIGHT.domains, emptySet(), "abajur").map { it.entityId })
        assertEquals(emptyList<String>(), entityCandidates(all, WidgetKind.LIGHT.domains, emptySet(), "garagem").map { it.entityId })
    }
}
