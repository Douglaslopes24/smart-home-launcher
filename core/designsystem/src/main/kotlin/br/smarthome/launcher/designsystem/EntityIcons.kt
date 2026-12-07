package br.smarthome.launcher.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Battery5Bar
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Blinds
import androidx.compose.material.icons.filled.Co2
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WindPower
import androidx.compose.material.icons.filled.Sell
import androidx.compose.ui.graphics.vector.ImageVector

/** Ícone para uma entidade a partir do domínio e da classe de dispositivo do Home Assistant. */
object EntityIcons {

    fun forEntity(domain: String, deviceClass: String? = null): ImageVector = when (domain) {
        "light" -> Icons.Filled.Lightbulb
        "switch", "input_boolean" -> Icons.Filled.ToggleOn
        "climate" -> Icons.Filled.AcUnit
        "fan" -> Icons.Filled.WindPower
        "camera" -> Icons.Filled.Videocam
        "cover" -> when (deviceClass) {
            "garage" -> Icons.Filled.Garage
            "door", "gate" -> Icons.Filled.DoorFront
            "window" -> Icons.Filled.Window
            else -> Icons.Filled.Blinds
        }
        "media_player" -> if (deviceClass == "tv") Icons.Filled.Tv else Icons.Filled.PlayCircle
        "scene" -> Icons.Filled.Movie
        "script" -> Icons.Filled.PlayCircle
        "automation" -> Icons.Filled.SmartToy
        "alarm_control_panel" -> Icons.Filled.Shield
        "lock" -> Icons.Filled.Lock
        "weather" -> Icons.Filled.WbCloudy
        "person", "device_tracker" -> Icons.Filled.Person
        "binary_sensor" -> when (deviceClass) {
            "door", "opening" -> Icons.Filled.MeetingRoom
            "garage_door" -> Icons.Filled.Garage
            "window" -> Icons.Filled.Window
            "motion", "occupancy", "presence" -> Icons.AutoMirrored.Filled.DirectionsRun
            "moisture" -> Icons.Filled.WaterDrop
            "smoke", "heat" -> Icons.Filled.Whatshot
            "connectivity" -> Icons.Filled.Wifi
            "safety", "tamper" -> Icons.Filled.Security
            "light" -> Icons.Filled.LightMode
            else -> Icons.Filled.Sensors
        }
        "sensor" -> when (deviceClass) {
            "temperature" -> Icons.Filled.Thermostat
            "humidity", "moisture" -> Icons.Filled.WaterDrop
            "power", "energy", "current", "voltage" -> Icons.Filled.Bolt
            "battery" -> Icons.Filled.Battery5Bar
            "illuminance" -> Icons.Filled.LightMode
            "carbon_dioxide" -> Icons.Filled.Co2
            "pm25", "pm10", "aqi" -> Icons.Filled.Air
            "speed", "wind_speed" -> Icons.Filled.Speed
            "monetary" -> Icons.Filled.Sell
            else -> Icons.Filled.Sensors
        }
        "button", "input_button" -> Icons.Filled.PowerSettingsNew
        "number", "input_number", "select", "input_select" -> Icons.Filled.Widgets
        else -> Icons.Filled.ElectricalServices
    }

    /** Nome do domínio em português, para filtros e agrupamentos. */
    fun domainLabel(domain: String): String = when (domain) {
        "light" -> "Iluminação"
        "switch" -> "Interruptores"
        "input_boolean" -> "Alternadores"
        "climate" -> "Climatização"
        "fan" -> "Ventiladores"
        "sensor" -> "Sensores"
        "binary_sensor" -> "Sensores binários"
        "camera" -> "Câmeras"
        "cover" -> "Cortinas e portões"
        "media_player" -> "Mídia"
        "scene" -> "Cenas"
        "script" -> "Scripts"
        "automation" -> "Automações"
        "alarm_control_panel" -> "Alarmes"
        "lock" -> "Fechaduras"
        "weather" -> "Clima"
        "person" -> "Pessoas"
        "device_tracker" -> "Rastreadores"
        "button", "input_button" -> "Botões"
        "update" -> "Atualizações"
        "sun" -> "Sol"
        "zone" -> "Zonas"
        else -> domain.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    /** Domínios com controles próprios no launcher, na ordem em que aparecem nos filtros. */
    val primaryDomains = listOf(
        "light", "climate", "sensor", "binary_sensor", "camera", "switch", "cover", "media_player",
        "scene", "script", "automation", "alarm_control_panel", "weather", "fan", "lock", "input_boolean",
    )
}
