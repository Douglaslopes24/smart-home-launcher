package br.smarthome.launcher.data

import br.smarthome.launcher.ha.HaConnectionState
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class StatusLevel { OK, WORKING, WARNING, ERROR, NEUTRAL }

data class HaStatusInfo(val level: StatusLevel, val title: String, val detail: String)

/** Texto único para o estado da conexão — o mesmo no widget, no painel e nas configurações. */
fun HaConnectionState.describe(nowMillis: Long = System.currentTimeMillis()): HaStatusInfo = when (this) {
    HaConnectionState.NotConfigured -> HaStatusInfo(StatusLevel.NEUTRAL, "Home Assistant", "Não configurado")
    is HaConnectionState.Connecting -> HaStatusInfo(
        StatusLevel.WORKING, "Conectando…",
        url.toHttpUrlOrNull()?.host ?: url,
    )
    is HaConnectionState.Connected -> HaStatusInfo(
        StatusLevel.OK, "Conectado",
        listOfNotNull(url.toHttpUrlOrNull()?.host, haVersion?.let { "HA $it" }).joinToString(" · "),
    )
    is HaConnectionState.Disconnected -> {
        val seconds = retryAtMillis?.let { ((it - nowMillis) / 1000).coerceAtLeast(0) }
        HaStatusInfo(
            if (seconds != null && seconds <= 5) StatusLevel.WARNING else StatusLevel.ERROR,
            "Desconectado",
            if (seconds != null && seconds > 0) "$reason · nova tentativa em ${seconds}s" else reason,
        )
    }
    is HaConnectionState.AuthFailed -> HaStatusInfo(StatusLevel.ERROR, "Acesso negado", message)
}
