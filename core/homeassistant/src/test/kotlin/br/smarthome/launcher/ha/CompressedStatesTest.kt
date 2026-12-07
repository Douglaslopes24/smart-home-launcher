package br.smarthome.launcher.ha

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompressedStatesTest {

    private fun obj(text: String) = Json.parseToJsonElement(text) as JsonObject

    private val initial = CompressedStates.apply(
        emptyMap(),
        obj("""{"a":{"climate.quarto":{"s":"cool","a":{"temperature":22,"current_temperature":25.5,"hvac_modes":["off","cool"]},"c":"x","lc":100.0,"lu":150.0}}}"""),
        replace = true,
    )

    @Test
    fun `estado completo comprimido`() {
        val climate = initial.getValue("climate.quarto")
        assertEquals("cool", climate.state)
        assertEquals("climate", climate.domain)
        assertEquals(100.0, climate.lastChanged, 0.0)
        assertEquals(150.0, climate.lastUpdated, 0.0)
        assertEquals(listOf("off", "cool"), climate.attributes.stringList("hvac_modes"))
    }

    @Test
    fun `só last_updated muda quando o estado não muda`() {
        val next = CompressedStates.apply(initial, obj("""{"c":{"climate.quarto":{"+":{"lu":200.0,"a":{"current_temperature":24.0}}}}}"""))
        val climate = next.getValue("climate.quarto")
        assertEquals("cool", climate.state)
        assertEquals(100.0, climate.lastChanged, 0.0)
        assertEquals(200.0, climate.lastUpdated, 0.0)
        assertEquals(24.0, climate.attributes.double("current_temperature")!!, 0.0)
        assertEquals(22, climate.attributes.int("temperature"))
    }

    @Test
    fun `mudança de estado atualiza os dois timestamps`() {
        val next = CompressedStates.apply(initial, obj("""{"c":{"climate.quarto":{"+":{"s":"off","lc":300.0}}}}"""))
        assertEquals(300.0, next.getValue("climate.quarto").lastUpdated, 0.0)
    }

    @Test
    fun `diferença para entidade desconhecida é ignorada`() {
        val next = CompressedStates.apply(initial, obj("""{"c":{"light.nova":{"+":{"s":"on"}}}}"""))
        assertFalse(next.containsKey("light.nova"))
    }

    @Test
    fun `substituir descarta entidades antigas`() {
        val next = CompressedStates.apply(initial, obj("""{"a":{"light.x":{"s":"on","a":{},"lc":1.0}}}"""), replace = true)
        assertEquals(setOf("light.x"), next.keys)
    }

    @Test
    fun `state_changed com new_state nulo remove`() {
        val full = CompressedStates.applyStateChanged(
            initial,
            obj("""{"data":{"entity_id":"climate.quarto","new_state":null}}"""),
        )
        assertTrue(full.isEmpty())
    }
}
