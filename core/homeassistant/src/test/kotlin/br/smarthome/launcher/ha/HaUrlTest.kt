package br.smarthome.launcher.ha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaUrlTest {

    @Test
    fun `normaliza o que o usuário digita`() {
        assertEquals("http://192.168.0.10:8123", HaUrl.normalize("192.168.0.10:8123"))
        assertEquals("https://casa.duckdns.org", HaUrl.normalize(" https://casa.duckdns.org/ "))
        assertEquals("http://homeassistant.local:8123", HaUrl.normalize("http://homeassistant.local:8123/lovelace/0?edit=1"))
        assertNull(HaUrl.normalize(""))
        assertNull(HaUrl.normalize("http://"))
    }

    @Test
    fun `monta o endereço do websocket`() {
        assertEquals("http://192.168.0.10:8123/api/websocket", HaUrl.websocket("http://192.168.0.10:8123"))
        assertEquals("https://x.ui.nabu.casa/api/websocket", HaUrl.websocket("https://x.ui.nabu.casa"))
    }

    @Test
    fun `reconhece endereços locais`() {
        assertTrue(HaUrl.looksLocal("http://192.168.1.5:8123"))
        assertTrue(HaUrl.looksLocal("http://10.0.0.2"))
        assertTrue(HaUrl.looksLocal("http://homeassistant.local:8123"))
        assertTrue(HaUrl.looksLocal("http://homeassistant:8123"))
        assertFalse(HaUrl.looksLocal("https://casa.duckdns.org"))
        assertFalse(HaUrl.looksLocal("http://172.32.0.1"))
    }
}
