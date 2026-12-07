package br.smarthome.launcher.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

enum class Transport(val label: String) {
    WIFI("Wi-Fi"), ETHERNET("Ethernet"), CELLULAR("Dados móveis"), VPN("VPN"), OTHER("Rede"), NONE("Sem rede")
}

data class NetworkStatus(
    val transport: Transport = Transport.NONE,
    /** O Android confirmou acesso à internet (não só "conectado ao roteador"). */
    val internet: Boolean = false,
    val metered: Boolean = false,
    /** 0..4 quando o sistema informa a intensidade do sinal; null se desconhecida. */
    val signalLevel: Int? = null,
) {
    val connected: Boolean get() = transport != Transport.NONE
    /** Rede onde o endereço local do Home Assistant costuma ser alcançável. */
    val isLocalCapable: Boolean get() = transport == Transport.WIFI || transport == Transport.ETHERNET
}

/** Estado real da rede, via callbacks do ConnectivityManager (sem polling). */
class NetworkMonitor(context: Context, scope: CoroutineScope) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    val status: StateFlow<NetworkStatus> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.toStatus())
            }

            override fun onLost(network: Network) {
                trySend(NetworkStatus())
            }
        }
        trySend(cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.toStatus() ?: NetworkStatus())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, NetworkStatus())

    private fun NetworkCapabilities.toStatus(): NetworkStatus {
        val transport = when {
            hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
            hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.CELLULAR
            hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> Transport.VPN
            else -> Transport.OTHER
        }
        val signal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) signalStrength else Int.MIN_VALUE
        val level = when {
            signal == Int.MIN_VALUE || transport != Transport.WIFI -> null
            signal >= -55 -> 4
            signal >= -66 -> 3
            signal >= -77 -> 2
            signal >= -88 -> 1
            else -> 0
        }
        return NetworkStatus(
            transport = transport,
            internet = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            metered = !hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            signalLevel = level,
        )
    }
}
