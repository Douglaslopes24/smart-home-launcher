package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesBackupTest {

    private var n = 0
    private fun id() = "id${n++}"

    @Test
    fun perfis() {
        var doc = DefaultLayouts.document()
        val principal = doc.activeProfile.id
        doc = doc.duplicateProfile(principal, "Noite", ::id)
        val noite = doc.activeProfile
        assertEquals("Noite", noite.name)
        assertEquals(2, doc.profiles.size)
        val originalWidgets = doc.profiles.first().pages.flatMap { it.widgets }.map { it.id }.toSet()
        assertTrue("cópia independente", noite.pages.flatMap { it.widgets }.none { it.id in originalWidgets })
        assertNotEquals(doc.profiles.first().pages.first().id, noite.pages.first().id)

        doc = doc.renameProfile(noite.id, "  Madrugada ")
        assertEquals("Madrugada", doc.activeProfile.name)
        assertEquals("nome em branco não apaga o nome", "Madrugada", doc.renameProfile(noite.id, "   ").activeProfile.name)
        doc = doc.moveProfile(noite.id, -1)
        assertEquals(listOf(noite.id, principal), doc.profiles.map { it.id })
        doc = doc.activateProfile(principal)
        assertEquals(principal, doc.activeProfileId)
        doc = doc.removeProfile(principal)
        assertEquals("removido o ativo, vale o que sobrou", noite.id, doc.activeProfileId)
        assertSame("nunca remove o último", doc, doc.removeProfile(noite.id))
    }

    private fun manifest(settings: AppSettings = AppSettings()) = BackupManifest(
        createdAt = 1L, appVersion = "0.1.0", layout = DefaultLayouts.document(), settings = settings, wallpapers = listOf("wp_1.jpg"),
    )

    @Test
    fun backupIdaEVolta() {
        val m = manifest(AppSettings(homeAssistant = HomeAssistantSettings(localUrl = "http://10.0.0.2:8123")))
        val back = BackupCodec.decode(BackupCodec.encode(m))
        assertEquals(m, back)
        val s = BackupCodec.summary(back)
        assertEquals(1, s.profiles)
        assertEquals("http://10.0.0.2:8123", s.homeAssistantUrl)
        assertEquals(1, s.wallpapers)
    }

    @Test
    fun backupInvalido() {
        listOf("""{"a":1}""", "lixo", """{"format":"outro","createdAt":1,"appVersion":"x","layout":{"activeProfileId":"a","profiles":[]},"settings":{}}""")
            .forEach { text -> assertTrue(runCatching { BackupCodec.decode(text) }.exceptionOrNull() is BackupError) }
        val futuro = BackupCodec.encode(manifest()).replace("\"version\":1", "\"version\":99")
        val erro = runCatching { BackupCodec.decode(futuro) }.exceptionOrNull()
        assertTrue(erro?.message.orEmpty().contains("mais nova"))
    }

    @Test
    fun restaurarMantemOQueEDoAparelho() {
        val atual = AppSettings(
            security = SecuritySettings(locked = true, lockTask = true),
            alerts = AlertSettings(deviceName = "Painel da Sala"),
            display = DisplaySettings(systemWide = true),
        )
        val importado = AppSettings(
            security = SecuritySettings(),
            alerts = AlertSettings(deviceName = "Cozinha", sounds = false),
            display = DisplaySettings(brightness = 0.4f, systemWide = false),
            launcher = LauncherBehavior(immersive = true),
        )
        val r = BackupCodec.merge(atual, importado)
        assertEquals(atual.security, r.security)
        assertEquals("Painel da Sala", r.alerts.deviceName)
        assertEquals(false, r.alerts.sounds)
        assertEquals(0.4f, r.display.brightness)
        assertEquals(true, r.display.systemWide)
        assertEquals(true, r.launcher.immersive)
    }

    @Test
    fun deslocamentoDePixels() {
        val seen = (0 until 9).map { PixelShift.offsetAt(it * 120_000L, stepMinutes = 2, maxDp = 3) }.toSet()
        assertEquals("passa pelas 9 posições", 9, seen.size)
        assertTrue(seen.all { (x, y) -> x in -3..3 && y in -3..3 })
        assertEquals(PixelShift.offsetAt(0, 2), PixelShift.offsetAt(119_999, 2))
    }

    @Test
    fun protetorDeTela() {
        val positions = (0 until 50).map { Screensaver.positionAt(it * 60_000L) }
        assertTrue(positions.all { (x, y) -> x in 0.15f..0.85f && y in 0.15f..0.85f })
        assertTrue("muda de lugar", positions.toSet().size > 40)
        assertEquals(Screensaver.positionAt(60_000L), Screensaver.positionAt(119_000L))
    }
}
