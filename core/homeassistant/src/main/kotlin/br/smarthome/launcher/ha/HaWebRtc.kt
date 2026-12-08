package br.smarthome.launcher.ha

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Mensagens que o Home Assistant manda durante a negociação WebRTC de uma câmera. */
sealed interface WebRtcSignal {
    data class Session(val sessionId: String) : WebRtcSignal
    data class Answer(val sdp: String) : WebRtcSignal

    /** [json] no formato RTCIceCandidateInit (`candidate`, `sdpMid`, `sdpMLineIndex`), pronto para o navegador. */
    data class Candidate(val json: JsonObject) : WebRtcSignal
    data class Error(val code: String, val message: String) : WebRtcSignal
}

/**
 * Sinalização WebRTC das câmeras (Home Assistant 2024.11+, com go2rtc embutido ou integrações
 * com WebRTC nativo): vídeo direto da câmera para a central, com atraso de fração de segundo.
 *
 * Fluxo: `camera/webrtc/get_client_config` (servidores ICE) → oferta SDP do cliente em
 * `camera/webrtc/offer` (assinatura que devolve sessão, resposta e candidatos) → candidatos
 * locais em `camera/webrtc/candidate` → `unsubscribe_events` encerra a sessão.
 */
object HaWebRtc {

    const val CAPABILITIES = "camera/capabilities"
    const val CLIENT_CONFIG = "camera/webrtc/get_client_config"
    const val OFFER = "camera/webrtc/offer"
    const val CANDIDATE = "camera/webrtc/candidate"

    fun capabilitiesRequest(entityId: String) = buildJsonObject {
        put("type", CAPABILITIES)
        put("entity_id", entityId)
    }

    /** A câmera anuncia WebRTC em `frontend_stream_types`. */
    fun supportsWebRtc(capabilities: JsonElement?): Boolean =
        (capabilities as? JsonObject)?.stringList("frontend_stream_types")?.contains("web_rtc") == true

    fun clientConfigRequest(entityId: String) = buildJsonObject {
        put("type", CLIENT_CONFIG)
        put("entity_id", entityId)
    }

    fun offerRequest(entityId: String, sdp: String) = buildJsonObject {
        put("type", OFFER)
        put("entity_id", entityId)
        put("offer", sdp)
    }

    /**
     * Candidato local para o HA. Só os campos que ele valida (`candidate`, `sdpMid`,
     * `sdpMLineIndex`); `usernameFragment` do navegador não é aceito com esse nome.
     */
    fun candidateRequest(entityId: String, sessionId: String, candidate: JsonObject): JsonObject? {
        val text = candidate.string("candidate") ?: return null
        return buildJsonObject {
            put("type", CANDIDATE)
            put("entity_id", entityId)
            put("session_id", sessionId)
            put(
                "candidate",
                buildJsonObject {
                    put("candidate", text)
                    candidate.string("sdpMid")?.let { put("sdpMid", it) }
                    candidate.int("sdpMLineIndex")?.let { put("sdpMLineIndex", it) }
                },
            )
        }
    }

    /** Configuração para `new RTCPeerConnection(...)`; vazia se o HA não mandou nada útil. */
    fun peerConfiguration(clientConfig: JsonElement?): JsonObject =
        (clientConfig as? JsonObject)?.obj("configuration") ?: JsonObject(emptyMap())

    /** Canal de dados que o provedor exige (alguns pedem um para manter a sessão). */
    fun dataChannel(clientConfig: JsonElement?): String? = (clientConfig as? JsonObject)?.string("dataChannel")

    fun parse(event: JsonObject): WebRtcSignal? = when (event.string("type")) {
        "session" -> event.string("session_id")?.let { WebRtcSignal.Session(it) }
        "answer" -> event.string("answer")?.let { WebRtcSignal.Answer(it) }
        "candidate" -> when (val c = event["candidate"]) {
            is JsonObject -> WebRtcSignal.Candidate(c)
            // Formato antigo de alguns provedores: só o texto do candidato.
            is JsonPrimitive -> if (c is JsonNull) null else WebRtcSignal.Candidate(buildJsonObject { put("candidate", c.content); put("sdpMLineIndex", 0) })
            else -> null
        }
        "error" -> WebRtcSignal.Error(event.string("code") ?: "webrtc_error", event.string("message") ?: "Falha no WebRTC")
        else -> null
    }
}
