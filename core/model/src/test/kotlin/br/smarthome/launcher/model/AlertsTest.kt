package br.smarthome.launcher.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsTest {

    private fun json(s: String): JsonObject = ModelJson.parseToJsonElement(s).jsonObject
    private fun show(s: String): Alert = (AlertParser.parse(json(s), 1_000L) { "gerado" } as AlertCommand.Show).alert

    @Test
    fun alertaCompleto() {
        val a = show(
            """{"id":"porta-1","title":"Porta aberta","message":"Entrada","icon":"mdi:door-open","image":"/api/camera_proxy/camera.entrada",
               "camera":"camera.entrada","sound":"alarme","priority":"crítica","duration":"30","style":"tela cheia","animation":"pulsar",
               "color":"#FF5500","open":"camera.entrada","tag":"porta","targets":"Sala, Cozinha",
               "actions":[{"title":"Abrir portão","service":"cover.open_cover","data":{"entity_id":"cover.portao"}},{"title":"Ignorar"}]}""",
        )
        assertEquals("porta-1", a.id)
        assertEquals(AlertPriority.CRITICAL, a.priority)
        assertEquals(AlertSound.ALARM, a.sound)
        assertEquals(30, a.durationSeconds)
        assertEquals(AlertStyle.FULLSCREEN, a.style)
        assertEquals(AlertAnimation.PULSE, a.animation)
        assertEquals(0xFFFF5500L, a.color)
        assertEquals(listOf("Sala", "Cozinha"), a.targets)
        assertEquals("cover.open_cover", a.actions[0].service)
        assertTrue("botão só com título fecha o alerta", a.actions[1].dismiss)
        assertEquals(1_000L, a.receivedAt)
    }

    @Test
    fun tolerantesELimitados() {
        val a = show("""{"title":"  Movimento ","priority":"ALTA","duration":-5,"camera":"light.sala","color":"azul","actions":[{"service":"x"}]}""")
        assertEquals("gerado", a.id)
        assertEquals("Movimento", a.title)
        assertEquals(AlertPriority.HIGH, a.priority)
        assertEquals(0, a.durationSeconds)
        assertNull("só câmeras", a.camera)
        assertNull("cor inválida é ignorada", a.color)
        assertTrue("botão sem título é descartado", a.actions.isEmpty())
        assertEquals(1000, show("""{"message":"${"x".repeat(5000)}"}""").message.length)
        assertEquals(4, show("""{"title":"t","actions":[${(1..9).joinToString(",") { """{"title":"b$it"}""" }}]}""").actions.size)
    }

    @Test
    fun semTextoNaoEAlerta() {
        assertNull(AlertParser.parse(json("""{"title":" ","icon":"mdi:bell"}"""), 0) { "x" })
    }

    @Test
    fun apagar() {
        val c = AlertParser.parse(json("""{"clear":true,"tag":"porta"}"""), 0) { "x" }
        assertEquals(AlertCommand.Clear("porta", null, emptyList()), c)
        val viaEntidade = AlertParser.parse(json("""{"event_type":"clear","id":"a1"}"""), 0) { "x" }
        assertEquals(AlertCommand.Clear(null, "a1", emptyList()), viaEntidade)
        assertNull("apagar sem dizer o quê é ignorado", AlertParser.parse(json("""{"clear":"sim"}"""), 0) { "x" })
    }

    @Test
    fun destinos() {
        val a = show("""{"title":"t","targets":["Painel da Sala"]}""")
        assertTrue(a.isFor("painel da sala"))
        assertTrue(!a.isFor("Cozinha"))
        assertTrue(show("""{"title":"t"}""").isFor("Qualquer"))
        assertTrue("sem acento também", show("""{"title":"t","target":"Escritório"}""").isFor("escritorio"))
    }

    private fun alert(id: String, priority: AlertPriority = AlertPriority.NORMAL, at: Long = 0, tag: String? = null, duration: Int? = null) =
        Alert(id = id, title = id, priority = priority, receivedAt = at, tag = tag, durationSeconds = duration)

    @Test
    fun filaPorPrioridadeEEtiqueta() {
        var q = emptyList<ActiveAlert>()
        q = AlertQueue.add(q, alert("a", at = 1), now = 1, defaultSeconds = 20).first
        q = AlertQueue.add(q, alert("b", AlertPriority.CRITICAL, at = 2), now = 2, defaultSeconds = 20).first
        q = AlertQueue.add(q, alert("c", at = 3, tag = "porta"), now = 3, defaultSeconds = 20).first
        assertEquals(listOf("b", "c", "a"), q.map { it.alert.id })
        assertNull("crítico fica até fechar", q.first().expiresAt)
        assertEquals(3 + 20_000L, q[1].expiresAt)

        val (q2, replaced) = AlertQueue.add(q, alert("d", at = 4, tag = "porta"), now = 4, defaultSeconds = 20)
        assertEquals(listOf("c"), replaced.map { it.id })
        assertEquals(listOf("b", "d", "a"), q2.map { it.alert.id })

        val (q3, cleared) = AlertQueue.clear(q2, tag = "porta", id = null)
        assertEquals(listOf("d"), cleared.map { it.id })
        val (q4, expired) = AlertQueue.expire(q3, now = 1 + 20_000L)
        assertEquals(listOf("a"), expired.map { it.id })
        assertEquals(listOf("b"), q4.map { it.alert.id })
        assertNull(AlertQueue.nextExpiry(q4))
    }

    @Test
    fun filaLimitada() {
        var q = emptyList<ActiveAlert>()
        var dropped = emptyList<Alert>()
        repeat(AlertQueue.MAX_ACTIVE + 2) { i ->
            val r = AlertQueue.add(q, alert("n$i", at = i.toLong()), now = 0, defaultSeconds = 0)
            q = r.first
            dropped = dropped + r.second
        }
        assertEquals(AlertQueue.MAX_ACTIVE, q.size)
        assertEquals("os mais antigos saem", listOf("n0", "n1"), dropped.map { it.id })
    }

    @Test
    fun historico() {
        var h = AlertHistory()
        h = h.add(alert("a")).add(alert("b"))
        h = h.resolve("a", AlertOutcome.ACTION, at = 5, actionTitle = "Abrir")
        assertEquals(listOf("b", "a"), h.records.map { it.alert.id })
        assertEquals(AlertOutcome.ACTION, h.records[1].outcome)
        assertEquals("só resolve uma vez", AlertOutcome.ACTION, h.resolve("a", AlertOutcome.EXPIRED, 9).records[1].outcome)
        assertEquals(3, (1..5).fold(AlertHistory()) { acc, i -> acc.add(alert("x$i"), max = 3) }.records.size)
    }

    @Test
    fun aparenciaESom() {
        val s = AlertSettings(defaultStyle = AlertStyle.BANNER)
        assertEquals(AlertStyle.FULLSCREEN, s.styleFor(alert("c", AlertPriority.CRITICAL).copy(style = AlertStyle.BANNER)))
        assertEquals(AlertStyle.BANNER, s.styleFor(alert("n")))
        assertEquals(AlertStyle.CARD, s.styleFor(alert("n").copy(style = AlertStyle.CARD)))
        assertEquals(AlertSound.ALARM, s.soundFor(alert("c", AlertPriority.CRITICAL)))
        assertEquals(AlertSound.NONE, s.soundFor(alert("l", AlertPriority.LOW)))
        assertEquals(AlertSound.NONE, s.copy(sounds = false).soundFor(alert("c", AlertPriority.CRITICAL)))
    }

    @Test
    fun historicoIdaEVolta() {
        val h = AlertHistory(listOf(AlertRecord(show("""{"title":"t","actions":[{"title":"Ok","service":"script.x","data":{"a":1}}]}"""))), mapOf("event.x" to "2026"))
        val text = ModelJson.encodeToString(AlertHistory.serializer(), h)
        assertEquals(h, ModelJson.decodeFromString(AlertHistory.serializer(), text))
    }
}
