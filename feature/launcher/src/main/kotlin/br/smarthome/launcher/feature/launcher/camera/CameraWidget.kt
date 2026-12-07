package br.smarthome.launcher.feature.launcher.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.feature.launcher.widgets.EntityGate
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.WidgetTap
import br.smarthome.launcher.model.CameraSpec

/** Widget de câmera: imagem até a borda, nome por cima; toque abre em tela cheia. */
@Composable
fun CameraWidget(spec: CameraSpec) = EntityGate(spec) { entity ->
    val env = LocalWidgetEnvironment.current
    WidgetTap(onTap = { env.openCamera(entity.entityId) })
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(LauncherTheme.colors.cornerRadius))) {
        CameraImage(entity.entityId, spec.live, Modifier.fillMaxSize(), spec.refreshSeconds, spec.fit, maxSide = 960)
        if (spec.showName) {
            Text(
                spec.title ?: entity.friendlyName,
                style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                    .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
            )
        }
    }
}
