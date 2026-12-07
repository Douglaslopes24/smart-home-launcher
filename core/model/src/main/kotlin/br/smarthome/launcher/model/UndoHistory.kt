package br.smarthome.launcher.model

/**
 * Pilhas de desfazer/refazer de estados imutáveis.
 *
 * Alterações seguidas com a mesma chave (o mesmo controle deslizante, o mesmo campo de texto)
 * dentro de [coalesceMillis] viram um único passo — desfazer volta ao estado anterior ao
 * primeiro ajuste, não a cada pixel do arraste.
 */
class UndoHistory<T>(private val maxSize: Int = 60, private val coalesceMillis: Long = 1_500) {

    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var lastKey: String? = null
    private var lastAt = 0L

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Registra que [before] acabou de ser substituído por um estado novo. */
    fun record(before: T, key: String?, nowMillis: Long) {
        val merge = key != null && key == lastKey && nowMillis - lastAt < coalesceMillis
        if (!merge) {
            undoStack.addLast(before)
            if (undoStack.size > maxSize) undoStack.removeFirst()
        }
        redoStack.clear()
        lastKey = key
        lastAt = nowMillis
    }

    /** Estado a restaurar, ou null se não há o que desfazer. [current] vai para "refazer". */
    fun undo(current: T): T? = step(undoStack, redoStack, current)

    fun redo(current: T): T? = step(redoStack, undoStack, current)

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        lastKey = null
    }

    private fun step(from: ArrayDeque<T>, to: ArrayDeque<T>, current: T): T? {
        val target = from.removeLastOrNull() ?: return null
        to.addLast(current)
        lastKey = null
        return target
    }
}
