package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {

    private val locked = SecuritySettings(locked = true)

    @Test
    fun semPinOuDesbloqueadoNadaPede() {
        ProtectedAction.entries.forEach { a ->
            assertFalse(a.name, locked.needsPin(a, hasPin = false, sessionActive = false))
            assertFalse(a.name, SecuritySettings(locked = false).needsPin(a, hasPin = true, sessionActive = false))
        }
    }

    @Test
    fun bloqueadoPedeConformeAsOpcoes() {
        assertTrue(locked.needsPin(ProtectedAction.SETTINGS, true, false))
        assertTrue(locked.needsPin(ProtectedAction.EDIT, true, false))
        assertTrue(locked.needsPin(ProtectedAction.APPS, true, false))
        assertFalse(locked.copy(protectApps = false).needsPin(ProtectedAction.APPS, true, false))
        assertFalse(locked.copy(protectSystemScreens = false).needsPin(ProtectedAction.SYSTEM, true, false))
    }

    @Test
    fun liberacaoTemporariaNaoValeParaDesfazerOBloqueio() {
        assertFalse(locked.needsPin(ProtectedAction.SETTINGS, true, sessionActive = true))
        assertTrue(locked.needsPin(ProtectedAction.UNLOCK, true, sessionActive = true))
        assertTrue(locked.needsPin(ProtectedAction.EXIT, true, sessionActive = true))
    }

    @Test
    fun formatoDoPin() {
        assertTrue(PinPolicy.isValid("1234"))
        assertTrue(PinPolicy.isValid("12345678"))
        assertFalse(PinPolicy.isValid("123"))
        assertFalse(PinPolicy.isValid("123456789"))
        assertFalse(PinPolicy.isValid("12a4"))
    }

    @Test
    fun esperaCrescente() {
        assertEquals(0, PinPolicy.waitAfter(4))
        assertEquals(30_000, PinPolicy.waitAfter(5))
        assertEquals(60_000, PinPolicy.waitAfter(6))
        assertEquals(120_000, PinPolicy.waitAfter(7))
        assertEquals("teto de 15 min", 15 * 60_000L, PinPolicy.waitAfter(50))
    }

    @Test
    fun hashDoPin() {
        val a = PinHasher.create("2468")
        val b = PinHasher.create("2468")
        assertNotEquals("sal diferente a cada vez", a, b)
        assertTrue(PinHasher.verify("2468", a))
        assertFalse(PinHasher.verify("2469", a))
        assertFalse(PinHasher.verify("2468", "lixo"))
        assertFalse("o PIN não aparece no texto guardado", a.contains("2468"))
    }

    @Test
    fun configuracoesAntigas() {
        val s = ModelJson.decodeFromString(AppSettings.serializer(), """{"launcher":{}}""")
        assertEquals(SecuritySettings(), s.security)
    }
}
