package br.smarthome.launcher.ha

import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException

/**
 * Lê quadros de um fluxo MJPEG (multipart/x-mixed-replace), como o do proxy de câmeras do
 * Home Assistant (`/api/camera_proxy_stream/<entidade>`). Aceita partes com ou sem
 * Content-Length — câmeras reais variam.
 */
class MjpegReader(private val source: BufferedSource, boundary: String) {

    private val delimiter = ("--" + boundary.trim().removePrefix("--")).encodeUtf8()

    /** Próximo quadro (bytes do JPEG); null quando o fluxo termina. */
    fun nextFrame(maxBytes: Long = MAX_FRAME_BYTES): ByteArray? {
        // Pula até o separador da próxima parte.
        val start = source.indexOf(delimiter)
        if (start < 0) return null
        source.skip(start + delimiter.size)
        source.readUtf8Line() ?: return null // resto da linha do separador ("--" final ou vazio)

        var length = -1L
        while (true) {
            val line = source.readUtf8Line() ?: return null
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0 && line.substring(0, colon).trim().equals("Content-Length", ignoreCase = true)) {
                length = line.substring(colon + 1).trim().toLongOrNull() ?: -1L
            }
        }
        if (length > maxBytes) throw IOException("Quadro grande demais ($length bytes)")
        if (length >= 0) {
            if (!source.request(length)) return null
            return source.readByteArray(length)
        }
        // Sem Content-Length: vai até o próximo separador.
        val end = source.indexOf(delimiter)
        if (end < 0) return null
        if (end > maxBytes) throw IOException("Quadro grande demais ($end bytes)")
        val bytes = source.readByteArray(end)
        return bytes.trimEndNewline()
    }

    private fun ByteArray.trimEndNewline(): ByteArray {
        var n = size
        while (n > 0 && (this[n - 1] == '\n'.code.toByte() || this[n - 1] == '\r'.code.toByte())) n--
        return if (n == size) this else copyOf(n)
    }

    companion object {
        const val MAX_FRAME_BYTES = 8L * 1024 * 1024

        /** O separador declarado no Content-Type ("multipart/x-mixed-replace; boundary=frame"). */
        fun boundaryOf(contentType: String?): String? =
            contentType?.let { Regex("boundary=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)?.trim() }
    }
}
