package br.smarthome.launcher.feature.launcher.camera

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import br.smarthome.launcher.data.CameraFrame
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.model.CameraFit
import br.smarthome.launcher.model.CameraStream
import kotlinx.coroutines.delay

/**
 * Imagem de uma câmera: ao vivo (MJPEG) ou atualizada a cada [refreshSeconds]. Só recebe
 * quadros com a central na tela; fora dela, a conexão com a câmera é fechada.
 */
@Composable
fun CameraImage(
    entityId: String,
    live: Boolean,
    modifier: Modifier = Modifier,
    refreshSeconds: Int = 10,
    fit: CameraFit = CameraFit.CROP,
    maxSide: Int = 1280,
    showStatus: Boolean = true,
) {
    val env = LocalWidgetEnvironment.current
    val c = LauncherTheme.colors
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val inspection = LocalInspectionMode.current
    var image by remember(entityId) { mutableStateOf<ImageBitmap?>(null) }
    var problem by remember(entityId) { mutableStateOf<String?>(null) }
    var flowing by remember(entityId, live) { mutableStateOf(false) }

    if (!inspection) {
        LaunchedEffect(entityId, live, refreshSeconds, maxSide) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (live) {
                    env.cameraFrames(entityId, maxSide).collect { frame ->
                        when (frame) {
                            is CameraFrame.Image -> { image = frame.bitmap.asImageBitmap(); problem = null; flowing = true }
                            is CameraFrame.Problem -> { problem = frame.message; flowing = false }
                        }
                    }
                } else {
                    while (true) {
                        val snap = env.cameraSnapshot(entityId)
                        if (snap != null) { image = snap; problem = null } else problem = "Imagem indisponível"
                        delay(refreshSeconds.coerceAtLeast(2) * 1000L)
                    }
                }
            }
        }
    }

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        image?.let {
            Image(it, null, contentScale = if (fit == CameraFit.CROP) ContentScale.Crop else ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        if (showStatus && (image == null || problem != null)) {
            Text(
                problem?.let { if (image == null) it else "$it · tentando de novo" } ?: "Conectando à câmera…",
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        if (showStatus && live && flowing && problem == null) {
            LiveBadge("AO VIVO", Modifier.align(Alignment.TopEnd))
        }
    }
}

/** Selo no canto da câmera: "TEMPO REAL" (WebRTC) ou "AO VIVO" (MJPEG). */
@Composable
fun LiveBadge(label: String, modifier: Modifier = Modifier, realtime: Boolean = false) {
    val c = LauncherTheme.colors
    Row(
        modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(if (realtime) c.success else c.danger, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

/**
 * Câmera no modo escolhido: tempo real (WebRTC) quando a câmera tem e a rede permite — com
 * imagens ao vivo (MJPEG) na tela enquanto ele conecta; se não der, fica no MJPEG e tenta o
 * tempo real de novo a cada 5 minutos —, MJPEG direto, ou foto periódica.
 */
@Composable
fun CameraFeed(
    entityId: String,
    mode: CameraStream,
    modifier: Modifier = Modifier,
    refreshSeconds: Int = 10,
    fit: CameraFit = CameraFit.CROP,
    maxSide: Int = 1280,
    showStatus: Boolean = true,
    muted: Boolean = true,
) {
    val env = LocalWidgetEnvironment.current
    val webRtc = env.cameraWebRtc
    val inspection = LocalInspectionMode.current
    var fallback by remember(entityId, mode) { mutableStateOf<WebRtcFallback?>(null) }
    var realtime by remember(entityId, mode) { mutableStateOf(false) }
    LaunchedEffect(fallback) {
        if (fallback != null) {
            delay(WEBRTC_RETRY_MS)
            fallback = null
        }
    }
    if (mode == CameraStream.REALTIME && webRtc != null && fallback == null && !inspection) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            WebRtcVideo(
                entityId, webRtc, Modifier.fillMaxSize(), fit, muted,
                onPlaying = { realtime = it },
                onFallback = { realtime = false; fallback = it },
            )
            if (!realtime) {
                // Sem tela preta: imagens ao vivo por cima enquanto o tempo real conecta.
                CameraImage(entityId, live = true, Modifier.fillMaxSize(), refreshSeconds, fit, maxSide, showStatus)
            } else if (showStatus) {
                LiveBadge("TEMPO REAL", Modifier.align(Alignment.TopEnd), realtime = true)
            }
        }
    } else {
        CameraImage(entityId, live = mode != CameraStream.SNAPSHOT, modifier, refreshSeconds, fit, maxSide, showStatus)
    }
}

private const val WEBRTC_RETRY_MS = 5 * 60_000L
