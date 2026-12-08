package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.Bitmap
import br.smarthome.launcher.data.AppEntry
import br.smarthome.launcher.data.CameraFrame
import br.smarthome.launcher.data.CameraWebRtc
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.Forecast
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/**
 * Tudo o que um widget pode ler ou acionar fora de si. Os widgets não conhecem repositórios
 * nem ViewModels — só este contrato —, o que os mantém reutilizáveis na tela inicial,
 * no editor e na pré-visualização.
 */
@Stable
interface WidgetEnvironment {
    val network: StateFlow<NetworkStatus>
    val haState: StateFlow<HaConnectionState>

    /** Estado de uma entidade; emite só quando ela muda (não a cada mudança da casa toda). */
    fun entity(entityId: String): Flow<EntityState?>

    /** Todas as entidades conhecidas (para escolher entidades no editor). */
    val entities: StateFlow<Map<String, EntityState>>

    /** Entidades marcadas na tela de descoberta; aparecem primeiro nas listas. */
    val selectedEntities: StateFlow<Set<String>>

    fun reconnectHomeAssistant()
    fun openHomeAssistantSettings()

    /** Aciona um serviço do Home Assistant. Falhas são mostradas ao usuário pela tela. */
    fun callService(domain: String, service: String, entityId: String, data: JsonObject = JsonObject(emptyMap()))

    /** Previsão do tempo; [type] = "daily", "hourly" ou "twice_daily". */
    fun forecast(entityId: String, type: String): Flow<List<Forecast>>

    /** Abre os controles completos de uma entidade (brilho e cor, modos do ar, teclado do alarme…). */
    fun openControls(entityId: String)

    /** Câmera ao vivo (MJPEG pelo HA), enquanto observada. */
    fun cameraFrames(entityId: String, maxSide: Int): Flow<CameraFrame>

    /** Câmera em tempo real (WebRTC); null onde não há conexão de verdade (prévias, testes). */
    val cameraWebRtc: CameraWebRtc? get() = null

    /** Imagem atual de uma câmera. */
    suspend fun cameraSnapshot(entityId: String): ImageBitmap?

    /** Abre a câmera em tela cheia. */
    fun openCamera(entityId: String)

    /** Imagem do Home Assistant (capa de mídia, fotos /local…); null se não der para baixar. */
    suspend fun haImage(pathOrUrl: String): ImageBitmap?

    /** Apps instalados (para o widget Apps e o seletor do editor). */
    val installedApps: StateFlow<List<AppEntry>> get() = NoApps

    /** Ícone de um app; null onde não há apps de verdade (prévias). */
    fun appIcon(app: AppEntry, sizePx: Int): Bitmap? = null

    /** Abre um app (pedindo o PIN no modo bloqueado, se configurado). */
    fun launchApp(app: AppEntry) = Unit
}

private val NoApps: StateFlow<List<AppEntry>> = MutableStateFlow(emptyList())

val LocalWidgetEnvironment = staticCompositionLocalOf<WidgetEnvironment> { error("WidgetEnvironment ausente") }
