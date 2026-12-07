package br.smarthome.launcher.ha

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class HaPairingTest {

    private lateinit var server: MockWebServer
    private val http = OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).build()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private val base get() = server.url("/").toString().trimEnd('/')

    private suspend fun pair(code: String = "abcd-2345") =
        HaPairing.pair(http, base, code, name = "Painel da Sala", deviceId = "aparelho-0001", appVersion = "0.1.0")

    @Test
    fun `troca o código por um token e envia o que a integração espera`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"token":"tk","internal_url":"http://192.168.0.10:8123","external_url":"https://casa.ui.nabu.casa",
                   "location_name":"Casa","ha_version":"2026.12.0","integration_version":"0.2.0"}""",
            ),
        )
        val result = pair() as HaPairingResult.Paired
        assertEquals("tk", result.grant.token)
        assertEquals("Casa", result.grant.locationName)
        assertEquals(base, result.baseUrl)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(HaPairing.PATH, request.path)
        val sent = Json.parseToJsonElement(request.body.readUtf8()) as JsonObject
        assertEquals("ABCD2345", sent.string("code"))
        assertEquals("aparelho-0001", sent.string("device_id"))
        assertEquals("Painel da Sala", sent.string("name"))
    }

    @Test
    fun `código mal digitado nem sai do aparelho`() = runBlocking {
        val result = pair("abc") as HaPairingResult.Failed
        assertEquals(HaPairingFailure.INVALID_CODE, result.failure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `sem a integração instalada, diz para instalar pelo HACS`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("404: Not Found"))
        val result = pair() as HaPairingResult.Failed
        assertEquals(HaPairingFailure.NOT_INSTALLED, result.failure)
        assertTrue(result.message, result.message.contains("HACS"))
    }

    @Test
    fun `cada recusa da integração vira um motivo claro`() {
        fun failure(status: Int, body: String) = (HaPairing.interpret(base, status, body) as HaPairingResult.Failed).failure
        assertEquals(HaPairingFailure.INVALID_CODE, failure(403, """{"message":"x","reason":"invalid"}"""))
        assertEquals(HaPairingFailure.EXPIRED_CODE, failure(403, """{"message":"x","reason":"expired"}"""))
        assertEquals(HaPairingFailure.LOCKED_CODE, failure(403, """{"message":"x","reason":"locked"}"""))
        assertEquals(HaPairingFailure.TOO_MANY_ATTEMPTS, failure(429, """{"message":"x"}"""))
        assertEquals(HaPairingFailure.USER_DISABLED, failure(409, """{"message":"x","reason":"user_disabled"}"""))
        assertEquals(HaPairingFailure.NOT_ONBOARDED, failure(409, """{"message":"x","reason":"not_onboarded"}"""))
        assertEquals(HaPairingFailure.UNEXPECTED, failure(200, """{"token":""}"""))
        assertEquals(HaPairingFailure.UNEXPECTED, failure(502, "<html>bad gateway</html>"))
        // A mensagem do servidor (em português) é a que o usuário vê.
        val msg = (HaPairing.interpret(base, 403, """{"message":"Código expirado: gere outro","reason":"expired"}""") as HaPairingResult.Failed).message
        assertEquals("Código expirado: gere outro", msg)
    }

    @Test
    fun `servidor fora do ar não trava`() = runBlocking {
        val port = server.port
        server.shutdown()
        val result = HaPairing.pair(http, "http://127.0.0.1:$port", "ABCD2345", "x", "aparelho-0001", "0.1.0") as HaPairingResult.Failed
        assertEquals(HaPairingFailure.UNREACHABLE, result.failure)
        server = MockWebServer() // para o tearDown
    }

    @Test
    fun `endereços salvos depois do pareamento`() {
        fun grant(internal: String?, external: String?) = HaPairingGrant("tk", internal, external, null, null, null)
        // Pareou pela rede local: guarda o externo do HA como remoto.
        assertEquals(
            "http://192.168.0.10:8123" to "https://casa.ui.nabu.casa",
            HaPairing.addresses(HaPairingResult.Paired("http://192.168.0.10:8123", grant("http://homeassistant.local:8123", "https://casa.ui.nabu.casa"))),
        )
        // Pareou pelo endereço remoto: o interno do HA vira o local.
        assertEquals(
            "http://192.168.0.10:8123" to "https://casa.duckdns.org",
            HaPairing.addresses(HaPairingResult.Paired("https://casa.duckdns.org", grant("http://192.168.0.10:8123", "https://casa.duckdns.org"))),
        )
        // Sem endereço externo configurado no HA: só o local.
        assertEquals("http://192.168.0.10:8123" to null, HaPairing.addresses(HaPairingResult.Paired("http://192.168.0.10:8123", grant(null, null))))
    }

    @Test
    fun `normaliza o código como a integração`() {
        assertEquals("ABCD2345", HaPairing.normalizeCode(" abcd-2345 "))
        assertEquals("ABCD2345", HaPairing.normalizeCode("AB CD 23 45"))
        assertNull(HaPairing.normalizeCode("ABCD-234"))
    }

    @Test
    fun `anúncio do Home Assistant na rede vira um servidor`() {
        val txt = mapOf("location_name" to "Casa", "uuid" to "u1", "version" to "2026.12.0", "internal_url" to "http://homeassistant.local:8123")
        val server = HaDiscoveryParsing.server(txt, "192.168.0.10", 8123, "Home")!!
        assertEquals("http://192.168.0.10:8123", server.baseUrl) // IP: não depende de DNS .local
        assertEquals("Casa", server.name)
        assertEquals("u1", server.uuid)
        // HTTPS anunciado pelo HA é respeitado (o certificado é do nome, não do IP).
        val https = HaDiscoveryParsing.server(mapOf("internal_url" to "https://ha.casa.lan:8123"), "192.168.0.10", 8123, "Home")!!
        assertEquals("https://ha.casa.lan:8123", https.baseUrl)
        val v6 = HaDiscoveryParsing.server(emptyMap(), "fe80::1%wlan0", 8123, "Home")!!
        assertEquals("http://[fe80::1]:8123", v6.baseUrl)
        assertEquals("Home", v6.name)
        assertNull(HaDiscoveryParsing.server(emptyMap(), null, 0, "Home"))
    }
}
