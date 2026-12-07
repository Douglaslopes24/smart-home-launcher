package br.smarthome.launcher.ha

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient

data class HaProbeResult(
    val success: Boolean,
    val message: String,
    val haVersion: String? = null,
    val locationName: String? = null,
)

/** Testa endereço + token sem mexer na conexão principal ("Testar" na tela de configuração). */
object HaProbe {

    suspend fun probe(httpClient: OkHttpClient, baseUrl: String, token: String, timeoutMs: Long = 20_000): HaProbeResult {
        val url = HaUrl.normalize(baseUrl) ?: return HaProbeResult(false, "Endereço inválido")
        if (token.isBlank()) return HaProbeResult(false, "Informe o token de acesso")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val connection = HaConnection(httpClient, scope, backoff = { 60_000L })
        return try {
            connection.configure(HaClientConfig(listOf(url), token))
            val state = withTimeoutOrNull(timeoutMs) {
                connection.state.first { it is HaConnectionState.Connected || it is HaConnectionState.AuthFailed || it is HaConnectionState.Disconnected }
            }
            when (state) {
                is HaConnectionState.Connected -> {
                    val config = runCatching { connection.request("get_config") as? JsonObject }.getOrNull()
                    val name = config?.string("location_name")
                    val version = state.haVersion ?: config?.string("version")
                    HaProbeResult(
                        success = true,
                        message = buildString {
                            append("Conectado")
                            if (name != null) append(" a \"$name\"")
                            if (version != null) append(" · Home Assistant $version")
                        },
                        haVersion = version,
                        locationName = name,
                    )
                }
                is HaConnectionState.AuthFailed -> HaProbeResult(false, state.message)
                is HaConnectionState.Disconnected -> HaProbeResult(false, state.reason)
                else -> HaProbeResult(false, "Sem resposta do servidor")
            }
        } finally {
            connection.configure(null)
            scope.cancel()
        }
    }
}
