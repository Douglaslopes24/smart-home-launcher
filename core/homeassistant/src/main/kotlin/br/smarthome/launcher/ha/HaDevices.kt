package br.smarthome.launcher.ha

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.math.abs
import kotlin.math.roundToInt

// Capacidades e comandos por domínio, conforme o que cada entidade anuncia
// (supported_features / supported_color_modes). A interface só mostra o que a entidade aceita.

val EntityState.isOn: Boolean get() = state == "on"

// ---------------------------------------------------------------------------------- luz

data class LightCapabilities(
    val brightness: Boolean,
    val colorTemp: Boolean,
    val color: Boolean,
    val minKelvin: Int,
    val maxKelvin: Int,
) {
    companion object {
        private val COLOR_MODES = setOf("hs", "xy", "rgb", "rgbw", "rgbww")
        private val DIMMABLE_MODES = COLOR_MODES + setOf("brightness", "color_temp", "white")

        fun of(entity: EntityState): LightCapabilities {
            val modes = entity.attributes.stringList("supported_color_modes").toSet()
            // Integrações antigas sem supported_color_modes: deduz pelo que o estado mostra.
            val legacyDimmable = modes.isEmpty() && entity.attributes["brightness"] != null
            val min = entity.attributes.int("min_color_temp_kelvin") ?: 2000
            val max = entity.attributes.int("max_color_temp_kelvin") ?: 6500
            return LightCapabilities(
                brightness = modes.any { it in DIMMABLE_MODES } || legacyDimmable,
                colorTemp = "color_temp" in modes,
                color = modes.any { it in COLOR_MODES },
                minKelvin = minOf(min, max),
                maxKelvin = maxOf(min, max),
            )
        }
    }
}

/** Brilho em % (1–100) quando ligada; null se apagada ou sem brilho. */
fun EntityState.brightnessPercent(): Int? {
    if (!isOn) return null
    val raw = attributes.double("brightness") ?: return null
    return (raw / 255.0 * 100).roundToInt().coerceIn(1, 100)
}

fun EntityState.colorTempKelvin(): Int? = attributes.int("color_temp_kelvin")

/** Cor atual (r, g, b) quando a luz informa; útil para colorir o ícone. */
fun EntityState.rgbColor(): Triple<Int, Int, Int>? {
    val rgb = attributes.doubleList("rgb_color")
    if (rgb.size < 3) return null
    return Triple(rgb[0].toInt().coerceIn(0, 255), rgb[1].toInt().coerceIn(0, 255), rgb[2].toInt().coerceIn(0, 255))
}

fun EntityState.hsColor(): Pair<Float, Float>? {
    val hs = attributes.doubleList("hs_color")
    return if (hs.size < 2) null else hs[0].toFloat() to hs[1].toFloat()
}

object LightCommands {
    fun brightness(percent: Int): JsonObject = buildJsonObject { put("brightness_pct", percent.coerceIn(1, 100)) }
    fun colorTemp(kelvin: Int): JsonObject = buildJsonObject { put("color_temp_kelvin", kelvin) }
    fun hs(hue: Float, saturation: Float): JsonObject = buildJsonObject {
        putJsonArray("hs_color") {
            add(JsonPrimitive((hue.coerceIn(0f, 360f) * 10).roundToInt() / 10.0))
            add(JsonPrimitive((saturation.coerceIn(0f, 100f) * 10).roundToInt() / 10.0))
        }
    }
}

// ---------------------------------------------------------------------------------- climatização

object ClimateFeature {
    const val TARGET_TEMPERATURE = 1
    const val TARGET_TEMPERATURE_RANGE = 2
    const val TARGET_HUMIDITY = 4
    const val FAN_MODE = 8
    const val PRESET_MODE = 16
    const val SWING_MODE = 32
    const val TURN_OFF = 128
    const val TURN_ON = 256
}

data class ClimateInfo(
    val mode: String,
    val action: String?,
    val current: Double?,
    val currentHumidity: Double?,
    val target: Double?,
    val targetLow: Double?,
    val targetHigh: Double?,
    val min: Double,
    val max: Double,
    val step: Double,
    val modes: List<String>,
    val fanModes: List<String>,
    val fanMode: String?,
    val swingModes: List<String>,
    val swingMode: String?,
    val presetModes: List<String>,
    val presetMode: String?,
    val supportsTarget: Boolean,
    val supportsRange: Boolean,
) {
    /** Arredonda ao passo do aparelho e respeita os limites. */
    fun clamp(value: Double): Double {
        val stepped = (value / step).roundToInt() * step
        val rounded = (stepped * 10).roundToInt() / 10.0
        return rounded.coerceIn(min, max)
    }

    companion object {
        fun of(entity: EntityState): ClimateInfo {
            val a = entity.attributes
            val f = entity.supportedFeatures
            val target = a.double("temperature")
            val low = a.double("target_temp_low")
            val high = a.double("target_temp_high")
            return ClimateInfo(
                mode = entity.state,
                action = a.string("hvac_action"),
                current = a.double("current_temperature"),
                currentHumidity = a.double("current_humidity"),
                target = target,
                targetLow = low,
                targetHigh = high,
                min = a.double("min_temp") ?: 7.0,
                max = a.double("max_temp") ?: 35.0,
                step = a.double("target_temp_step")?.takeIf { it > 0 } ?: 0.5,
                modes = a.stringList("hvac_modes"),
                fanModes = if (f and ClimateFeature.FAN_MODE != 0) a.stringList("fan_modes") else emptyList(),
                fanMode = a.string("fan_mode"),
                swingModes = if (f and ClimateFeature.SWING_MODE != 0) a.stringList("swing_modes") else emptyList(),
                swingMode = a.string("swing_mode"),
                presetModes = if (f and ClimateFeature.PRESET_MODE != 0) a.stringList("preset_modes") else emptyList(),
                presetMode = a.string("preset_mode"),
                // Algumas integrações não declaram o recurso mas mandam a temperatura-alvo.
                supportsTarget = f and ClimateFeature.TARGET_TEMPERATURE != 0 || (f == 0 && target != null),
                supportsRange = f and ClimateFeature.TARGET_TEMPERATURE_RANGE != 0 && low != null && high != null,
            )
        }
    }
}

object ClimateCommands {
    fun temperature(value: Double): JsonObject = buildJsonObject { put("temperature", value) }
    fun range(low: Double, high: Double): JsonObject = buildJsonObject { put("target_temp_low", low); put("target_temp_high", high) }
    fun hvacMode(mode: String): JsonObject = buildJsonObject { put("hvac_mode", mode) }
    fun fanMode(mode: String): JsonObject = buildJsonObject { put("fan_mode", mode) }
    fun swingMode(mode: String): JsonObject = buildJsonObject { put("swing_mode", mode) }
    fun presetMode(mode: String): JsonObject = buildJsonObject { put("preset_mode", mode) }
}

// ---------------------------------------------------------------------------------- cortina

object CoverFeature {
    const val OPEN = 1
    const val CLOSE = 2
    const val SET_POSITION = 4
    const val STOP = 8
    const val SET_TILT_POSITION = 128
}

fun EntityState.coverPosition(): Int? = attributes.int("current_position")
fun EntityState.coverTilt(): Int? = attributes.int("current_tilt_position")

object CoverCommands {
    fun position(percent: Int): JsonObject = buildJsonObject { put("position", percent.coerceIn(0, 100)) }
    fun tilt(percent: Int): JsonObject = buildJsonObject { put("tilt_position", percent.coerceIn(0, 100)) }
}

// ---------------------------------------------------------------------------------- mídia

object MediaFeature {
    const val PAUSE = 1
    const val VOLUME_SET = 4
    const val VOLUME_MUTE = 8
    const val PREVIOUS_TRACK = 16
    const val NEXT_TRACK = 32
    const val TURN_ON = 128
    const val TURN_OFF = 256
    const val SELECT_SOURCE = 2048
    const val STOP = 4096
    const val PLAY = 16384
}

data class MediaInfo(
    val title: String?,
    val artist: String?,
    val source: String?,
    val sources: List<String>,
    val volume: Float?,
    val muted: Boolean,
    val playing: Boolean,
    val off: Boolean,
) {
    companion object {
        fun of(entity: EntityState): MediaInfo {
            val a = entity.attributes
            return MediaInfo(
                title = a.string("media_title"),
                artist = a.string("media_artist") ?: a.string("media_album_artist") ?: a.string("media_series_title"),
                source = a.string("source") ?: a.string("app_name"),
                sources = if (entity.supports(MediaFeature.SELECT_SOURCE)) a.stringList("source_list") else emptyList(),
                volume = a.double("volume_level")?.toFloat(),
                muted = a.boolean("is_volume_muted") == true,
                playing = entity.state == "playing",
                off = entity.state == "off" || entity.state == "standby",
            )
        }
    }
}

object MediaCommands {
    fun volume(level: Float): JsonObject = buildJsonObject { put("volume_level", (level.coerceIn(0f, 1f) * 100).roundToInt() / 100.0) }
    fun mute(muted: Boolean): JsonObject = buildJsonObject { put("is_volume_muted", muted) }
    fun source(source: String): JsonObject = buildJsonObject { put("source", source) }
}

// ---------------------------------------------------------------------------------- alarme

object AlarmFeature {
    const val ARM_HOME = 1
    const val ARM_AWAY = 2
    const val ARM_NIGHT = 4
    const val ARM_CUSTOM_BYPASS = 16
    const val ARM_VACATION = 32
}

enum class AlarmArmMode(val service: String, val feature: Int, val label: String) {
    HOME("alarm_arm_home", AlarmFeature.ARM_HOME, "Em casa"),
    AWAY("alarm_arm_away", AlarmFeature.ARM_AWAY, "Ausente"),
    NIGHT("alarm_arm_night", AlarmFeature.ARM_NIGHT, "Noite"),
    VACATION("alarm_arm_vacation", AlarmFeature.ARM_VACATION, "Férias"),
    CUSTOM("alarm_arm_custom_bypass", AlarmFeature.ARM_CUSTOM_BYPASS, "Personalizado"),
}

data class AlarmInfo(
    val state: String,
    /** "number", "text" ou null (sem código). */
    val codeFormat: String?,
    val codeRequiredToArm: Boolean,
    val armModes: List<AlarmArmMode>,
) {
    val armed: Boolean get() = state.startsWith("armed_") || state == "triggered" || state == "pending" || state == "arming"
    val needsCodeToDisarm: Boolean get() = codeFormat != null
    val needsCodeToArm: Boolean get() = codeFormat != null && codeRequiredToArm

    companion object {
        fun of(entity: EntityState): AlarmInfo = AlarmInfo(
            state = entity.state,
            codeFormat = entity.attributes.string("code_format"),
            codeRequiredToArm = entity.attributes.boolean("code_arm_required") ?: true,
            armModes = AlarmArmMode.entries.filter { entity.supports(it.feature) },
        )
    }
}

object AlarmCommands {
    fun withCode(code: String?): JsonObject = buildJsonObject { if (!code.isNullOrEmpty()) put("code", code) }
}

// ---------------------------------------------------------------------------------- tempo

object WeatherFeature {
    const val FORECAST_DAILY = 1
    const val FORECAST_HOURLY = 2
    const val FORECAST_TWICE_DAILY = 4
}

data class Forecast(
    /** ISO 8601, como o Home Assistant envia. */
    val time: String,
    val condition: String?,
    val temperature: Double?,
    val templow: Double?,
    val precipitationProbability: Double?,
)

object Forecasts {
    /** Evento de `weather/subscribe_forecast`: `{"type": "daily", "forecast": [...]}`. */
    fun parse(event: JsonObject): List<Forecast> = parseList(event.array("forecast"))

    /** Versões antigas do Home Assistant mandavam a previsão como atributo da entidade. */
    fun fromAttributes(entity: EntityState): List<Forecast> = parseList(entity.attributes.array("forecast"))

    private fun parseList(array: kotlinx.serialization.json.JsonArray?): List<Forecast> =
        array.orEmpty().mapNotNull { element ->
            val o = element.asObjectOrNull() ?: return@mapNotNull null
            val time = o.string("datetime") ?: return@mapNotNull null
            Forecast(time, o.string("condition"), o.double("temperature"), o.double("templow"), o.double("precipitation_probability"))
        }

    /** Tipo de previsão a pedir: o preferido se a entidade suportar, senão o que houver. */
    fun typeFor(entity: EntityState, preferHourly: Boolean): String? {
        val f = entity.supportedFeatures
        val daily = f and WeatherFeature.FORECAST_DAILY != 0
        val hourly = f and WeatherFeature.FORECAST_HOURLY != 0
        val twice = f and WeatherFeature.FORECAST_TWICE_DAILY != 0
        return when {
            preferHourly && hourly -> "hourly"
            !preferHourly && daily -> "daily"
            daily -> "daily"
            twice -> "twice_daily"
            hourly -> "hourly"
            else -> null
        }
    }
}

/** Compara temperaturas com tolerância (o HA às vezes devolve 21.0 para 21). */
fun Double.sameAs(other: Double?): Boolean = other != null && abs(this - other) < 0.05
