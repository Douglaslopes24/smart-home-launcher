package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnappingTest {

    private val noGrid = SnapSettings(guides = true, thresholdX = 0.02f, thresholdY = 0.02f)
    private val other = Frame(0.10f, 0.10f, 0.30f, 0.20f) // direita 0.40, base 0.30

    private fun close(expected: Float, actual: Float) = assertEquals(expected, actual, 0.0001f)

    @Test
    fun `mover gruda na borda de outro widget dentro do limite`() {
        val r = Snapping.move(Frame(0.115f, 0.60f, 0.20f, 0.10f), listOf(other), noGrid)
        close(0.10f, r.frame.x)
        assertTrue(0.10f in r.guidesX)
    }

    @Test
    fun `mover não gruda fora do limite`() {
        // bordas 0.45 / 0.55 / 0.65: a guia mais próxima (0.5 ou 0.40) está a 0.05
        val r = Snapping.move(Frame(0.45f, 0.62f, 0.20f, 0.10f), listOf(other), noGrid)
        close(0.45f, r.frame.x)
        assertTrue(r.guidesX.isEmpty())
    }

    @Test
    fun `centro do widget gruda no centro da tela`() {
        // centro em 0.51 → encaixa em 0.5
        val r = Snapping.move(Frame(0.36f, 0.62f, 0.30f, 0.10f), emptyList(), noGrid)
        close(0.35f, r.frame.x)
        assertTrue(0.5f in r.guidesX)
    }

    @Test
    fun `borda direita gruda na esquerda de outro`() {
        // direita em 0.115 → encaixa na esquerda do outro (0.10)
        val r = Snapping.move(Frame(0.015f, 0.62f, 0.10f, 0.10f), listOf(other), noGrid)
        close(0.0f, r.frame.x)
    }

    @Test
    fun `grade encaixa quando não há guia por perto`() {
        val s = SnapSettings(gridColumns = 10, gridRows = 20, guides = false)
        val r = Snapping.move(Frame(0.33f, 0.41f, 0.20f, 0.10f), emptyList(), s)
        close(0.30f, r.frame.x)
        close(0.40f, r.frame.y)
    }

    @Test
    fun `mover nunca sai da tela`() {
        val r = Snapping.move(Frame(0.95f, -0.2f, 0.30f, 0.10f), emptyList(), SnapSettings(guides = false))
        close(0.70f, r.frame.x)
        close(0f, r.frame.y)
    }

    @Test
    fun `redimensionar pela direita gruda na direita do outro`() {
        val start = Frame(0.10f, 0.50f, 0.20f, 0.10f) // direita 0.30
        val r = Snapping.resize(start, ResizeHandle.RIGHT, 0.105f, 0f, listOf(other), noGrid)
        close(0.40f, r.frame.right)
        close(0.10f, r.frame.x)
        assertTrue(0.40f in r.guidesX)
    }

    @Test
    fun `redimensionar respeita tamanho mínimo e bordas da tela`() {
        val start = Frame(0.50f, 0.50f, 0.20f, 0.20f)
        val tiny = Snapping.resize(start, ResizeHandle.BOTTOM_RIGHT, -0.5f, -0.5f, emptyList(), SnapSettings(guides = false))
        close(Frame.MIN_SIZE, tiny.frame.w)
        close(Frame.MIN_SIZE, tiny.frame.h)
        val huge = Snapping.resize(start, ResizeHandle.TOP_LEFT, -2f, -2f, emptyList(), SnapSettings(guides = false))
        close(0f, huge.frame.x)
        close(0f, huge.frame.y)
        close(0.70f, huge.frame.right)
        close(0.70f, huge.frame.bottom)
    }

    @Test
    fun `redimensionar pela esquerda mantém a borda direita`() {
        val start = Frame(0.40f, 0.40f, 0.20f, 0.20f)
        val r = Snapping.resize(start, ResizeHandle.LEFT, -0.13f, 0.3f, emptyList(), SnapSettings(gridColumns = 10, guides = false))
        close(0.30f, r.frame.x)
        close(0.60f, r.frame.right)
        close(0.40f, r.frame.y) // alça lateral não mexe na vertical
    }

    @Test
    fun `linhas da grade formam células quadradas`() {
        assertEquals(24, SnapSettings.rowsFor(12, 1080f, 2160f))
        assertEquals(7, SnapSettings.rowsFor(12, 2000f, 1200f))
        assertEquals(0, SnapSettings.rowsFor(0, 1000f, 1000f))
    }
}
