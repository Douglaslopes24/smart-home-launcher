package br.smarthome.launcher

import android.content.Context
import br.smarthome.launcher.data.DeviceStatusMonitor
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.InstalledAppsRepository
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.NetworkMonitor
import br.smarthome.launcher.data.SecretStore
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.data.SystemBrightness
import br.smarthome.launcher.data.WallpaperRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
    val homeAssistant = HomeAssistantRepository(appScope, settingsRepository, networkMonitor, secretStore)
    val deviceStatus = DeviceStatusMonitor(appContext, appScope)
    val systemBrightness = SystemBrightness(appContext)
    val wallpapers = WallpaperRepository(appContext)
}
