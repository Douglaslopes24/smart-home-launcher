package br.smarthome.launcher.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** true para apps do perfil de trabalho. */
    val isWorkProfile: Boolean,
    /** Número de série do perfil — estável entre reinicializações, ao contrário do UserHandle. */
    val userSerial: Long = 0,
) {
    val packageName: String get() = component.packageName
    val key: String get() = component.flattenToShortString() + "#" + user.hashCode()
}

/**
 * Apps instaláveis pelo usuário, via LauncherApps — a API oficial para launchers, que também
 * enxerga perfis de trabalho e avisa quando algo é instalado/removido.
 */
class InstalledAppsRepository(private val context: Context, private val scope: CoroutineScope) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val infos = HashMap<String, LauncherActivityInfo>()
    private val iconCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private var reloadJob: Job? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = scheduleReload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = scheduleReload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = scheduleReload(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = scheduleReload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = scheduleReload()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        scheduleReload()
    }

    private fun scheduleReload(changedPackage: String? = null) {
        if (changedPackage != null) synchronized(iconCache) { iconCache.evictAll() }
        reloadJob?.cancel()
        reloadJob = scope.launch {
            delay(250) // agrupa rajadas de eventos (ex.: atualização de vários apps)
            _apps.value = withContext(Dispatchers.IO) { load() }
        }
    }

    private fun load(): List<AppEntry> {
        val own = context.packageName
        val mainUser = android.os.Process.myUserHandle()
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        val list = ArrayList<AppEntry>()
        synchronized(infos) {
            infos.clear()
            for (user in launcherApps.profiles) {
                val serial = runCatching { userManager.getSerialNumberForUser(user) }.getOrDefault(0L)
                for (info in launcherApps.getActivityList(null, user)) {
                    if (info.componentName.packageName == own) continue
                    val entry = AppEntry(info.label.toString(), info.componentName, user, user != mainUser, serial)
                    infos[entry.key] = info
                    list += entry
                }
            }
        }
        return list.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    /** Ícone com o selo do perfil de trabalho quando houver. Chamar fora da thread principal. */
    fun loadIcon(entry: AppEntry, sizePx: Int): Bitmap? {
        val cacheKey = entry.key + "@" + sizePx
        synchronized(iconCache) { iconCache.get(cacheKey) }?.let { return it }
        val info = synchronized(infos) { infos[entry.key] } ?: return null
        return runCatching {
            info.getBadgedIcon(context.resources.displayMetrics.densityDpi).toBitmap(sizePx, sizePx)
        }.onFailure { Log.w(TAG, "Ícone indisponível: ${entry.key}", it) }
            .getOrNull()
            ?.also { synchronized(iconCache) { iconCache.put(cacheKey, it) } }
    }

    fun launch(entry: AppEntry, sourceBounds: Rect? = null): Boolean = try {
        launcherApps.startMainActivity(entry.component, entry.user, sourceBounds, null)
        true
    } catch (e: Exception) { // SecurityException / ActivityNotFoundException se o app sumiu
        Log.w(TAG, "Falha ao abrir ${entry.key}", e)
        scheduleReload()
        false
    }

    fun openAppInfo(entry: AppEntry) {
        runCatching { launcherApps.startAppDetailsActivity(entry.component, entry.user, null, null) }
            .onFailure { Log.w(TAG, "Falha ao abrir detalhes", it) }
    }

    /** Abre o diálogo de desinstalação do sistema (o usuário confirma lá). */
    fun requestUninstall(entry: AppEntry): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", entry.packageName, null))
                .putExtra(Intent.EXTRA_USER, entry.user)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    /** App de um atalho salvo; null se foi desinstalado ou o perfil sumiu. */
    fun find(packageName: String, className: String, userSerial: Long): AppEntry? =
        _apps.value.firstOrNull { it.packageName == packageName && it.component.className == className && it.userSerial == userSerial }
            ?: _apps.value.firstOrNull { it.packageName == packageName && it.userSerial == userSerial }

    fun find(packageName: String, className: String?): AppEntry? =
        _apps.value.firstOrNull { it.packageName == packageName && (className == null || it.component.className == className) }

    private companion object {
        const val TAG = "InstalledApps"
    }
}
