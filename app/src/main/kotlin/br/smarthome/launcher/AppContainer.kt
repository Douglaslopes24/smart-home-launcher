package br.smarthome.launcher

import android.content.ComponentName
import android.content.Context
import br.smarthome.launcher.data.AlertCenter
import br.smarthome.launcher.data.AlertSounds
import br.smarthome.launcher.data.BackupRepository
import br.smarthome.launcher.data.BrightnessEngine
import br.smarthome.launcher.data.CameraRepository
import br.smarthome.launcher.data.DeviceInfo
import br.smarthome.launcher.data.DeviceStatusMonitor
import br.smarthome.launcher.data.HaDiscovery
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.InstalledAppsRepository
import br.smarthome.launcher.data.KioskManager
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.NetworkMonitor
import br.smarthome.launcher.data.SecretStore
import br.smarthome.launcher.data.SecurityRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.data.SystemBrightness
import br.smarthome.launcher.data.WallpaperRepository
import br.smarthome.launcher.kiosk.KioskAdminReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Grafo de dependências. Cada repositório existe uma única vez e vive enquanto o processo
 * do launcher viver — que, sendo a tela inicial, é praticamente sempre.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Escopo do processo. IO porque quase tudo aqui é disco ou rede. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val layoutRepository = LayoutRepository(appContext, appScope)
    val settingsRepository = SettingsRepository(appContext, appScope)
    val networkMonitor = NetworkMonitor(appContext, appScope)
    val installedApps = InstalledAppsRepository(appContext, appScope)
    val secretStore = SecretStore(appContext)
    private val appVersion = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull() ?: "?"
    val homeAssistant = HomeAssistantRepository(appScope, settingsRepository, networkMonitor, secretStore, appVersion)
    val haDiscovery = HaDiscovery(appContext)
    val deviceStatus = DeviceStatusMonitor(appContext, appScope)
    val systemBrightness = SystemBrightness(appContext)
    val wallpapers = WallpaperRepository(appContext)
    val alertCenter = AlertCenter(appContext, appScope, homeAssistant, settingsRepository, defaultDeviceName = DeviceInfo.current().model)
    val alertSounds = AlertSounds(appContext)

    val security = SecurityRepository(secretStore, settingsRepository, appScope)
    val brightness = BrightnessEngine(appContext, appScope, settingsRepository, homeAssistant, deviceStatus)
    val cameras = CameraRepository(homeAssistant, appScope)
    val backups = BackupRepository(
        appContext, layoutRepository, settingsRepository, wallpapers,
        appVersion = appVersion,
    )
    val kiosk = KioskManager(
        appContext,
        admin = ComponentName(appContext, KioskAdminReceiver::class.java),
        home = ComponentName(appContext, MainActivity::class.java),
    )

    /** A central está na tela (atividade iniciada). Atualizado pela MainActivity. */
    val visible = MutableStateFlow(false)
}
