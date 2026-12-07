package br.smarthome.launcher.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTest {

    private fun h(hour: Int, minute: Int = 0) = hour * 60 + minute

    @Test
    fun intervalosDoDiaEDaNoite() {
        val dia = TimedWallpaper("d", h(8), h(18), Wallpaper())
        assertTrue(dia.covers(h(8)))
        assertTrue(dia.covers(h(17, 59)))
        assertTrue("o fim não está incluído", !dia.covers(h(18)))
        val noite = TimedWallpaper("n", h(19), h(6), Wallpaper())
        assertTrue(noite.covers(h(23, 30)))
        assertTrue(noite.covers(h(2)))
        assertTrue(!noite.covers(h(12)))
        assertTrue("início igual ao fim = dia todo", TimedWallpaper("t", h(5), h(5), Wallpaper()).covers(h(15)))
        assertEquals("19:00–06:00", noite.label)
    }

    @Test
    fun fundoAtivo() {
        val principal = Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "aurora")
        val noite = Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "brasa")
        val s = WallpaperSettings(principal, listOf(TimedWallpaper("n", h(19), h(6), noite)))
        assertEquals(principal, s.activeAt(h(12)))
        assertEquals(noite, s.activeAt(h(22)))
        assertEquals(noite, s.activeAt(h(5, 59)))
        assertEquals(principal, s.activeAt(h(6)))
    }

    @Test
    fun imagensReferenciadas() {
        val s = WallpaperSettings(
            Wallpaper(kind = WallpaperKind.BUILTIN, imageFile = "wp_a.jpg"),
            listOf(TimedWallpaper("n", 0, 60, Wallpaper(kind = WallpaperKind.IMAGE, imageFile = "wp_b.jpg"))),
        )
        assertEquals("imagem guardada mesmo com outro tipo escolhido", setOf("wp_a.jpg", "wp_b.jpg"), s.images())
        assertEquals(setOf("wp_a.jpg"), s.removeSlot("n").images())
    }

    @Test
    fun recorteCobreATelaSemSair() {
        // Foto paisagem 4000×3000 numa tela retrato 1000×2000: altura manda.
        val c = WallpaperMath.crop(4000f, 3000f, 1000f, 2000f, zoom = 1f, focusX = 0.5f, focusY = 0.5f)
        assertEquals(3000f, c.height, 0.01f)
        assertEquals(1500f, c.width, 0.01f)
        assertEquals(1250f, c.left, 0.01f)
        assertEquals(0f, c.top, 0.01f)
        // Foco na ponta esquerda não sai da imagem.
        assertEquals(0f, WallpaperMath.crop(4000f, 3000f, 1000f, 2000f, 1f, 0f, 0.5f).left, 0.01f)
        // Zoom 2× mostra metade.
        val z = WallpaperMath.crop(4000f, 3000f, 1000f, 2000f, 2f, 0.5f, 0.5f)
        assertEquals(750f, z.width, 0.01f)
        assertEquals(1500f, z.height, 0.01f)
        assertEquals(750f, z.top, 0.01f)
    }

    @Test
    fun arrastarMoveOFocoEPara() {
        // Arrastar a imagem para a direita mostra mais da esquerda (foco diminui).
        val (fx, fy) = WallpaperMath.pan(4000f, 3000f, 1000f, 2000f, 1f, 0.5f, 0.5f, dx = 100f, dy = 0f)
        assertTrue(fx < 0.5f)
        assertEquals("altura já está toda visível", 0.5f, fy, 0.0001f)
        // Arrastar muito vai até a borda e para no limite mostrável.
        val (edge, _) = WallpaperMath.pan(4000f, 3000f, 1000f, 2000f, 1f, 0.5f, 0.5f, dx = 1e6f, dy = 0f)
        assertEquals(1500f / 4000f / 2f, edge, 0.0001f)
    }

    @Test
    fun matrizDeCor() {
        assertNull(WallpaperMath.adjustmentMatrix(0f, 1f))
        val m = WallpaperMath.adjustmentMatrix(0.5f, 1f)!!
        assertEquals(51f, m[4], 0.01f)
        val c = WallpaperMath.adjustmentMatrix(0f, 1.5f)!!
        assertEquals(1.5f, c[0], 0.0001f)
        assertEquals("contraste gira em torno do cinza médio", -64f, c[4], 0.01f)
    }

    @Test
    fun desfoqueConservaCorUniformeEEspalhaPonto() {
        val w = 9
        val h = 7
        val uniform = IntArray(w * h) { 0xFF336699.toInt() }
        val copy = uniform.copyOf()
        WallpaperMath.boxBlur(uniform, w, h, radius = 2)
        assertArrayEquals(copy, uniform)

        val px = IntArray(w * h) { 0xFF000000.toInt() }
        px[3 * w + 4] = 0xFFFFFFFF.toInt()
        WallpaperMath.boxBlur(px, w, h, radius = 1, passes = 1)
        val center = px[3 * w + 4] and 0xFF
        val neighbor = px[3 * w + 5] and 0xFF
        val far = px[0] and 0xFF
        assertTrue(center in 1..254)
        assertEquals("vizinho recebe o mesmo que o centro (caixa)", center, neighbor)
        assertEquals(0, far)
    }

    @Test
    fun perfilAntigoSemFundo() {
        val json = """{"id":"p","name":"Casa","pages":[]}"""
        val p = ModelJson.decodeFromString(Profile.serializer(), json)
        assertEquals(WallpaperSettings(), p.wallpaper)
        assertEquals(WallpaperKind.THEME, p.wallpaper.main.kind)
    }
}
