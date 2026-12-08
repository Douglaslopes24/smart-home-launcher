package br.smarthome.launcher.feature.launcher

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.AlertCenter
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.BatteryStatus
import br.smarthome.launcher.data.BrightnessEngine
import br.smarthome.launcher.data.CameraFrame
import br.smarthome.launcher.data.CameraRepository
import br.smarthome.launcher.data.CameraWebRtc
import br.smarthome.launcher.data.DeviceInfo
import br.smarthome.launcher.data.DeviceStatusMonitor
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.InstalledAppsRepository
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.NetworkMonitor
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.PinCheck
import br.smarthome.launcher.data.RadioState
import br.smarthome.launcher.data.SecurityRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.data.StorageStatus
import br.smarthome.launcher.data.SystemBrightness
import br.smarthome.launcher.data.SystemBrightnessState
import br.smarthome.launcher.data.WallpaperRepository
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.ha.HaException
import br.smarthome.launcher.model.ActiveAlert
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertAction
import br.smarthome.launcher.model.AppSettings
import br.smarthome.launcher.model.CameraSettings
import br.smarthome.launcher.model.DisplaySettings
import br.smarthome.launcher.model.EffectiveDisplay
import br.smarthome.launcher.model.LauncherBehavior
import br.smarthome.launcher.model.Profile
import br.smarthome.launcher.model.ProtectedAction
import br.smarthome.launcher.model.SecuritySettings
import br.smarthome.launcher.model.SideHandleSettings
import br.smarthome.launcher.model.ThemeMode
import br.smarthome.launcher.model.activateProfile
import br.smarthome.launcher.model.updateActiveProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

data class HomeUiState(
    val profile: Profile,
    val behavior: LauncherBehavior,
)

class HomeViewModel(
    private val layoutRepository: LayoutRepository,
    private val settingsRepository: SettingsRepository,
    networkMonitor: NetworkMonitor,
    private val appsRepository: InstalledAppsRepository,
    private val homeAssistant: HomeAssistantRepository,
    private val deviceStatus: DeviceStatusMonitor,
    private val systemBrightness: SystemBrightness,
    private val wallpapers: WallpaperRepository,
    private val alertCenter: AlertCenter,
    private val security: SecurityRepository,
    private val brightness: BrightnessEngine,
    private val cameras: CameraRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState?> = combine(
        layoutRepository.document.filterNotNull(),
        settingsRepository.settings.filterNotNull(),
    ) { doc, settings -> HomeUiState(doc.activeProfile, settings.launcher) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val network: StateFlow<NetworkStatus> = networkMonitor.status
    val haState: StateFlow<HaConnectionState> = homeAssistant.state

    fun entity(entityId: String): Flow<EntityState?> = homeAssistant.entity(entityId)

    fun reconnectHomeAssistant() = homeAssistant.reconnectNow()

    val entities: StateFlow<Map<String, EntityState>> = homeAssistant.entities

    val selectedEntities: StateFlow<Set<String>> = settingsRepository.settings
        .map { it?.homeAssistant?.selectedEntities ?: emptySet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Avisos curtos para a tela (falha ao acionar um dispositivo, por exemplo). */
    val messages: SharedFlow<String> = _messages

    fun callService(domain: String, service: String, entityId: String, data: JsonObject) {
        viewModelScope.launch {
            try {
                homeAssistant.callService(domain, service, data, listOf(entityId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val name = homeAssistant.entities.value[entityId]?.friendlyName ?: entityId
                val reason = when (e) {
                    is HaException.NotConnected -> "sem conexão com o Home Assistant"
                    is HaException.Timeout -> "o Home Assistant não respondeu"
                    is HaException.CommandFailed -> e.message ?: e.code
                    else -> e.message ?: e::class.simpleName.orEmpty()
                }
                _messages.tryEmit("Não foi possível acionar $name: $reason")
            }
        }
    }

    fun forecast(entityId: String, type: String): Flow<List<Forecast>> = homeAssistant.forecast(entityId, type)

    val apps: StateFlow<List<AppEntry>> = appsRepository.apps

    fun loadIcon(entry: AppEntry, sizePx: Int): Bitmap? = appsRepository.loadIcon(entry, sizePx)

    fun launch(entry: AppEntry, bounds: Rect?): Boolean = appsRepository.launch(entry, bounds)

    fun openAppInfo(entry: AppEntry) = appsRepository.openAppInfo(entry)

    fun uninstall(entry: AppEntry): Boolean = appsRepository.requestUninstall(entry)

    // ------------------------------------------------------------ configurações e painéis

    val settings: StateFlow<AppSettings?> = settingsRepository.settings

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun updateSideHandle(transform: (SideHandleSettings) -> SideHandleSettings) =
        updateSettings { it.copy(sideHandle = transform(it.sideHandle)) }

    fun setKeepScreenOn(enabled: Boolean) = updateSettings { it.copy(launcher = it.launcher.copy(keepScreenOn = enabled)) }

    fun setNightMode(enabled: Boolean) = updateSettings { it.copy(display = it.display.copy(nightMode = enabled)) }

    fun setSystemWideBrightness(enabled: Boolean) = updateSettings { it.copy(display = it.display.copy(systemWide = enabled)) }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            layoutRepository.update { doc -> doc.updateActiveProfile { it.copy(theme = it.theme.copy(mode = mode)) } }
        }
    }

    val battery: StateFlow<BatteryStatus?> = deviceStatus.battery
    val powerSave: StateFlow<Boolean> = deviceStatus.powerSave
    val wifi: StateFlow<RadioState> = deviceStatus.wifi
    val bluetooth: StateFlow<RadioState> = deviceStatus.bluetooth
    val deviceInfo: DeviceInfo get() = deviceStatus.info

    fun localAddresses(): List<String> = deviceStatus.localAddresses()

    fun storage(): StorageStatus? = deviceStatus.storage()

    // ------------------------------------------------------------ brilho

    val systemBrightnessState: StateFlow<SystemBrightnessState> = systemBrightness.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), systemBrightness.read())

    fun canWriteSystemBrightness(): Boolean = systemBrightness.canWrite()

    suspend fun loadWallpaper(name: String): ImageBitmap? = wallpapers.load(name)?.asImageBitmap()

    // ------------------------------------------------------------ perfis

    /** (id, nome) dos perfis, para a troca rápida. */
    val profiles: StateFlow<List<Pair<String, String>>> = layoutRepository.document
        .map { doc -> doc?.profiles?.map { it.id to it.name }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun activateProfile(id: String) {
        viewModelScope.launch { layoutRepository.update { it.activateProfile(id) } }
    }

    // ------------------------------------------------------------ câmeras

    fun cameraFrames(entityId: String, maxSide: Int): Flow<CameraFrame> = cameras.live(entityId, maxSide)

    suspend fun cameraSnapshot(entityId: String): ImageBitmap? = cameras.snapshot(entityId)?.asImageBitmap()

    suspend fun cameraHls(entityId: String): String? = cameras.hlsUrl(entityId)

    /** Negociação WebRTC (tempo real) das câmeras. */
    val cameraWebRtc: CameraWebRtc get() = cameras

    /** Câmeras conhecidas do HA, em ordem alfabética do nome. */
    val cameraEntities: StateFlow<List<EntityState>> = homeAssistant.entities
        .map { all -> all.values.filter { it.domain == "camera" }.sortedBy { it.friendlyName.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateCameras(transform: (CameraSettings) -> CameraSettings) =
        updateSettings { it.copy(cameras = transform(it.cameras)) }

    // ------------------------------------------------------------ bloqueio

    val securitySettings: StateFlow<SecuritySettings> = security.settings
    val hasPin: StateFlow<Boolean> = security.hasPin

    fun needsPin(action: ProtectedAction): Boolean = security.needsPin(action)

    suspend fun verifyPin(pin: String): PinCheck = security.verify(pin)

    fun lockNow() {
        viewModelScope.launch { security.lockNow() }
    }

    suspend fun unlock() = security.unlock()

    // ------------------------------------------------------------ alertas

    val alerts: StateFlow<List<ActiveAlert>> = alertCenter.active

    fun dismissAlert(id: String) = alertCenter.dismiss(id)

    suspend fun runAlertAction(alert: Alert, action: AlertAction): Result<Unit> = alertCenter.runAction(alert, action)

    /** Imagem do HA (câmera, /local…) para alertas; o token só vai para o próprio servidor. */
    suspend fun loadHaImage(pathOrUrl: String): ImageBitmap? = homeAssistant.fetchImage(pathOrUrl)?.asImageBitmap()

    private val _brightnessPreview = MutableStateFlow<Float?>(null)

    /** Brilho enquanto o dedo arrasta o controle: aplicado à janela na hora, sem gravar. */
    val brightnessPreview: StateFlow<Float?> = _brightnessPreview

    fun previewBrightness(level: Float) {
        _brightnessPreview.value = level.coerceIn(DisplaySettings.MIN_BRIGHTNESS, 1f)
    }

    /** Brilho que a tela usa agora (manual, modo noturno e regras). */
    val effectiveDisplay: StateFlow<EffectiveDisplay> = brightness.effective

    /** Acende a tela escura por alguns segundos. */
    fun wakeScreen() = brightness.wake(settingsRepository.settings.value?.brightness?.darkWakeSeconds ?: 30)

    fun commitBrightness(level: Float) {
        val value = level.coerceIn(DisplaySettings.MIN_BRIGHTNESS, 1f)
        viewModelScope.launch {
            val display = settingsRepository.settings.value?.display ?: DisplaySettings()
            // Com uma regra valendo (e sem modo noturno manual), o ajuste vale até a próxima regra.
            if (!display.nightMode && brightness.overrideCurrentRule(value)) {
                _brightnessPreview.value = null
                return@launch
            }
            when {
                display.nightMode -> settingsRepository.update { it.copy(display = it.display.copy(nightBrightness = value)) }
                display.systemWide && systemBrightness.canWrite() -> {
                    withContext(Dispatchers.IO) { systemBrightness.setLevel(value) }
                    delay(300) // o sistema aplica o novo brilho antes de a janela deixar de sobrepor
                }
                else -> settingsRepository.update { it.copy(display = it.display.copy(brightness = value)) }
            }
            _brightnessPreview.value = null
        }
    }

    /** Segue o sistema (modo da central) ou liga o brilho automático (modo do aparelho todo). */
    fun automaticBrightness() {
        viewModelScope.launch {
            val display = settingsRepository.settings.value?.display ?: DisplaySettings()
            if (display.systemWide && systemBrightness.canWrite()) {
                withContext(Dispatchers.IO) { systemBrightness.setAutomatic(true) }
            } else {
                settingsRepository.update { it.copy(display = it.display.copy(brightness = null)) }
            }
        }
    }
}
