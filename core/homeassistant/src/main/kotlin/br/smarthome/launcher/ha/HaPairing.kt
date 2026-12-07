package br.smarthome.launcher.ha

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** O que a integração devolve ao parear: um token só desta central e os endereços do servidor. */
data class HaPairingGrant(
    val token: String,
    val internalUrl: String?,
    val externalUrl: String?,
    val locationName: String?,
    val haVersion: String?,
    val integrationVersion: String?,
)

enum class HaPairingFailure {
    INVALID_ADDRESS,
    UNREACHABLE,

    /** A integração não está instalada (ou não foi adicionada) neste Home Assistant. */
    NOT_INSTALLED,
    INVALID_CODE,
    EXPIRED_CODE,
    LOCKED_CODE,
    TOO_MANY_ATTEMPTS,

    /** O Home Assistant ainda não terminou a configuração inicial. */
    NOT_ONBOARDED,

    /** Um administrador desativou o usuário Smart Home Launcher. */
    USER_DISABLED,
    UNEXPECTED,
}

sealed interface HaPairingResult {
    /** [baseUrl] é o endereço que respondeu: comprovadamente alcançável desta central. */
    data class Paired(val baseUrl: String, val grant: HaPairingGrant) : HaPairingResult

    data class Failed(val failure: HaPairingFailure, val message: String) : HaPairingResult
}

/**
 * Pareamento pela integração Smart Home Launcher (instalada pelo HACS): o usuário gera um
 * código no Home Assistant, digita na central e recebe de volta um token exclusivo dela.
 * Nada de copiar e colar token de longa duração.
 */
object HaPairing {

    const val PATH = "/api/smart_home_launcher/pair"
    const val MIN_INTEGRATION_VERSION = "0.2.0"
    private const val CODE_LENGTH = 8
    private val json = Json { ignoreUnknownKeys = true }

    /** "abcd-efgh", "ABCD EFGH" → "ABCDEFGH"; null se não tiver 8 letras/números. */
    fun normalizeCode(input: String): String? =
        input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.takeIf { it.length == CODE_LENGTH }

    suspend fun pair(
        httpClient: OkHttpClient,
        baseUrl: String,
        code: String,
        name: String,
        deviceId: String,
        appVersion: String,
    ): HaPairingResult {
        val url = HaUrl.normalize(baseUrl)
            ?: return HaPairingResult.Failed(HaPairingFailure.INVALID_ADDRESS, "Endereço inválido")
        val typed = normalizeCode(code)
            ?: return HaPairingResult.Failed(HaPairingFailure.INVALID_CODE, "O código tem 8 letras e números (ex.: ABCD-EFGH)")
        val endpoint = HaUrl.resolve(url, PATH)
            ?: return HaPairingResult.Failed(HaPairingFailure.INVALID_ADDRESS, "Endereço inválido")
        val body = buildJsonObject {
            put("code", typed)
            put("name", name.trim().ifBlank { "Central" })
            put("device_id", deviceId)
            put("app_version", appVersion)
        }.toString().toRequestBody("application/json".toMediaType())
        val client = httpClient.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        return withContext(Dispatchers.IO) {
            try {
                client.newCall(Request.Builder().url(endpoint).post(body).build()).execute().use { response ->
                    interpret(url, response.code, response.body?.string().orEmpty())
                }
            } catch (e: IOException) {
                HaPairingResult.Failed(HaPairingFailure.UNREACHABLE, HaErrors.describe(e))
            }
        }
    }

    /** Traduz a resposta do endpoint (separado para testar cada caso sem rede). */
    fun interpret(baseUrl: String, status: Int, body: String): HaPairingResult {
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        val serverMessage = obj?.string("message")?.takeIf { it.isNotBlank() }
        val reason = obj?.string("reason")
        fun failed(failure: HaPairingFailure, fallback: String) = HaPairingResult.Failed(failure, serverMessage ?: fallback)
        return when (status) {
            200 -> {
                val token = obj?.string("token")?.takeIf { it.isNotBlank() }
                    ?: return HaPairingResult.Failed(HaPairingFailure.UNEXPECTED, "A integração respondeu sem token")
                HaPairingResult.Paired(
                    baseUrl = baseUrl,
                    grant = HaPairingGrant(
                        token = token,
                        internalUrl = obj.string("internal_url")?.let(HaUrl::normalize),
                        externalUrl = obj.string("external_url")?.let(HaUrl::normalize),
                        locationName = obj.string("location_name"),
                        haVersion = obj.string("ha_version"),
                        integrationVersion = obj.string("integration_version"),
                    ),
                )
            }
            404 -> HaPairingResult.Failed(
                HaPairingFailure.NOT_INSTALLED,
                "Integração Smart Home Launcher não encontrada neste Home Assistant. Instale pelo HACS " +
                    "(versão $MIN_INTEGRATION_VERSION ou mais nova), reinicie e adicione em Dispositivos e serviços.",
            )
            403 -> when (reason) {
                "expired" -> failed(HaPairingFailure.EXPIRED_CODE, "Código expirado: gere outro no Home Assistant")
                "locked" -> failed(HaPairingFailure.LOCKED_CODE, "Código cancelado após tentativas erradas: gere outro")
                else -> failed(HaPairingFailure.INVALID_CODE, "Código incorreto ou sem pareamento em andamento")
            }
            429 -> failed(HaPairingFailure.TOO_MANY_ATTEMPTS, "Tentativas demais; aguarde alguns minutos")
            409 -> when (reason) {
                "user_disabled" -> failed(HaPairingFailure.USER_DISABLED, "O usuário Smart Home Launcher está desativado no Home Assistant")
                else -> failed(HaPairingFailure.NOT_ONBOARDED, "Conclua a configuração inicial do Home Assistant")
            }
            else -> failed(HaPairingFailure.UNEXPECTED, HaErrors.describe(null, status))
        }
    }

    /**
     * Endereços a salvar depois do pareamento: (local, remoto).
     * O endereço que respondeu é sempre mantido; o outro vem do que o próprio HA tem configurado.
     */
    fun addresses(paired: HaPairingResult.Paired): Pair<String?, String?> {
        val reached = paired.baseUrl
        val grant = paired.grant
        return if (HaUrl.looksLocal(reached)) {
            reached to grant.externalUrl?.takeIf { it != reached }
        } else {
            grant.internalUrl?.takeIf { it != reached && HaUrl.looksLocal(it) } to reached
        }
    }
}

/**
 * Anúncio do Home Assistant na rede (zeroconf `_home-assistant._tcp`). O HA publica nas
 * propriedades TXT: `location_name`, `uuid`, `version`, `internal_url`, `base_url`, `external_url`.
 */
data class HaDiscoveredServer(
    val uuid: String?,
    val name: String,
    val baseUrl: String,
    val version: String?,
)

object HaDiscoveryParsing {

    const val SERVICE_TYPE = "_home-assistant._tcp."

    /**
     * Endereço para conectar: o IP resolvido (não depende de DNS .local, que nem todo Android
     * resolve), mantendo HTTPS quando o próprio HA anuncia que usa.
     */
    fun server(txt: Map<String, String>, hostAddress: String?, port: Int, serviceName: String): HaDiscoveredServer? {
        val announced = (txt["internal_url"] ?: txt["base_url"])?.let(HaUrl::normalize)
        val baseUrl = when {
            announced != null && HaUrl.isHttps(announced) -> announced
            hostAddress != null && port > 0 -> {
                val host = if (hostAddress.contains(':')) "[${hostAddress.substringBefore('%')}]" else hostAddress
                HaUrl.normalize("http://$host:$port")
            }
            else -> announced
        } ?: return null
        return HaDiscoveredServer(
            uuid = txt["uuid"]?.takeIf { it.isNotBlank() },
            name = txt["location_name"]?.takeIf { it.isNotBlank() } ?: serviceName,
            baseUrl = baseUrl,
            version = txt["version"]?.takeIf { it.isNotBlank() },
        )
    }
}
