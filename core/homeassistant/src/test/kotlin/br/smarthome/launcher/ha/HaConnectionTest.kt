package br.smarthome.launcher.ha

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class HaConnectionTest {

    private lateinit var ha: FakeHomeAssistant
    private lateinit var scope: CoroutineScope
    private lateinit var connection: HaConnection
    private val http = OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).build()

    @Before
    fun setUp() {
        ha = FakeHomeAssistant()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        connection = HaConnection(http, scope, backoff = { 100L })
    }

    @After
    fun tearDown() {
        connection.configure(null)
        scope.cancel()
        ha.close()
    }

    private fun connect(token: String = FakeHomeAssistant.TOKEN) =
        connection.configure(HaClientConfig(listOf(ha.baseUrl), token))

    private suspend fun awaitState(predicate: (HaConnectionState) -> Boolean): HaConnectionState =
        withTimeout(5_000) { connection.state.first(predicate) }

    private suspend fun awaitEntities(predicate: (Map<String, EntityState>) -> Boolean) =
        withTimeout(5_000) { connection.entities.first(predicate) }

    @Test
    fun `autentica e espelha os estados das entidades`() = runBlocking {
        connect()
        val connected = awaitState { it is HaConnectionState.Connected } as HaConnectionState.Connected
        assertEquals("2026.12.0", connected.haVersion)
        val entities = awaitEntities { it.size == 2 }
        val light = entities.getValue("light.sala")
        assertEquals("on", light.state)
        assertEquals("Luz da sala", light.friendlyName)
        assertEquals(200, light.attributes.int("brightness"))
        assertEquals(1_700_000_000.5, light.lastUpdated, 0.0)
        assertEquals("°C", entities.getValue("sensor.temperatura").unit)
        // Pediu agrupamento de mensagens (enviado em paralelo à assinatura de estados).
        withTimeout(5_000) { while (ha.countReceived("supported_features") < 1) delay(20) }
    }

    @Test
    fun `aplica diferenças e remoções em tempo real`() = runBlocking {
        connect()
        awaitEntities { it.size == 2 }
        ha.pushEntities(buildJsonObject {
            putJsonObject("c") {
                putJsonObject("light.sala") {
                    putJsonObject("+") { put("s", "off"); put("lc", 1_700_000_500.0); putJsonObject("a") { put("color_mode", "onoff") } }
                    putJsonObject("-") { putJsonArray("a") { add(kotlinx.serialization.json.JsonPrimitive("brightness")) } }
                }
            }
            putJsonArray("r") { add(kotlinx.serialization.json.JsonPrimitive("sensor.temperatura")) }
        })
        val entities = awaitEntities { it["light.sala"]?.state == "off" }
        val light = entities.getValue("light.sala")
        assertNull(light.attributes["brightness"])
        assertEquals("onoff", light.attributes.string("color_mode"))
        assertEquals(1_700_000_500.0, light.lastChanged, 0.0)
        assertFalse(entities.containsKey("sensor.temperatura"))
    }

    @Test
    fun `token recusado para de tentar até pedirem`() = runBlocking {
        connect(token = "errado")
        val failed = awaitState { it is HaConnectionState.AuthFailed } as HaConnectionState.AuthFailed
        assertTrue(failed.message.contains("Token recusado"))
        delay(500) // tempo de várias tentativas, se insistisse
        assertEquals(1, ha.connections.get())
        connection.reconnectNow()
        withTimeout(5_000) { while (ha.connections.get() < 2) delay(20) }
    }

    @Test
    fun `chamada de serviço envia alvo e dados corretos`() = runBlocking {
        connect()
        awaitState { it is HaConnectionState.Connected }
        connection.callService("light", "turn_on", buildJsonObject { put("brightness_pct", 40) }, listOf("light.sala"))
        val sent = ha.lastReceived("call_service")!!
        assertEquals("light", sent.string("domain"))
        assertEquals("turn_on", sent.string("service"))
        assertEquals(40, sent.obj("service_data")!!.int("brightness_pct"))
        assertEquals(listOf("light.sala"), sent.obj("target")!!.stringList("entity_id"))
    }

    @Test
    fun `erro do Home Assistant vira exceção com código`() = runBlocking {
        connect()
        awaitState { it is HaConnectionState.Connected }
        try {
            connection.callService("falha", "x")
            fail("deveria falhar")
        } catch (e: HaException.CommandFailed) {
            assertEquals("service_not_found", e.code)
        }
    }

    @Test
    fun `sem conexão o comando falha na hora`() = runBlocking {
        try {
            connection.callService("light", "turn_on")
            fail("deveria falhar")
        } catch (_: HaException.NotConnected) {
        }
    }

    @Test
    fun `reconecta sozinho e refaz as assinaturas`() = runBlocking {
        val received = mutableListOf<String>()
        connection.subscribe(buildJsonObject { put("type", "subscribe_events"); put("event_type", "smart_launcher_alert") }) {
            synchronized(received) { received += it.obj("data")?.string("title") ?: "?" }
        }
        connect()
        awaitEntities { it.size == 2 }
        withTimeout(5_000) { while (ha.countReceived("subscribe_events") < 1) delay(20) }

        ha.dropAll()
        awaitState { it is HaConnectionState.Disconnected || it is HaConnectionState.Connecting }
        awaitState { it is HaConnectionState.Connected }
        withTimeout(5_000) { while (ha.countReceived("subscribe_events") < 2) delay(20) }
        assertEquals(2, ha.countReceived("subscribe_entities"))

        ha.pushEvent("smart_launcher_alert", buildJsonObject { put("title", "Porta aberta") })
        withTimeout(5_000) { while (synchronized(received) { received.isEmpty() }) delay(20) }
        assertTrue(synchronized(received) { received.contains("Porta aberta") })
    }

    @Test
    fun `home assistant antigo usa get_states e state_changed`() = runBlocking {
        ha.supportsSubscribeEntities = false
        connect()
        val entities = awaitEntities { it.isNotEmpty() }
        assertEquals("off", entities.getValue("switch.bomba").state)
        assertEquals(1, ha.countReceived("get_states"))
        assertTrue(ha.received.any { it.string("type") == "subscribe_events" && it.string("event_type") == "state_changed" })
    }

    @Test
    fun `lê áreas, dispositivos e entidades registradas`() = runBlocking {
        connect()
        awaitState { it is HaConnectionState.Connected }
        val registry = connection.fetchRegistry()
        assertEquals("Sala", registry.areaOf("light.sala")?.name) // herdada do dispositivo
        assertEquals("hue", registry.entry("light.sala")?.platform)
    }

    @Test
    fun `com a integração, o registro vem pelo comando próprio`() = runBlocking {
        ha.hasIntegration = true
        connect()
        awaitState { it is HaConnectionState.Connected }
        val registry = connection.fetchRegistry()
        assertEquals("Cozinha", registry.areaOf("fan.exaustor")?.name)
        assertEquals(0, ha.countReceived("config/area_registry/list"))
    }

    @Test
    fun `endereço fora do ar fica desconectado com motivo`() = runBlocking {
        val port = ha.server.port
        ha.close()
        connection.configure(HaClientConfig(listOf("http://127.0.0.1:$port"), FakeHomeAssistant.TOKEN))
        val state = awaitState { it is HaConnectionState.Disconnected } as HaConnectionState.Disconnected
        assertTrue(state.reason, state.reason.isNotBlank())
        ha = FakeHomeAssistant() // para o tearDown
    }

    @Test
    fun `teste de conexão informa nome da casa e versão`() = runBlocking {
        val ok = HaProbe.probe(http, ha.baseUrl, FakeHomeAssistant.TOKEN)
        assertTrue(ok.message, ok.success)
        assertEquals("Casa de Teste", ok.locationName)
        val bad = HaProbe.probe(http, ha.baseUrl, "errado")
        assertFalse(bad.success)
    }
}
