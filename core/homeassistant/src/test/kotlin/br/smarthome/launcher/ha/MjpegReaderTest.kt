package br.smarthome.launcher.ha

import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MjpegReaderTest {

    private val jpeg1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
    private val jpeg2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 9, 8, 0x0D, 0x0A, 7, 0xFF.toByte(), 0xD9.toByte())

    private fun part(bytes: ByteArray, withLength: Boolean): Buffer = Buffer().apply {
        writeUtf8("--frameboundary\r\nContent-Type: image/jpeg\r\n")
        if (withLength) writeUtf8("Content-Length: ${bytes.size}\r\n")
        writeUtf8("\r\n")
        write(bytes)
        writeUtf8("\r\n")
    }

    @Test
    fun separadorDoCabecalho() {
        assertEquals("frameboundary", MjpegReader.boundaryOf("multipart/x-mixed-replace;boundary=frameboundary"))
        assertEquals("abc", MjpegReader.boundaryOf("multipart/x-mixed-replace; boundary=\"abc\""))
        assertNull(MjpegReader.boundaryOf("image/jpeg"))
    }

    @Test
    fun comContentLength() {
        val stream = Buffer().apply {
            writeAll(part(jpeg1, withLength = true))
            writeAll(part(jpeg2, withLength = true))
        }
        val reader = MjpegReader(stream, "frameboundary")
        assertArrayEquals(jpeg1, reader.nextFrame())
        assertArrayEquals("bytes \\r\\n dentro do JPEG não atrapalham", jpeg2, reader.nextFrame())
        assertNull(reader.nextFrame())
    }

    @Test
    fun semContentLength() {
        val stream = Buffer().apply {
            writeAll(part(jpeg1, withLength = false))
            writeAll(part(jpeg1, withLength = false))
            writeUtf8("--frameboundary--\r\n")
        }
        val reader = MjpegReader(stream, "--frameboundary")
        assertArrayEquals(jpeg1, reader.nextFrame())
        assertArrayEquals(jpeg1, reader.nextFrame())
    }

    @Test
    fun fluxoCortadoTerminaSemErro() {
        val stream = Buffer().apply { writeUtf8("--frameboundary\r\nContent-Length: 100\r\n\r\n123") }
        assertNull(MjpegReader(stream, "frameboundary").nextFrame())
    }
}
