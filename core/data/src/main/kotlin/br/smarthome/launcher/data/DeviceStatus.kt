package br.smarthome.launcher.data

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import java.net.Inet4Address

data class BatteryStatus(val percent: Int, val charging: Boolean, val plugged: Boolean)

enum class RadioState(val label: String) {
    ON("Ligado"),
    OFF("Desligado"),
    TURNING_ON("Ligando…"),
    TURNING_OFF("Desligando…"),
    /** O aparelho não tem o rádio. */
    ABSENT("Não disponível"),
    /** O sistema não informou (ex.: permissão negada pelo fabricante). */
    UNKNOWN("Desconhecido"),
}

data class StorageStatus(val freeBytes: Long, val totalBytes: Long)

/** Informações fixas do aparelho. */
data class DeviceInfo(val model: String, val androidVersion: String) {
    companion object {
        fun current() = DeviceInfo(
            model = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL
            else "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
    }
}

/**
 * Estado do aparelho para o painel rápido: bateria, economia de energia, Wi-Fi e Bluetooth.
 * Tudo por transmissões do sistema (sem polling) e só enquanto alguém observa.
 *
 * Apps comuns não podem ligar/desligar Wi-Fi (Android 10+), Bluetooth (13+) nem a economia de
 * energia: aqui só se lê o estado; o painel abre as telas do sistema para mudar.
 */
class DeviceStatusMonitor(private val context: Context, scope: CoroutineScope) {

    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    val info: DeviceInfo = DeviceInfo.current()

    val battery: StateFlow<BatteryStatus?> =
        broadcasts(IntentFilter(Intent.ACTION_BATTERY_CHANGED)) { it?.toBattery() }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    val powerSave: StateFlow<Boolean> =
        broadcasts(IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)) { powerManager.isPowerSaveMode }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), powerManager.isPowerSaveMode)

    val wifi: StateFlow<RadioState> =
        broadcasts(IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION)) { wifiState() }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), wifiState())

    val bluetooth: StateFlow<RadioState> =
        broadcasts(IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)) { bluetoothState() }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), bluetoothState())

    /** Endereços IPv4 do aparelho na rede atual (útil para achar o painel no roteador). */
    fun localAddresses(): List<String> = runCatching {
        connectivity.getLinkProperties(connectivity.activeNetwork)?.linkAddresses.orEmpty()
            .map { it.address }
            .filter { it is Inet4Address && !it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }
    }.getOrDefault(emptyList())

    fun storage(): StorageStatus? = runCatching {
        val fs = StatFs(Environment.getDataDirectory().path)
        StorageStatus(fs.availableBytes, fs.totalBytes)
    }.getOrNull()

    private fun wifiState(): RadioState = when (runCatching { wifiManager.wifiState }.getOrNull()) {
        WifiManager.WIFI_STATE_ENABLED -> RadioState.ON
        WifiManager.WIFI_STATE_DISABLED -> RadioState.OFF
        WifiManager.WIFI_STATE_ENABLING -> RadioState.TURNING_ON
        WifiManager.WIFI_STATE_DISABLING -> RadioState.TURNING_OFF
        null -> RadioState.ABSENT
        else -> RadioState.UNKNOWN
    }

    private fun bluetoothState(): RadioState {
        val adapter = bluetoothAdapter ?: return RadioState.ABSENT
        // Ler o estado não exige permissão em tempo de execução (até o Android 11 basta a
        // permissão normal BLUETOOTH, declarada no manifesto). Alguns fabricantes negam mesmo assim.
        return when (runCatching { adapter.state }.getOrNull()) {
            BluetoothAdapter.STATE_ON -> RadioState.ON
            BluetoothAdapter.STATE_OFF -> RadioState.OFF
            BluetoothAdapter.STATE_TURNING_ON -> RadioState.TURNING_ON
            BluetoothAdapter.STATE_TURNING_OFF -> RadioState.TURNING_OFF
            else -> RadioState.UNKNOWN
        }
    }

    /**
     * Valor atual e um novo a cada transmissão. As ações usadas aqui são protegidas — só o
     * sistema consegue enviá-las —, por isso o receptor pode ser exportado sem risco.
     */
    private fun <T> broadcasts(filter: IntentFilter, read: (Intent?) -> T) = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                trySend(read(intent))
            }
        }
        val sticky = ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        trySend(read(sticky))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun Intent.toBattery(): BatteryStatus? {
        val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return BatteryStatus(
            percent = level * 100 / scale,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            plugged = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
        )
    }
}
