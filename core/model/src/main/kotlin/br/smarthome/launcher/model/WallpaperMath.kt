package br.smarthome.launcher.model

import kotlin.math.max

/** Trecho da imagem de origem (em pixels dela) que aparece na tela. */
data class CropRect(val left: Float, val top: Float, val width: Float, val height: Float)

/** Cálculos do papel de parede, sem dependência do Android (testados na JVM). */
object WallpaperMath {

    /**
     * Recorte da origem ([srcW]×[srcH]) que cobre o destino ([dstW]×[dstH]) sem distorcer,
     * ampliado [zoom] vezes e centrado no foco — sem nunca sair da imagem.
     */
    fun crop(srcW: Float, srcH: Float, dstW: Float, dstH: Float, zoom: Float, focusX: Float, focusY: Float): CropRect {
        if (srcW <= 0f || srcH <= 0f || dstW <= 0f || dstH <= 0f) return CropRect(0f, 0f, max(srcW, 0f), max(srcH, 0f))
        val scale = max(dstW / srcW, dstH / srcH) * zoom.coerceAtLeast(1f)
        val w = (dstW / scale).coerceAtMost(srcW)
        val h = (dstH / scale).coerceAtMost(srcH)
        val left = (focusX * srcW - w / 2).coerceIn(0f, srcW - w)
        val top = (focusY * srcH - h / 2).coerceIn(0f, srcH - h)
        return CropRect(left, top, w, h)
    }

    /**
     * Novo foco depois de arrastar a imagem ([dx], [dy] em pixels do destino). O foco fica
     * limitado ao que dá para mostrar, para o arraste responder logo ao voltar.
     */
    fun pan(
        srcW: Float, srcH: Float, dstW: Float, dstH: Float,
        zoom: Float, focusX: Float, focusY: Float, dx: Float, dy: Float,
    ): Pair<Float, Float> {
        if (srcW <= 0f || srcH <= 0f || dstW <= 0f || dstH <= 0f) return focusX to focusY
        val scale = max(dstW / srcW, dstH / srcH) * zoom.coerceAtLeast(1f)
        val halfW = (dstW / scale / srcW / 2).coerceAtMost(0.5f)
        val halfH = (dstH / scale / srcH / 2).coerceAtMost(0.5f)
        val fx = (focusX - dx / (scale * srcW)).coerceIn(halfW, 1f - halfW)
        val fy = (focusY - dy / (scale * srcH)).coerceIn(halfH, 1f - halfH)
        return fx to fy
    }

    /**
     * Matriz de cor 4×5 (formato do Android) para brilho (-1..1, até ±40%) e contraste
     * (0,5..1,5, em torno do cinza médio). null quando não muda nada.
     */
    fun adjustmentMatrix(brightness: Float, contrast: Float): FloatArray? {
        val c = contrast.coerceIn(0.5f, 1.5f)
        val b = brightness.coerceIn(-1f, 1f)
        if (c == 1f && b == 0f) return null
        val t = (1f - c) * 128f + b * 255f * 0.4f
        return floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /**
     * Desfoque de caixa em [passes] passadas (3 ≈ gaussiano), no lugar, sobre pixels ARGB.
     * As bordas repetem o último pixel. Roda em qualquer Android, sem RenderEffect.
     */
    fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3) {
        if (radius < 1 || width <= 0 || height <= 0) return
        require(pixels.size >= width * height) { "pixels menor que ${width}x$height" }
        val tmp = IntArray(width * height)
        repeat(passes) {
            pass(pixels, tmp, lines = height, length = width, lineStride = width, step = 1, radius = radius)
            pass(tmp, pixels, lines = width, length = height, lineStride = 1, step = width, radius = radius)
        }
    }

    private fun pass(src: IntArray, dst: IntArray, lines: Int, length: Int, lineStride: Int, step: Int, radius: Int) {
        val div = 2 * radius + 1
        val last = length - 1
        for (line in 0 until lines) {
            val base = line * lineStride
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val p = src[base + i.coerceIn(0, last) * step]
                a += p ushr 24
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            for (i in 0..last) {
                dst[base + i * step] = ((a / div) shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                val out = src[base + (i - radius).coerceIn(0, last) * step]
                val inn = src[base + (i + radius + 1).coerceIn(0, last) * step]
                a += (inn ushr 24) - (out ushr 24)
                r += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }
}
