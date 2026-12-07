package br.smarthome.launcher.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Alças de redimensionamento: quais bordas do retângulo cada uma move. */
enum class ResizeHandle(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    TOP_LEFT(left = true, top = true, right = false, bottom = false),
    TOP(left = false, top = true, right = false, bottom = false),
    TOP_RIGHT(left = false, top = true, right = true, bottom = false),
    RIGHT(left = false, top = false, right = true, bottom = false),
    BOTTOM_RIGHT(left = false, top = false, right = true, bottom = true),
    BOTTOM(left = false, top = false, right = false, bottom = true),
    BOTTOM_LEFT(left = true, top = false, right = false, bottom = true),
    LEFT(left = true, top = false, right = false, bottom = false),
}

/**
 * Regras de encaixe, em frações da tela.
 * @param gridColumns/gridRows 0 = sem grade.
 * @param thresholdX/thresholdY distância máxima para "grudar" numa guia (≈ 10 dp convertidos).
 */
data class SnapSettings(
    val gridColumns: Int = 0,
    val gridRows: Int = 0,
    val guides: Boolean = true,
    val thresholdX: Float = 0.02f,
    val thresholdY: Float = 0.01f,
    val minW: Float = Frame.MIN_SIZE,
    val minH: Float = Frame.MIN_SIZE,
) {
    companion object {
        /** Linhas da grade para que as células fiquem quadradas na tela atual. */
        fun rowsFor(columns: Int, widthPx: Float, heightPx: Float): Int =
            if (columns <= 0 || widthPx <= 0f) 0 else max(1, (columns * heightPx / widthPx).roundToInt())
    }
}

/** Retângulo resultante e as guias que ele tocou (para desenhar as linhas de alinhamento). */
data class SnapResult(
    val frame: Frame,
    val guidesX: List<Float> = emptyList(),
    val guidesY: List<Float> = emptyList(),
)

/**
 * Encaixe ao mover/redimensionar. As guias (bordas e centros dos outros widgets, centro e
 * bordas da tela) têm prioridade; sem guia por perto, a grade decide. O retângulo nunca sai
 * da tela nem fica menor que o mínimo.
 */
object Snapping {

    private const val EPS = 0.0005f
    private val PAGE_LINES = listOf(0f, 0.5f, 1f)

    fun move(frame: Frame, others: List<Frame>, s: SnapSettings): SnapResult {
        val w = frame.w.coerceIn(s.minW, 1f)
        val h = frame.h.coerceIn(s.minH, 1f)
        var x = frame.x.coerceIn(0f, 1f - w)
        var y = frame.y.coerceIn(0f, 1f - h)

        val linesX = if (s.guides) PAGE_LINES + others.flatMap { listOf(it.x, it.centerX, it.right) } else emptyList()
        val linesY = if (s.guides) PAGE_LINES + others.flatMap { listOf(it.y, it.centerY, it.bottom) } else emptyList()

        x += bestShift(listOf(x, x + w / 2f, x + w), linesX, s.thresholdX) ?: gridShift(x, s.gridColumns)
        y += bestShift(listOf(y, y + h / 2f, y + h), linesY, s.thresholdY) ?: gridShift(y, s.gridRows)
        x = x.coerceIn(0f, 1f - w)
        y = y.coerceIn(0f, 1f - h)

        return SnapResult(
            Frame(x, y, w, h),
            touched(listOf(x, x + w / 2f, x + w), linesX),
            touched(listOf(y, y + h / 2f, y + h), linesY),
        )
    }

    /** [dx]/[dy]: deslocamento acumulado do dedo desde o início do gesto, em frações. */
    fun resize(start: Frame, handle: ResizeHandle, dx: Float, dy: Float, others: List<Frame>, s: SnapSettings): SnapResult {
        val linesX = if (s.guides) PAGE_LINES + others.flatMap { listOf(it.x, it.right) } else emptyList()
        val linesY = if (s.guides) PAGE_LINES + others.flatMap { listOf(it.y, it.bottom) } else emptyList()

        var left = start.x
        var top = start.y
        var right = start.right
        var bottom = start.bottom
        if (handle.left) left = snapEdge(start.x + dx, linesX, s.thresholdX, s.gridColumns).coerceIn(0f, right - s.minW)
        if (handle.right) right = snapEdge(start.right + dx, linesX, s.thresholdX, s.gridColumns).coerceIn(left + s.minW, 1f)
        if (handle.top) top = snapEdge(start.y + dy, linesY, s.thresholdY, s.gridRows).coerceIn(0f, bottom - s.minH)
        if (handle.bottom) bottom = snapEdge(start.bottom + dy, linesY, s.thresholdY, s.gridRows).coerceIn(top + s.minH, 1f)

        val movedX = listOfNotNull(left.takeIf { handle.left }, right.takeIf { handle.right })
        val movedY = listOfNotNull(top.takeIf { handle.top }, bottom.takeIf { handle.bottom })
        return SnapResult(Frame(left, top, right - left, bottom - top), touched(movedX, linesX), touched(movedY, linesY))
    }

    private fun bestShift(edges: List<Float>, lines: List<Float>, threshold: Float): Float? {
        var best: Float? = null
        for (edge in edges) for (line in lines) {
            val d = line - edge
            if (abs(d) <= threshold && (best == null || abs(d) < abs(best))) best = d
        }
        return best
    }

    private fun gridShift(v: Float, cells: Int): Float =
        if (cells <= 0) 0f else (v * cells).roundToInt().toFloat() / cells - v

    private fun snapEdge(v: Float, lines: List<Float>, threshold: Float, cells: Int): Float {
        val nearest = lines.minByOrNull { abs(it - v) }
        if (nearest != null && abs(nearest - v) <= threshold) return nearest
        return v + gridShift(v, cells)
    }

    private fun touched(edges: List<Float>, lines: List<Float>): List<Float> =
        lines.filter { line -> edges.any { abs(it - line) < EPS } }.distinct()
}
