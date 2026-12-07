package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoHistoryTest {

    @Test
    fun `desfazer e refazer na ordem`() {
        val h = UndoHistory<Int>()
        var state = 0
        fun change(to: Int, key: String? = null, at: Long = 0) { h.record(state, key, at); state = to }
        change(1); change(2); change(3)
        state = h.undo(state)!!; assertEquals(2, state)
        state = h.undo(state)!!; assertEquals(1, state)
        state = h.redo(state)!!; assertEquals(2, state)
        assertTrue(h.canUndo && h.canRedo)
    }

    @Test
    fun `nova alteração apaga o refazer`() {
        val h = UndoHistory<Int>()
        h.record(0, null, 0)
        assertEquals(0, h.undo(1))
        assertTrue(h.canRedo)
        h.record(0, null, 10)
        assertFalse(h.canRedo)
    }

    @Test
    fun `ajustes seguidos da mesma chave viram um passo`() {
        val h = UndoHistory<Int>(coalesceMillis = 1_000)
        h.record(0, "slider", 0)
        h.record(1, "slider", 300)
        h.record(2, "slider", 900)
        assertEquals(0, h.undo(3))
        assertFalse(h.canUndo)
    }

    @Test
    fun `mesma chave depois do intervalo ou chave diferente vira outro passo`() {
        val h = UndoHistory<Int>(coalesceMillis = 1_000)
        h.record(0, "a", 0)
        h.record(1, "a", 2_000)
        h.record(2, "b", 2_100)
        assertEquals(2, h.undo(3))
        assertEquals(1, h.undo(2))
        assertEquals(0, h.undo(1))
    }

    @Test
    fun `desfazer quebra o agrupamento`() {
        val h = UndoHistory<Int>(coalesceMillis = 1_000)
        h.record(0, "a", 0)
        assertEquals(0, h.undo(1))
        h.record(0, "a", 100) // mesmo controle logo depois de desfazer: passo novo
        h.record(5, "a", 200)
        assertEquals(0, h.undo(6))
    }

    @Test
    fun `limite de tamanho descarta os mais antigos`() {
        val h = UndoHistory<Int>(maxSize = 2)
        h.record(0, null, 0); h.record(1, null, 0); h.record(2, null, 0)
        assertEquals(2, h.undo(3))
        assertEquals(1, h.undo(2))
        assertNull(h.undo(1))
    }
}
