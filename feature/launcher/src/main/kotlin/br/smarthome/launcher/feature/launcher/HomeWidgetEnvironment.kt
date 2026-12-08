package br.smarthome.launcher.feature.launcher

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.CameraFrame
import br.smarthome.launcher.data.CameraWebRtc
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/** Liga os widgets da tela inicial ao ViewModel e à navegação. */
internal class HomeWidgetEnvironment(
    private val viewModel: HomeViewModel,
    private val openHaSettings: () -> Unit,
    private val showControls: (String) -> Unit,
    private val showCamera: (String) -> Unit,
    private val openApp: (AppEntry) -> Unit,
) : WidgetEnvironment {
    override val network: StateFlow<NetworkStatus> get() = viewModel.network
    override val haState: StateFlow<HaConnectionState> get() = viewModel.haState
    override fun entity(entityId: String): Flow<EntityState?> = viewModel.entity(entityId)
    override fun reconnectHomeAssistant() = viewModel.reconnectHomeAssistant()
    override fun openHomeAssistantSettings() = openHaSettings()
    override val entities: StateFlow<Map<String, EntityState>> get() = viewModel.entities
    override val selectedEntities: StateFlow<Set<String>> get() = viewModel.selectedEntities
    override fun callService(domain: String, service: String, entityId: String, data: JsonObject) =
        viewModel.callService(domain, service, entityId, data)
    override fun forecast(entityId: String, type: String): Flow<List<Forecast>> = viewModel.forecast(entityId, type)
    override fun openControls(entityId: String) = showControls(entityId)
    override fun cameraFrames(entityId: String, maxSide: Int): Flow<CameraFrame> = viewModel.cameraFrames(entityId, maxSide)
    override val cameraWebRtc: CameraWebRtc get() = viewModel.cameraWebRtc
    override suspend fun cameraSnapshot(entityId: String): ImageBitmap? = viewModel.cameraSnapshot(entityId)
    override fun openCamera(entityId: String) = showCamera(entityId)
    override suspend fun haImage(pathOrUrl: String): ImageBitmap? = viewModel.loadHaImage(pathOrUrl)
    override val installedApps: StateFlow<List<AppEntry>> get() = viewModel.apps
    override fun appIcon(app: AppEntry, sizePx: Int): Bitmap? = viewModel.loadIcon(app, sizePx)
    override fun launchApp(app: AppEntry) = openApp(app)
}
