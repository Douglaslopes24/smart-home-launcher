package br.smarthome.launcher.feature.launcher.camera

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import br.smarthome.launcher.designsystem.IconCircleButton
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.PillStyle
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.model.CameraFit

private enum class StreamMode(val label: String, val hasSound: Boolean) {
    REALTIME("Tempo real (WebRTC)", true),
    HLS("Vídeo (HLS)", true),
    MJPEG("Imagens ao vivo (MJPEG)", false),
}

/**
 * Câmera em tela cheia. Ordem de preferência: tempo real (WebRTC, sem atraso), vídeo HLS do
 * Home Assistant e, por fim, MJPEG ao vivo — cada um cai para o seguinte se não houver ou
 * falhar. Setas trocam de câmera quando aberta de um mosaico.
 */
@Composable
fun CameraViewer(
    cameras: List<String>,
    startIndex: Int,
    name: (String) -> String,
    hlsUrl: suspend (String) -> String?,
    onClose: () -> Unit,
) {
    var index by remember(cameras) { mutableIntStateOf(startIndex.coerceIn(0, (cameras.size - 1).coerceAtLeast(0))) }
    val entityId = cameras.getOrNull(index) ?: return
    var mode by remember(entityId) { mutableStateOf<StreamMode?>(null) }
    var url by remember(entityId) { mutableStateOf<String?>(null) }
    var available by remember(entityId) { mutableStateOf(listOf(StreamMode.MJPEG)) }
    var note by remember(entityId) { mutableStateOf<String?>(null) }
    var muted by remember { mutableStateOf(true) }
    var realtimePlaying by remember(entityId) { mutableStateOf(false) }
    val inspection = LocalInspectionMode.current
    val webRtc = LocalWidgetEnvironment.current.cameraWebRtc

    LaunchedEffect(entityId) {
        if (inspection) {
            mode = StreamMode.MJPEG
            return@LaunchedEffect
        }
        val realtime = webRtc != null && webRtc.supportsWebRtc(entityId)
        val hls = hlsUrl(entityId)
        url = hls
        available = listOfNotNull(StreamMode.REALTIME.takeIf { realtime }, StreamMode.HLS.takeIf { hls != null }, StreamMode.MJPEG)
        mode = available.first()
        if (!realtime) note = if (hls != null) "Esta câmera não oferece tempo real (WebRTC): mostrando vídeo HLS." else "Esta câmera não oferece vídeo: mostrando imagens ao vivo."
    }

    /** O modo atual falhou: segue para o próximo da lista. */
    fun fallFrom(failed: StreamMode, why: String) {
        val next = available.dropWhile { it != failed }.drop(1).firstOrNull() ?: StreamMode.MJPEG
        available = available - failed
        mode = next
        note = "$why: mostrando ${next.label.lowercase()}."
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        when (mode) {
            StreamMode.REALTIME -> webRtc?.let {
                Box(Modifier.fillMaxSize()) {
                    WebRtcVideo(
                        entityId, it, Modifier.fillMaxSize(), CameraFit.FIT, muted,
                        onPlaying = { playing -> realtimePlaying = playing },
                        onFallback = { f -> realtimePlaying = false; fallFrom(StreamMode.REALTIME, f.reason) },
                    )
                    // Imagens ao vivo por cima enquanto o tempo real conecta (sem tela preta).
                    if (!realtimePlaying) CameraImage(entityId, live = true, modifier = Modifier.fillMaxSize(), fit = CameraFit.FIT)
                }
            }
            StreamMode.HLS -> url?.let {
                HlsVideo(it, muted, onFailed = { fallFrom(StreamMode.HLS, "O vídeo HLS falhou") }, modifier = Modifier.fillMaxSize())
            }
            StreamMode.MJPEG -> CameraImage(entityId, live = true, modifier = Modifier.fillMaxSize(), fit = CameraFit.FIT)
            null -> Unit
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).background(Color.Black.copy(alpha = 0.45f), MaterialTheme.shapes.medium).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(name(entityId), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        listOfNotNull(mode?.label, if (cameras.size > 1) "${index + 1} de ${cameras.size}" else null).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f),
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (mode?.hasSound == true) {
                    IconCircleButton(if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, if (muted) "Ligar som" else "Tirar som", { muted = !muted }, size = 44.dp)
                    Spacer(Modifier.width(8.dp))
                }
                IconCircleButton(Icons.Filled.Close, "Fechar câmera", onClose, size = 44.dp)
            }
            Spacer(Modifier.weight(1f))
            note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), MaterialTheme.shapes.small).padding(8.dp))
                Spacer(Modifier.padding(4.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cameras.size > 1) {
                    IconCircleButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Câmera anterior", { index = (index - 1 + cameras.size) % cameras.size }, size = 48.dp)
                    IconCircleButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima câmera", { index = (index + 1) % cameras.size }, size = 48.dp)
                }
                Spacer(Modifier.weight(1f))
                if (available.size > 1) {
                    val next = available[(available.indexOf(mode) + 1) % available.size]
                    PillButton(
                        "Trocar para ${next.label.substringBefore(" (")}",
                        onClick = { note = null; realtimePlaying = false; mode = next },
                        style = PillStyle.TONAL,
                    )
                }
            }
        }
    }
}

@Composable
private fun HlsVideo(url: String, muted: Boolean, onFailed: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val failed by rememberUpdatedState(onFailed)
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(
                MediaItem.Builder().setUri(url)
                    .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(2_000).build())
                    .build(),
            )
            playWhenReady = true
            prepare()
        }
    }
    var aspect by remember(url) { mutableFloatStateOf(16f / 9f) }
    var ready by remember(url) { mutableStateOf(false) }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = failed()
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onRenderedFirstFrame() {
                ready = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    // Fora da tela, para de baixar vídeo.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { player.play() }
    Box(modifier, contentAlignment = Alignment.Center) {
        AndroidView(factory = { SurfaceView(it) }, update = { player.setVideoSurfaceView(it) }, modifier = Modifier.aspectRatio(aspect))
        if (!ready) Text("Carregando vídeo…", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
    }
}
