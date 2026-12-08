package br.smarthome.launcher.ha

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class HaWebRtcTest {

    private lateinit var ha: FakeHomeAssistant
    private lateinit var scope: CoroutineScope
    private lateinit var connection: HaConnection

    @Before
    fun setUp() {
        ha = FakeHomeAssistant()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        connection = HaConnection(OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).build(), scope, backoff = { 100L })
    }

    @After
    fun tearDown() {
        connection.configure(null)
        scope.cancel()
        ha.close()
    }

    private suspend fun connected() {
        connection.configure(HaClientConfig(listOf(ha.baseUrl), FakeHomeAssistant.TOKEN))
        withTimeout(5_000) { connection.state.first { it is HaConnectionState.Connected } }
    }

    @Test
    fun `negociação completa com o Home Assistant`() = runBlocking {
        connected()
        assertTrue(HaWebRtc.supportsWebRtc(connection.request(HaWebRtc.capabilitiesRequest("camera.webrtc"))))
        assertFalse(HaWebRtc.supportsWebRtc(connection.request(HaWebRtc.capabilitiesRequest("camera.antiga"))))

        val config = connection.request(HaWebRtc.clientConfigRequest("camera.webrtc"))
        assertTrue(HaWebRtc.peerConfiguration(config).containsKey("iceServers"))

        val signals = CopyOnWriteArrayList<WebRtcSignal>()
        val sub = connection.subscribeOnce(HaWebRtc.offerRequest("camera.webrtc", "v=0 oferta")) { event ->
            HaWebRtc.parse(event)?.let { signals += it }
        }
        withTimeout(5_000) { while (signals.size < 3) delay(20) }
        assertEquals(WebRtcSignal.Session("s1"), signals[0])
        assertEquals(WebRtcSignal.Answer("v=0 resposta"), signals[1])
        assertEquals("0", ((signals[2] as WebRtcSignal.Candidate).json).string("sdpMid"))
        assertEquals("v=0 oferta", ha.lastReceived("camera/webrtc/offer")?.string("offer"))

        sub.close()
        withTimeout(5_000) { while (ha.countReceived("unsubscribe_events") == 0) delay(20) }
        assertEquals(ha.lastReceived("camera/webrtc/offer")?.int("id"), ha.lastReceived("unsubscribe_events")?.int("subscription"))
    }

    @Test
    fun `sessão de uma vez não é refeita ao reconectar`() = runBlocking {
        connected()
        connection.subscribeOnce(HaWebRtc.offerRequest("camera.webrtc", "v=0")) { }
        ha.dropAll()
        withTimeout(5_000) { connection.state.first { it !is HaConnectionState.Connected } }
        withTimeout(5_000) { connection.state.first { it is HaConnectionState.Connected } }
        delay(200)
        assertEquals("a oferta antiga não é reenviada", 1, ha.countReceived("camera/webrtc/offer"))
    }

    @Test
    fun `candidato local vai só com os campos que o HA aceita`() {
        val browser = Json.parseToJsonElement(
            """{"candidate":"candidate:2 1 udp 2 10.0.0.5 50000 typ host","sdpMid":"0","sdpMLineIndex":0,"usernameFragment":"abc"}""",
        ) as JsonObject
        val payload = HaWebRtc.candidateRequest("camera.x", "s1", browser)!!
        val candidate = payload.obj("candidate")!!
        assertEquals(setOf("candidate", "sdpMid", "sdpMLineIndex"), candidate.keys)
        assertEquals("s1", payload.string("session_id"))
        assertNull(HaWebRtc.candidateRequest("camera.x", "s1", JsonObject(emptyMap())))
    }

    @Test
    fun `lê cada mensagem da negociação`() {
        assertEquals(WebRtcSignal.Error("webrtc_offer_failed", "Camera is off"), HaWebRtc.parse(buildJsonObject { put("type", "error"); put("code", "webrtc_offer_failed"); put("message", "Camera is off") }))
        val legacy = HaWebRtc.parse(buildJsonObject { put("type", "candidate"); put("candidate", "candidate:3 1 udp 3 1.2.3.4 1 typ srflx") }) as WebRtcSignal.Candidate
        assertEquals(0, legacy.json.int("sdpMLineIndex"))
        assertNull(HaWebRtc.parse(buildJsonObject { put("type", "outra") }))
        assertEquals(JsonObject(emptyMap()), HaWebRtc.peerConfiguration(null))
    }
}
