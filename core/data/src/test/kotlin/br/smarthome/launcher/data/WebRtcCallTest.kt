package br.smarthome.launcher.data

import br.smarthome.launcher.ha.int
import br.smarthome.launcher.ha.obj
import br.smarthome.launcher.ha.string
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class WebRtcCallTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sent = CopyOnWriteArrayList<JsonObject>()

    @After
    fun tearDown() = scope.cancel()

    private fun candidate(n: Int) = buildJsonObject {
        put("candidate", "candidate:$n 1 udp 1 10.0.0.$n 5000 typ host")
        put("sdpMid", "0")
        put("sdpMLineIndex", 0)
        put("usernameFragment", "x")
    }

    @Test
    fun `candidatos antes da sessão esperam e seguem em ordem`() = runBlocking {
        val call = WebRtcCall("camera.portao", scope) { sent += it }
        call.sendCandidate(candidate(1))
        call.sendCandidate(candidate(2))
        delay(50)
        assertTrue("sem sessão, nada é enviado", sent.isEmpty())

        call.onSession("s1")
        call.sendCandidate(candidate(3))
        withTimeout(2_000) { while (sent.size < 3) delay(10) }
        assertEquals(listOf("s1", "s1", "s1"), sent.map { it.string("session_id") })
        assertEquals("camera.portao", sent.first().string("entity_id"))
        assertEquals(setOf(1, 2, 3), sent.map { it.obj("candidate")!!.string("candidate")!!.substringAfter(":").substringBefore(" ").toInt() }.toSet())
        assertEquals(0, sent.first().obj("candidate")!!.int("sdpMLineIndex"))
    }

    @Test
    fun `depois de fechada não envia mais nada`() = runBlocking {
        var closedSubscription = false
        val call = WebRtcCall("camera.portao", scope) { sent += it }
        call.subscription = br.smarthome.launcher.ha.HaSubscription { closedSubscription = true }
        call.onSession("s1")
        call.close()
        call.sendCandidate(candidate(1))
        delay(50)
        assertTrue(sent.isEmpty())
        assertTrue("a sessão no HA é encerrada", closedSubscription)
    }
}
