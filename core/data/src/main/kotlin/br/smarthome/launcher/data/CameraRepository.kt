package br.smarthome.launcher.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.MjpegReader
import br.smarthome.launcher.ha.string
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** O que a tela mostra de uma câmera ao vivo. */
sealed interface CameraFrame {
    data class Image(val bitmap: Bitmap) : CameraFrame
    data class Problem(val message: String) : CameraFrame
}

/**
 * Câmeras do Home Assistant.
 *
 * - Ao vivo em MJPEG pelo proxy do HA (`/api/camera_proxy_stream`): funciona com qualquer
 *   câmera — as que não têm MJPEG próprio viram imagens seguidas, geradas pelo HA.
 * - HLS (`camera/stream`), para tela cheia, quando a câmera tem stream.
 * O token vai só para o próprio servidor do HA.
 */
class CameraRepository(private val homeAssistant: HomeAssistantRepository) {

    // Sem tempo limite de leitura curto: um fluxo MJPEG fica aberto enquanto alguém olha.
    private val streamClient = homeAssistant.httpClient.newBuilder()
        .readTimeout(30, TimeUnit.SECONDS)
        .pingInterval(0, TimeUnit.SECONDS)
        .build()

    /**
     * Quadros ao vivo, enquanto observado; reconecta sozinho (2 s, 4 s… até 15 s) se cair.
     * No máximo ~8 quadros por segundo, reduzidos para [maxSide].
     */
    fun live(entityId: String, maxSide: Int = 1280): Flow<CameraFrame> = flow {
        var backoff = 2_000L
        while (currentCoroutineContext().isActive) {
            val base = waitForConnection()
            val url = base.toHttpUrlOrNull()?.resolve("/api/camera_proxy_stream/$entityId")
            val token = homeAssistant.currentToken()
            if (url == null || token == null) {
                emit(CameraFrame.Problem("Sem conexão com o Home Assistant"))
                delay(backoff)
                continue
            }
            try {
                val request = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
                streamClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException(if (response.code == 404) "Câmera não encontrada" else "HTTP ${response.code}")
                    val boundary = MjpegReader.boundaryOf(response.header("Content-Type")) ?: throw IOException("Câmera não enviou vídeo MJPEG")
                    val reader = MjpegReader(response.body!!.source(), boundary)
                    var last = 0L
                    while (currentCoroutineContext().isActive) {
                        val bytes = reader.nextFrame() ?: break
                        val now = System.currentTimeMillis()
                        if (now - last < MIN_FRAME_INTERVAL_MS) continue
                        decode(bytes, maxSide)?.let {
                            last = now
                            backoff = 2_000L
                            emit(CameraFrame.Image(it))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(CameraFrame.Problem(e.message ?: "Falha na câmera"))
            }
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(15_000L)
        }
    }.flowOn(Dispatchers.IO)

    /** Imagem atual da câmera (uma só). */
    suspend fun snapshot(entityId: String, maxSide: Int = 1280): Bitmap? = homeAssistant.fetchImage("/api/camera_proxy/$entityId", maxSide)

    /** Endereço HLS da câmera (com token de acesso embutido pelo HA), ou null se ela não tem stream. */
    suspend fun hlsUrl(entityId: String): String? {
        val base = homeAssistant.connectedBaseUrl()?.toHttpUrlOrNull() ?: return null
        val result = runCatching {
            homeAssistant.request(buildJsonObject {
                put("type", "camera/stream")
                put("entity_id", entityId)
                put("format", "hls")
            })
        }.getOrNull() as? JsonObject ?: return null
        val path = result.string("url") ?: return null
        return base.resolve(path)?.toString()
    }

    private suspend fun waitForConnection(): String =
        (homeAssistant.state.filter { it is HaConnectionState.Connected }.first() as HaConnectionState.Connected).url

    private fun decode(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private companion object {
        const val MIN_FRAME_INTERVAL_MS = 120L
    }
}
