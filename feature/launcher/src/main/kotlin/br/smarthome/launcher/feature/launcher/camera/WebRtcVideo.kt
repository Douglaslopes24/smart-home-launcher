package br.smarthome.launcher.feature.launcher.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import br.smarthome.launcher.data.CameraWebRtc
import br.smarthome.launcher.data.WebRtcCall
import br.smarthome.launcher.data.WebRtcClientConfig
import br.smarthome.launcher.ha.HaErrors
import br.smarthome.launcher.ha.HaException
import br.smarthome.launcher.ha.WebRtcSignal
import br.smarthome.launcher.model.CameraFit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Por que o tempo real não deu certo: a tela troca para imagens ao vivo (MJPEG). */
data class WebRtcFallback(val reason: String)

/**
 * Câmera em tempo real (WebRTC) desenhada pelo WebView do próprio Android: decodificação de
 * vídeo por hardware, sem biblioteca extra. A negociação passa pela conexão já autenticada com
 * o Home Assistant; o vídeo vem direto da câmera (go2rtc) para a central.
 *
 * Tenta de novo sozinho se a sessão cair. Sem suporte na câmera, ou sem primeira imagem depois
 * de algumas tentativas, chama [onFallback] para a tela mostrar MJPEG no lugar.
 */
@Composable
fun WebRtcVideo(
    entityId: String,
    webRtc: CameraWebRtc,
    modifier: Modifier = Modifier,
    fit: CameraFit = CameraFit.CROP,
    muted: Boolean = true,
    onPlaying: (Boolean) -> Unit = {},
    onFallback: (WebRtcFallback) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val playing by rememberUpdatedState(onPlaying)
    val fallback by rememberUpdatedState(onFallback)
    val player = remember(entityId) { WebRtcPlayer(context) }

    DisposableEffect(player) { onDispose { player.destroy() } }
    LaunchedEffect(player, fit) { player.setFit(fit) }
    LaunchedEffect(player, muted) { player.setMuted(muted) }

    LaunchedEffect(player) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!webRtc.supportsWebRtc(entityId)) {
                fallback(WebRtcFallback("Esta câmera não oferece tempo real (WebRTC)"))
                return@repeatOnLifecycle
            }
            val config = webRtc.webRtcClientConfig(entityId)
            player.pageReady.await()
            var failures = 0
            var everPlayed = false
            while (true) {
                val outcome = player.runSession(entityId, webRtc, config) { playing(it); if (it) everPlayed = true }
                playing(false)
                failures++
                // Nunca chegou imagem: sem caminho de rede até a câmera (ou decodificador ocupado).
                if (!everPlayed && failures >= MAX_FAILURES_BEFORE_FALLBACK) {
                    fallback(WebRtcFallback(outcome))
                    return@repeatOnLifecycle
                }
                delay(minOf(1_000L shl minOf(failures, 4), 15_000L))
            }
        }
    }

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(factory = { player.view }, modifier = Modifier.fillMaxSize())
    }
}

private const val MAX_FAILURES_BEFORE_FALLBACK = 2
private const val FIRST_FRAME_TIMEOUT_MS = 12_000L

/** O que chega do JavaScript e do Home Assistant, numa fila só (processada em ordem). */
private sealed interface RtcEvent {
    val generation: Int

    data class Offer(override val generation: Int, val sdp: String) : RtcEvent
    data class LocalCandidate(override val generation: Int, val json: JsonObject) : RtcEvent
    data class State(override val generation: Int, val state: String) : RtcEvent
    data class Playing(override val generation: Int) : RtcEvent
    data class Failure(override val generation: Int, val message: String) : RtcEvent
    data class Ha(override val generation: Int, val signal: WebRtcSignal) : RtcEvent
}

/** WebView que nunca fica com o toque: tocar na câmera continua abrindo a tela cheia. */
@SuppressLint("ViewConstructor")
private class PassiveWebView(context: Context) : WebView(context) {
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false
}

private class WebRtcPlayer(context: Context) {
    val pageReady = CompletableDeferred<Unit>()
    private val events = Channel<RtcEvent>(Channel.UNLIMITED)
    private var generation = 0

    @SuppressLint("SetJavaScriptEnabled")
    val view: WebView = PassiveWebView(context).apply {
        setBackgroundColor(AndroidColor.BLACK)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        isFocusable = false
        importantForAccessibility = WebView.IMPORTANT_FOR_ACCESSIBILITY_NO
        settings.javaScriptEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.domStorageEnabled = false
        settings.setSupportZoom(false)
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                pageReady.complete(Unit)
            }

            // A página é só nossa: nenhuma navegação sai dela.
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true
        }
        addJavascriptInterface(Bridge(), "Bridge")
        val page = context.assets.open(PAGE_ASSET).bufferedReader().use { it.readText() }
        loadDataWithBaseURL(PAGE_ORIGIN, page, "text/html", "utf-8", null)
    }

    /** Ponte JavaScript → Kotlin (chamada numa thread do WebView; só enfileira). */
    private inner class Bridge {
        @JavascriptInterface
        fun offer(gen: Int, sdp: String) {
            events.trySend(RtcEvent.Offer(gen, sdp))
        }

        @JavascriptInterface
        fun candidate(gen: Int, json: String) {
            runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()?.let { events.trySend(RtcEvent.LocalCandidate(gen, it)) }
        }

        @JavascriptInterface
        fun state(gen: Int, state: String) {
            events.trySend(RtcEvent.State(gen, state))
        }

        @JavascriptInterface
        fun playing(gen: Int) {
            events.trySend(RtcEvent.Playing(gen))
        }

        @JavascriptInterface
        fun error(gen: Int, message: String) {
            events.trySend(RtcEvent.Failure(gen, message))
        }
    }

    /**
     * Uma sessão: cria o RTCPeerConnection na página, troca oferta/resposta/candidatos com o HA
     * e fica tocando até a conexão cair. Devolve o motivo do fim (para mensagem e decisão).
     */
    suspend fun runSession(entityId: String, webRtc: CameraWebRtc, config: WebRtcClientConfig, onPlaying: (Boolean) -> Unit): String {
        val gen = ++generation
        var call: WebRtcCall? = null
        val earlyCandidates = mutableListOf<JsonObject>()
        var played = false
        var disconnectedAt = 0L
        val deadline = System.currentTimeMillis() + FIRST_FRAME_TIMEOUT_MS
        js("start($gen, ${config.configuration}, ${config.dataChannel?.let { JsonPrimitive(it) } ?: "null"})")
        try {
            while (true) {
                val now = System.currentTimeMillis()
                if (!played && now >= deadline) return "A câmera não enviou vídeo a tempo pelo WebRTC"
                // "disconnected" pode voltar sozinho em poucos segundos (troca de Wi-Fi); depois disso, recomeça.
                if (disconnectedAt != 0L && now - disconnectedAt > 6_000) return "Conexão de vídeo perdida"
                val wait = if (played) 2_000L else (deadline - now).coerceIn(1L, 2_000L)
                val event = withTimeoutOrNull(wait) { events.receiveCatching() } ?: continue
                val e = event.getOrNull() ?: return "Sessão encerrada"
                if (e.generation != gen) continue // restos de uma sessão anterior
                when (e) {
                    is RtcEvent.Offer -> {
                        val opened = webRtc.openWebRtc(entityId, e.sdp) { signal -> events.trySend(RtcEvent.Ha(gen, signal)) }
                        call = opened
                        earlyCandidates.forEach(opened::sendCandidate)
                        earlyCandidates.clear()
                    }
                    is RtcEvent.LocalCandidate -> call?.sendCandidate(e.json) ?: earlyCandidates.add(e.json)
                    is RtcEvent.Ha -> when (val signal = e.signal) {
                        is WebRtcSignal.Answer -> js("answer(${JsonPrimitive(signal.sdp)})")
                        is WebRtcSignal.Candidate -> js("candidate(${signal.json})")
                        is WebRtcSignal.Error -> return signal.message
                        is WebRtcSignal.Session -> Unit
                    }
                    is RtcEvent.Playing -> if (!played) {
                        played = true
                        onPlaying(true)
                    }
                    is RtcEvent.State -> when (e.state) {
                        "failed", "closed" -> return "Conexão de vídeo encerrada"
                        "disconnected" -> if (disconnectedAt == 0L) disconnectedAt = System.currentTimeMillis()
                        "connected" -> disconnectedAt = 0L
                    }
                    is RtcEvent.Failure -> return e.message
                }
            }
        } catch (e: HaException) {
            return HaErrors.describe(e)
        } finally {
            call?.close()
            js("stop()")
        }
    }

    fun setFit(fit: CameraFit) = js("fit('${if (fit == CameraFit.CROP) "cover" else "contain"}')")

    fun setMuted(muted: Boolean) = js("mute($muted)")

    private fun js(code: String) {
        if (pageReady.isCompleted) view.evaluateJavascript(code, null) else view.post { if (pageReady.isCompleted) view.evaluateJavascript(code, null) }
    }

    fun destroy() {
        events.close()
        view.evaluateJavascript("stop()", null)
        view.removeJavascriptInterface("Bridge")
        view.destroy()
    }

    companion object {
        /** Origem HTTPS fictícia: dá à página contexto seguro sem carregar nada de fora. */
        const val PAGE_ORIGIN = "https://camera.smart-home-launcher.invalid/"

        /** Página do player (em assets para poder ser testada num Chromium à parte, ver tools/). */
        const val PAGE_ASSET = "webrtc_camera.html"
    }
}
