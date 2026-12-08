package br.smarthome.launcher.ha

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Servidor que fala o protocolo WebSocket do Home Assistant o suficiente para testar o
 * cliente de ponta a ponta: autenticação, subscribe_entities, comandos e quedas de conexão.
 */
class FakeHomeAssistant(
    private val validToken: String = TOKEN,
    var supportsSubscribeEntities: Boolean = true,
    /** Integração Smart Home Launcher 0.2.0+ instalada (comandos próprios e pareamento). */
    var hasIntegration: Boolean = false,
) : AutoCloseable {

    val server = MockWebServer()
    val received = CopyOnWriteArrayList<JsonObject>()
    val sockets = CopyOnWriteArrayList<WebSocket>()
    val connections = AtomicInteger(0)
    private val entitySubscriptions = CopyOnWriteArrayList<Pair<WebSocket, Int>>()

    var initialEntities: JsonObject = buildJsonObject {
        putJsonObject("light.sala") {
            put("s", "on")
            putJsonObject("a") { put("friendly_name", "Luz da sala"); put("brightness", 200) }
            put("lc", 1_700_000_000.5)
        }
        putJsonObject("sensor.temperatura") {
            put("s", "23.4")
            putJsonObject("a") { put("unit_of_measurement", "°C"); put("device_class", "temperature") }
            put("lc", 1_700_000_100.0)
        }
    }

    init {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.path == "/api/websocket") MockResponse().withWebSocketUpgrade(Listener())
                else MockResponse().setResponseCode(404)
        }
        server.start()
    }

    val baseUrl: String get() = server.url("/").toString().trimEnd('/')

    fun countReceived(type: String): Int = received.count { it.string("type") == type }

    fun lastReceived(type: String): JsonObject? = received.lastOrNull { it.string("type") == type }

    /** Envia um evento de subscribe_entities a todos os clientes conectados. */
    fun pushEntities(event: JsonObject) {
        entitySubscriptions.forEach { (ws, id) -> ws.send(eventMessage(id, event).toString()) }
    }

    /** Envia um evento para uma assinatura `subscribe_events` (pelo id usado pelo cliente). */
    fun pushEvent(eventType: String, data: JsonObject) {
        received.filter { it.string("type") == "subscribe_events" && it.string("event_type") == eventType }.forEach { sub ->
            val id = sub.int("id") ?: return@forEach
            sockets.lastOrNull()?.send(
                eventMessage(id, buildJsonObject { put("event_type", eventType); put("data", data) }).toString(),
            )
        }
    }

    /** Derruba todas as conexões, como um reinício do HA. */
    fun dropAll() {
        sockets.forEach { it.close(1001, "reiniciando") }
        sockets.clear()
        entitySubscriptions.clear()
    }

    override fun close() {
        dropAll()
        server.shutdown()
    }

    private fun eventMessage(id: Int, event: JsonObject) = buildJsonObject {
        put("id", id); put("type", "event"); put("event", event)
    }

    private fun result(id: Int, result: kotlinx.serialization.json.JsonElement? = null) = buildJsonObject {
        put("id", id); put("type", "result"); put("success", true)
        if (result != null) put("result", result) else put("result", kotlinx.serialization.json.JsonNull)
    }

    private fun error(id: Int, code: String, message: String) = buildJsonObject {
        put("id", id); put("type", "result"); put("success", false)
        putJsonObject("error") { put("code", code); put("message", message) }
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            connections.incrementAndGet()
            sockets += webSocket
            webSocket.send("""{"type":"auth_required","ha_version":"2026.12.0"}""")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val msg = Json.parseToJsonElement(text) as JsonObject
            received += msg
            val id = msg.int("id")
            when (msg.string("type")) {
                "auth" -> if (msg.string("access_token") == validToken) {
                    webSocket.send("""{"type":"auth_ok","ha_version":"2026.12.0"}""")
                } else {
                    webSocket.send("""{"type":"auth_invalid","message":"Invalid access token or password"}""")
                    webSocket.close(1000, null)
                }
                "subscribe_entities" -> if (supportsSubscribeEntities) {
                    // Resultado e estado inicial no mesmo quadro, como faz o coalesce do HA.
                    webSocket.send("[${result(id!!)},${eventMessage(id, buildJsonObject { put("a", initialEntities) })}]")
                    entitySubscriptions += webSocket to id
                } else {
                    webSocket.send(error(id!!, "unknown_command", "Unknown command.").toString())
                }
                "get_states" -> webSocket.send(
                    result(id!!, Json.parseToJsonElement(
                        """[{"entity_id":"switch.bomba","state":"off","attributes":{"friendly_name":"Bomba"},
                           "last_changed":"2026-12-07T10:00:00.000000+00:00","last_updated":"2026-12-07T10:00:00.000000+00:00"}]""",
                    )).toString(),
                )
                "get_config" -> webSocket.send(result(id!!, buildJsonObject { put("location_name", "Casa de Teste"); put("version", "2026.12.0") }).toString())
                "camera/capabilities" -> webSocket.send(
                    result(id!!, Json.parseToJsonElement(
                        if (msg.string("entity_id") == "camera.webrtc") """{"frontend_stream_types":["hls","web_rtc"]}"""
                        else """{"frontend_stream_types":["hls"]}""",
                    )).toString(),
                )
                "camera/webrtc/get_client_config" -> webSocket.send(
                    result(id!!, Json.parseToJsonElement("""{"configuration":{"iceServers":[{"urls":["stun:stun.l.google.com:19302"]}]}}""")).toString(),
                )
                "camera/webrtc/offer" -> {
                    // Como o HA: resultado, depois sessão, resposta e um candidato como eventos.
                    webSocket.send(result(id!!).toString())
                    webSocket.send(eventMessage(id, buildJsonObject { put("type", "session"); put("session_id", "s1") }).toString())
                    webSocket.send(eventMessage(id, buildJsonObject { put("type", "answer"); put("answer", "v=0 resposta") }).toString())
                    webSocket.send(
                        eventMessage(id, buildJsonObject {
                            put("type", "candidate")
                            putJsonObject("candidate") { put("candidate", "candidate:1 1 udp 1 192.168.0.20 8555 typ host"); put("sdpMid", "0"); put("sdpMLineIndex", 0) }
                        }).toString(),
                    )
                }
                "smart_home_launcher/registry" -> if (hasIntegration) {
                    webSocket.send(
                        result(id!!, Json.parseToJsonElement(
                            """{"areas":[{"area_id":"cozinha","name":"Cozinha","icon":null}],
                               "devices":[{"id":"d2","name":"Exaustor","name_by_user":null,"area_id":"cozinha","manufacturer":null,"model":null}],
                               "entities":[{"entity_id":"fan.exaustor","device_id":"d2","area_id":null,"name":null,"original_name":"Exaustor",
                                 "platform":"esphome","hidden_by":null,"disabled_by":null,"entity_category":null}]}""",
                        )).toString(),
                    )
                } else {
                    webSocket.send(error(id!!, "unknown_command", "Unknown command.").toString())
                }
                "config/area_registry/list" -> webSocket.send(result(id!!, Json.parseToJsonElement("""[{"area_id":"sala","name":"Sala","icon":null}]""")).toString())
                "config/device_registry/list" -> webSocket.send(result(id!!, Json.parseToJsonElement("""[{"id":"d1","name":"Lâmpada","name_by_user":null,"area_id":"sala","manufacturer":"X","model":"Y"}]""")).toString())
                "config/entity_registry/list" -> webSocket.send(result(id!!, Json.parseToJsonElement("""[{"entity_id":"light.sala","device_id":"d1","area_id":null,"name":null,"original_name":"Sala","platform":"hue","hidden_by":null,"disabled_by":null,"entity_category":null}]""")).toString())
                "call_service" -> if (msg.string("domain") == "falha") {
                    webSocket.send(error(id!!, "service_not_found", "Service falha.x not found.").toString())
                } else {
                    webSocket.send(result(id!!, buildJsonObject { putJsonObject("context") { put("id", "ctx") } }).toString())
                }
                else -> if (id != null) webSocket.send(result(id).toString())
            }
        }
    }

    companion object {
        const val TOKEN = "token-de-teste"
    }
}
