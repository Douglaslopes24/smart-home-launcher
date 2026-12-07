package br.smarthome.launcher.ha

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.OffsetDateTime

/**
 * Aplica os eventos de `subscribe_entities` — o formato comprimido que o frontend oficial
 * do Home Assistant usa, bem mais leve que `state_changed`:
 *
 * - `a`: entidades adicionadas/estado completo (`s` estado, `a` atributos, `lc` last_changed,
 *        `lu` last_updated quando diferente de `lc`);
 * - `c`: diferenças (`+` o que mudou, `-` atributos removidos);
 * - `r`: entidades removidas.
 */
object CompressedStates {

    fun apply(current: Map<String, EntityState>, event: JsonObject, replace: Boolean = false): Map<String, EntityState> {
        val result = if (replace) HashMap() else HashMap(current)
        event.obj("a")?.forEach { (id, value) ->
            (value as? JsonObject)?.let { result[id] = parseCompressed(id, it) }
        }
        event.obj("c")?.forEach { (id, value) ->
            val old = result[id] ?: return@forEach
            (value as? JsonObject)?.let { result[id] = applyDiff(old, it) }
        }
        event.array("r")?.forEach { id ->
            (id as? JsonPrimitive)?.content?.let(result::remove)
        }
        return result
    }

    internal fun parseCompressed(entityId: String, data: JsonObject): EntityState {
        val lastChanged = data.double("lc") ?: 0.0
        return EntityState(
            entityId = entityId,
            state = data.string("s") ?: EntityState.STATE_UNKNOWN,
            attributes = data.obj("a") ?: JsonObject(emptyMap()),
            lastChanged = lastChanged,
            lastUpdated = data.double("lu") ?: lastChanged,
        )
    }

    internal fun applyDiff(old: EntityState, diff: JsonObject): EntityState {
        var state = old
        diff.obj("+")?.let { add ->
            val lastChanged = add.double("lc")
            val lastUpdated = add.double("lu")
            val attrs = add.obj("a")
            state = state.copy(
                state = add.string("s") ?: state.state,
                attributes = if (attrs != null) JsonObject(state.attributes + attrs) else state.attributes,
                lastChanged = lastChanged ?: state.lastChanged,
                // Quando o estado muda, o HA manda só `lc` e last_updated é igual a ele.
                lastUpdated = lastUpdated ?: lastChanged ?: state.lastUpdated,
            )
        }
        diff.obj("-")?.let { remove ->
            val removed = remove.stringList("a").toSet()
            if (removed.isNotEmpty()) state = state.copy(attributes = JsonObject(state.attributes - removed))
        }
        return state
    }

    /** Estado completo (formato de `get_states` e de `state_changed`). */
    fun parseFull(data: JsonObject): EntityState? {
        val id = data.string("entity_id") ?: return null
        val lastChanged = data.string("last_changed")?.let(::isoToEpochSeconds) ?: 0.0
        return EntityState(
            entityId = id,
            state = data.string("state") ?: EntityState.STATE_UNKNOWN,
            attributes = data.obj("attributes") ?: JsonObject(emptyMap()),
            lastChanged = lastChanged,
            lastUpdated = data.string("last_updated")?.let(::isoToEpochSeconds) ?: lastChanged,
        )
    }

    fun parseFullList(array: JsonArray): Map<String, EntityState> =
        array.mapNotNull { (it as? JsonObject)?.let(::parseFull) }.associateBy { it.entityId }

    /** Evento `state_changed` (modo de compatibilidade com Home Assistant antigo). */
    fun applyStateChanged(current: Map<String, EntityState>, event: JsonObject): Map<String, EntityState> {
        val data = event.obj("data") ?: return current
        val id = data.string("entity_id") ?: return current
        val newState = data["new_state"]
        return if (newState == null || newState is JsonNull) {
            current - id
        } else {
            val parsed = (newState as? JsonObject)?.let(::parseFull) ?: return current
            current + (id to parsed)
        }
    }

    private fun isoToEpochSeconds(iso: String): Double? = runCatching {
        val t = OffsetDateTime.parse(iso).toInstant()
        t.epochSecond + t.nano / 1e9
    }.getOrNull()
}
