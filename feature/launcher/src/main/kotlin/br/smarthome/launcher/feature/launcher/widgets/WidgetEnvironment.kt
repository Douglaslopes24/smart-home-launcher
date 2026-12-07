package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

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

    fun reconnectHomeAssistant()
    fun openHomeAssistantSettings()
}

val LocalWidgetEnvironment = staticCompositionLocalOf<WidgetEnvironment> { error("WidgetEnvironment ausente") }
