package br.smarthome.launcher.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import br.smarthome.launcher.ha.HaDiscoveredServer
import br.smarthome.launcher.ha.HaDiscoveryParsing
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import kotlin.coroutines.resume

/**
 * Encontra servidores Home Assistant na rede local pelo anúncio zeroconf que o próprio HA faz
 * (`_home-assistant._tcp`). Só procura enquanto alguém coleta o Flow (a tela de conexão aberta).
 *
 * Limitações reais: redes com isolamento de clientes, VLANs separadas ou roteadores que
 * bloqueiam multicast escondem o anúncio — aí vale digitar o endereço.
 */
class HaDiscovery(context: Context) {

    private val nsd: NsdManager? = context.getSystemService(NsdManager::class.java)

    private sealed interface Change {
        data class Found(val info: NsdServiceInfo) : Change
        data class Lost(val serviceName: String) : Change
    }

    fun servers(): Flow<List<HaDiscoveredServer>> = callbackFlow {
        val manager = nsd
        if (manager == null) {
            send(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val changes = Channel<Change>(Channel.UNLIMITED)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "Busca na rede não iniciou (código $errorCode)")
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                changes.trySend(Change.Found(serviceInfo))
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                changes.trySend(Change.Lost(serviceInfo.serviceName))
            }
        }
        // Um consumidor só: resolve um serviço por vez (antes do Android 14 o sistema recusa
        // resoluções simultâneas) e mantém a lista sem precisar de trava.
        launch {
            val found = LinkedHashMap<String, HaDiscoveredServer>()
            for (change in changes) {
                when (change) {
                    is Change.Found -> {
                        val resolved = resolve(manager, change.info) ?: continue
                        val server = toServer(resolved) ?: continue
                        found[change.info.serviceName] = server
                    }
                    is Change.Lost -> if (found.remove(change.serviceName) == null) continue
                }
                send(found.values.distinctBy { it.uuid ?: it.baseUrl })
            }
        }
        send(emptyList())
        runCatching { manager.discoverServices(HaDiscoveryParsing.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { Log.w(TAG, "Busca na rede indisponível", it) }
        awaitClose {
            changes.close()
            runCatching { manager.stopServiceDiscovery(listener) }
        }
    }

    private suspend fun resolve(manager: NsdManager, info: NsdServiceInfo): NsdServiceInfo? {
        repeat(3) { attempt ->
            var busy = false
            val result = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    val callback = object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            busy = errorCode == NsdManager.FAILURE_ALREADY_ACTIVE
                            if (cont.isActive) cont.resume(null)
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            if (cont.isActive) cont.resume(serviceInfo)
                        }
                    }
                    // Substituído por registerServiceInfoCallback no Android 14, que não existe nas
                    // versões anteriores suportadas (minSdk 26).
                    @Suppress("DEPRECATION")
                    manager.resolveService(info, callback)
                }
            }
            if (result != null || !busy) return result
            delay(400L * (attempt + 1))
        }
        return null
    }

    private fun toServer(info: NsdServiceInfo): HaDiscoveredServer? {
        val txt = info.attributes.orEmpty().mapValues { (_, value) -> value?.toString(Charsets.UTF_8).orEmpty() }
        return HaDiscoveryParsing.server(txt, hostAddress(info), info.port, info.serviceName)
    }

    private fun hostAddress(info: NsdServiceInfo): String? {
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            info.hostAddresses
        } else {
            @Suppress("DEPRECATION")
            listOfNotNull(info.host)
        }
        // IPv4 primeiro: é o que o usuário reconhece e o que todo roteador encaminha.
        return (addresses.firstOrNull { it is Inet4Address } ?: addresses.firstOrNull())?.hostAddress
    }

    private companion object {
        const val TAG = "HaDiscovery"
        const val RESOLVE_TIMEOUT_MS = 6_000L
    }
}
