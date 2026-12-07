package br.smarthome.launcher.ha

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

object HaUrl {

    /**
     * Normaliza o que o usuário digitou: "192.168.0.10:8123" → "http://192.168.0.10:8123".
     * Remove barras finais e caminhos de painel colados por engano ("/lovelace/0").
     * Retorna null se não for um endereço utilizável.
     */
    fun normalize(input: String): String? {
        var text = input.trim()
        if (text.isEmpty()) return null
        if (!text.contains("://")) text = "http://$text"
        val url = text.toHttpUrlOrNull() ?: return null
        return url.newBuilder().encodedPath("/").query(null).fragment(null).build().toString().trimEnd('/')
    }

    fun websocket(baseUrl: String): String {
        val url = requireNotNull(baseUrl.toHttpUrlOrNull()) { "Endereço inválido: $baseUrl" }
        // O OkHttp aceita http(s) para WebSocket e faz o upgrade; o caminho é fixo no HA.
        return url.newBuilder().encodedPath("/api/websocket").build().toString()
    }

    fun resolve(baseUrl: String, path: String): HttpUrl? = baseUrl.toHttpUrlOrNull()?.resolve(path)

    fun isHttps(baseUrl: String): Boolean = baseUrl.startsWith("https://", ignoreCase = true)

    /** Endereço que parece ser de rede local (IP privado, .local, nome sem domínio). */
    fun looksLocal(baseUrl: String): Boolean {
        val host = baseUrl.toHttpUrlOrNull()?.host ?: return false
        if (host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa") || !host.contains('.')) return true
        val parts = host.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        return parts[0] == 10 ||
            (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31) ||
            (parts[0] == 100 && parts[1] in 64..127) || // CGNAT/Tailscale
            parts[0] == 127
    }
}

/** Traduz falhas de rede em mensagens que um usuário entende. */
object HaErrors {
    fun describe(error: Throwable?, httpCode: Int? = null): String {
        if (httpCode != null) {
            return when (httpCode) {
                401, 403 -> "Acesso negado pelo servidor"
                404 -> "Endereço respondeu, mas não é um Home Assistant (WebSocket não encontrado)"
                in 500..599 -> "O servidor respondeu com erro $httpCode"
                else -> "Resposta inesperada do servidor ($httpCode)"
            }
        }
        return when (error) {
            null -> "Conexão encerrada"
            is UnknownHostException -> "Endereço não encontrado (DNS)"
            is ConnectException -> "Servidor recusou a conexão ou está desligado"
            is NoRouteToHostException -> "Servidor inalcançável nesta rede"
            is SocketTimeoutException -> "Tempo esgotado ao conectar"
            is SSLHandshakeException -> "Certificado HTTPS inválido ou autoassinado"
            is SSLException -> "Falha na conexão segura (HTTPS)"
            is HaException -> error.message ?: "Falha no Home Assistant"
            else -> error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        }
    }
}
