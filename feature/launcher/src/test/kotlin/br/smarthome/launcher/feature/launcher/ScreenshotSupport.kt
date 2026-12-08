package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.CameraFrame
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.feature.launcher.widgets.LocalTimeSource
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.TimeSource
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.ThemeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonObject
import java.time.ZoneId
import java.time.ZonedDateTime

/** 7/12/2026, 21:42:30 em Brasília — fixo para as capturas não mudarem a cada execução. */
val FixedTime = TimeSource { ZonedDateTime.of(2026, 12, 7, 21, 42, 30, 0, ZoneId.of("America/Sao_Paulo")) }

/** Ambiente fixo para capturas de tela determinísticas (só usado em testes). */
open class TestEnvironment(
    network: NetworkStatus = NetworkStatus(Transport.WIFI, internet = true, signalLevel = 4),
    haState: HaConnectionState = HaConnectionState.Connected("http://192.168.0.10:8123", "2026.12.0"),
    private val entityMap: Map<String, EntityState> = emptyMap(),
    private val forecasts: Map<String, List<Forecast>> = emptyMap(),
    apps: List<AppEntry> = emptyList(),
) : WidgetEnvironment {
    override val installedApps: StateFlow<List<AppEntry>> = MutableStateFlow(apps)

    /** Ícone de teste: círculo colorido com a inicial do app. */
    override fun appIcon(app: AppEntry, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hue = (app.label.hashCode() and 0x7fffffff) % 360
        paint.color = AndroidColor.HSVToColor(floatArrayOf(hue.toFloat(), 0.55f, 0.85f))
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
        paint.color = AndroidColor.WHITE
        paint.textSize = sizePx * 0.45f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(app.label.take(1), sizePx / 2f, sizePx * 0.64f, paint)
        return bitmap
    }

    override val network: StateFlow<NetworkStatus> = MutableStateFlow(network)
    override val haState: StateFlow<HaConnectionState> = MutableStateFlow(haState)
    override fun entity(entityId: String): Flow<EntityState?> = flowOf(entityMap[entityId])
    override fun reconnectHomeAssistant() {}
    override fun openHomeAssistantSettings() {}
    override val entities: StateFlow<Map<String, EntityState>> = MutableStateFlow(entityMap)
    override val selectedEntities: StateFlow<Set<String>> = MutableStateFlow(emptySet())
    override fun callService(domain: String, service: String, entityId: String, data: JsonObject) {}
    override fun forecast(entityId: String, type: String): Flow<List<Forecast>> = flowOf(forecasts[entityId].orEmpty())
    override fun openControls(entityId: String) {}
    override fun cameraFrames(entityId: String, maxSide: Int): Flow<CameraFrame> = emptyFlow()
    override suspend fun cameraSnapshot(entityId: String): ImageBitmap? = null
    override fun openCamera(entityId: String) {}
    override suspend fun haImage(pathOrUrl: String): ImageBitmap? = null
}

@Composable
fun ScreenshotFrame(
    theme: ThemeSettings = ThemeSettings(),
    env: WidgetEnvironment = TestEnvironment(),
    content: @Composable () -> Unit,
) {
    LauncherTheme(theme) {
        CompositionLocalProvider(LocalWidgetEnvironment provides env, LocalTimeSource provides FixedTime) {
            Box(Modifier.fillMaxSize().launcherBackground(LauncherTheme.colors)) { content() }
        }
    }
}

/** App de teste (nunca aparece no aplicativo). */
fun testApp(label: String, pkg: String) =
    AppEntry(label, android.content.ComponentName(pkg, "$pkg.Main"), android.os.Process.myUserHandle(), isWorkProfile = false)
