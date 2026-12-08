package br.smarthome.launcher.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Battery5Bar
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Blender
import androidx.compose.material.icons.filled.Blinds
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraOutdoor
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Countertops
import androidx.compose.material.icons.filled.Curtains
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Iron
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Light
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Microwave
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Outlet
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.WindPower
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Yard
import androidx.compose.ui.graphics.vector.ImageVector

data class IconEntry(val key: String, val label: String, val icon: ImageVector)

data class IconGroup(val name: String, val icons: List<IconEntry>)

/**
 * Ícones que o usuário pode escolher para um widget ou item. As chaves são gravadas no layout:
 * nunca renomeie uma já publicada (uma chave desconhecida volta ao ícone padrão).
 */
object IconCatalog {

    val groups: List<IconGroup> = listOf(
        IconGroup(
            "Luz e energia",
            listOf(
                IconEntry("lightbulb", "Lâmpada", Icons.Filled.Lightbulb),
                IconEntry("ceiling_light", "Luminária", Icons.Filled.Light),
                IconEntry("night_light", "Luz noturna", Icons.Filled.NightsStay),
                IconEntry("sun", "Sol", Icons.Filled.LightMode),
                IconEntry("outlet", "Tomada", Icons.Filled.Outlet),
                IconEntry("power", "Energia", Icons.Filled.Power),
                IconEntry("bolt", "Raio", Icons.Filled.Bolt),
                IconEntry("solar", "Solar", Icons.Filled.SolarPower),
                IconEntry("battery", "Bateria", Icons.Filled.Battery5Bar),
                IconEntry("ev", "Carregador", Icons.Filled.EvStation),
            ),
        ),
        IconGroup(
            "Clima",
            listOf(
                IconEntry("thermometer", "Termômetro", Icons.Filled.Thermostat),
                IconEntry("snowflake", "Ar-condicionado", Icons.Filled.AcUnit),
                IconEntry("fan", "Ventilador", Icons.Filled.WindPower),
                IconEntry("air", "Ar", Icons.Filled.Air),
                IconEntry("fire", "Aquecedor", Icons.Filled.LocalFireDepartment),
                IconEntry("drop", "Umidade", Icons.Filled.WaterDrop),
                IconEntry("weather_sun", "Tempo", Icons.Filled.WbSunny),
                IconEntry("night", "Noite", Icons.Filled.Bedtime),
            ),
        ),
        IconGroup(
            "Cômodos e móveis",
            listOf(
                IconEntry("home", "Casa", Icons.Filled.Home),
                IconEntry("sofa", "Sala", Icons.Filled.Weekend),
                IconEntry("chair", "Cadeira", Icons.Filled.Chair),
                IconEntry("bed", "Quarto", Icons.Filled.Bed),
                IconEntry("kitchen", "Cozinha", Icons.Filled.Kitchen),
                IconEntry("countertop", "Bancada", Icons.Filled.Countertops),
                IconEntry("bath", "Banheira", Icons.Filled.Bathtub),
                IconEntry("shower", "Chuveiro", Icons.Filled.Shower),
                IconEntry("garage", "Garagem", Icons.Filled.Garage),
                IconEntry("door", "Porta", Icons.Filled.DoorFront),
                IconEntry("window", "Janela", Icons.Filled.Window),
                IconEntry("blinds", "Persiana", Icons.Filled.Blinds),
                IconEntry("curtains", "Cortina", Icons.Filled.Curtains),
            ),
        ),
        IconGroup(
            "Aparelhos",
            listOf(
                IconEntry("tv", "TV", Icons.Filled.Tv),
                IconEntry("speaker", "Caixa de som", Icons.Filled.Speaker),
                IconEntry("music", "Música", Icons.Filled.MusicNote),
                IconEntry("movie", "Filme", Icons.Filled.Movie),
                IconEntry("computer", "Computador", Icons.Filled.Computer),
                IconEntry("router", "Roteador", Icons.Filled.Router),
                IconEntry("wifi", "Wi-Fi", Icons.Filled.Wifi),
                IconEntry("coffee", "Cafeteira", Icons.Filled.Coffee),
                IconEntry("microwave", "Micro-ondas", Icons.Filled.Microwave),
                IconEntry("blender", "Liquidificador", Icons.Filled.Blender),
                IconEntry("laundry", "Lavadora", Icons.Filled.LocalLaundryService),
                IconEntry("iron", "Ferro", Icons.Filled.Iron),
                IconEntry("robot", "Robô", Icons.Filled.SmartToy),
                IconEntry("car", "Carro", Icons.Filled.ElectricCar),
            ),
        ),
        IconGroup(
            "Segurança",
            listOf(
                IconEntry("lock", "Trancado", Icons.Filled.Lock),
                IconEntry("lock_open", "Destrancado", Icons.Filled.LockOpen),
                IconEntry("shield", "Alarme", Icons.Filled.Shield),
                IconEntry("security", "Segurança", Icons.Filled.Security),
                IconEntry("camera", "Câmera", Icons.Filled.Videocam),
                IconEntry("camera_outdoor", "Câmera externa", Icons.Filled.CameraOutdoor),
                IconEntry("doorbell", "Campainha", Icons.Filled.Doorbell),
                IconEntry("motion", "Movimento", Icons.AutoMirrored.Filled.DirectionsRun),
                IconEntry("sensor", "Sensor", Icons.Filled.Sensors),
                IconEntry("bell", "Aviso", Icons.Filled.Notifications),
                IconEntry("alarm", "Despertador", Icons.Filled.Alarm),
            ),
        ),
        IconGroup(
            "Área externa",
            listOf(
                IconEntry("garden", "Jardim", Icons.Filled.Yard),
                IconEntry("grass", "Grama", Icons.Filled.Grass),
                IconEntry("tree", "Árvore", Icons.Filled.Park),
                IconEntry("pool", "Piscina", Icons.Filled.Pool),
                IconEntry("fence", "Portão", Icons.Filled.Fence),
                IconEntry("pets", "Pets", Icons.Filled.Pets),
                IconEntry("star", "Favorito", Icons.Filled.Star),
                IconEntry("heart", "Coração", Icons.Filled.Favorite),
            ),
        ),
    )

    private val byKey: Map<String, IconEntry> = groups.flatMap { it.icons }.associateBy { it.key }

    fun find(key: String?): IconEntry? = key?.let(byKey::get)

    fun icon(key: String?): ImageVector? = find(key)?.icon
}
