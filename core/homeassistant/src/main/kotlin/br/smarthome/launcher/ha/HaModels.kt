package br.smarthome.launcher.ha

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Estado de uma entidade, como o Home Assistant informa. Timestamps em segundos (epoch). */
data class EntityState(
    val entityId: String,
    val state: String,
    val attributes: JsonObject,
    val lastChanged: Double,
    val lastUpdated: Double,
) {
    val domain: String get() = entityId.substringBefore('.')
    val objectId: String get() = entityId.substringAfter('.')
    val friendlyName: String get() = attributes.string("friendly_name") ?: objectId.replace('_', ' ')
    val unit: String? get() = attributes.string("unit_of_measurement")
    val deviceClass: String? get() = attributes.string("device_class")
    val icon: String? get() = attributes.string("icon")
    val supportedFeatures: Int get() = attributes.int("supported_features") ?: 0
    val isUnavailable: Boolean get() = state == STATE_UNAVAILABLE || state == STATE_UNKNOWN

    fun supports(feature: Int): Boolean = supportedFeatures and feature != 0

    companion object {
        const val STATE_UNAVAILABLE = "unavailable"
        const val STATE_UNKNOWN = "unknown"
    }
}

data class HaArea(val id: String, val name: String, val icon: String?)

data class HaDevice(
    val id: String,
    val name: String,
    val areaId: String?,
    val manufacturer: String?,
    val model: String?,
)

data class HaEntityEntry(
    val entityId: String,
    val name: String?,
    val originalName: String?,
    val deviceId: String?,
    val areaId: String?,
    val platform: String?,
    val hidden: Boolean,
    val disabled: Boolean,
    val entityCategory: String?,
)

/** Áreas, dispositivos e entidades registradas — para agrupar e nomear na interface. */
data class HaRegistry(
    val areas: List<HaArea>,
    val devices: List<HaDevice>,
    val entities: List<HaEntityEntry>,
) {
    private val areaById = areas.associateBy { it.id }
    private val deviceById = devices.associateBy { it.id }
    private val entryById = entities.associateBy { it.entityId }

    fun entry(entityId: String): HaEntityEntry? = entryById[entityId]

    /** Área da entidade: a dela própria, ou a do dispositivo a que pertence. */
    fun areaOf(entityId: String): HaArea? {
        val entry = entryById[entityId] ?: return null
        val areaId = entry.areaId ?: entry.deviceId?.let { deviceById[it]?.areaId } ?: return null
        return areaById[areaId]
    }

    fun deviceOf(entityId: String): HaDevice? = entryById[entityId]?.deviceId?.let { deviceById[it] }

    companion object {
        val EMPTY = HaRegistry(emptyList(), emptyList(), emptyList())
    }
}

sealed interface HaConnectionState {
    /** Endereço ou token ausentes. */
    data object NotConfigured : HaConnectionState

    data class Connecting(val url: String, val attempt: Int) : HaConnectionState

    data class Connected(val url: String, val haVersion: String?) : HaConnectionState

    /** Sem conexão; tenta de novo em [retryAtMillis] (epoch ms), ou antes se a rede voltar. */
    data class Disconnected(val reason: String, val retryAtMillis: Long?) : HaConnectionState

    /** Token recusado. Não insiste sozinho: espera nova configuração ou "tentar novamente". */
    data class AuthFailed(val message: String) : HaConnectionState
}

sealed class HaException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NotConnected : HaException("Sem conexão com o Home Assistant")
    class Timeout : HaException("O Home Assistant não respondeu a tempo")
    class CommandFailed(val code: String, message: String) : HaException(message)
}

// --- Leitura tolerante de JSON (o HA mistura tipos em vários atributos) ---

fun JsonObject.string(key: String): String? {
    val p = this[key] as? JsonPrimitive ?: return null
    return if (p is JsonNull) null else p.content
}

fun JsonObject.double(key: String): Double? = (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }

fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.longOrNull?.toInt() ?: it.doubleOrNull?.toInt() }

fun JsonObject.boolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.stringList(key: String): List<String> =
    array(key)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content } ?: emptyList()

fun JsonObject.doubleList(key: String): List<Double> =
    array(key)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull } ?: emptyList()

internal fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject
