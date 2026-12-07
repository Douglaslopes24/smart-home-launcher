package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.launcherBackground
import br.smarthome.launcher.feature.launcher.widgets.LocalTimeSource
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.TimeSource
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.model.ThemeSettings
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.ha.HaConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.StateFlow
import java.time.ZoneId
import java.time.ZonedDateTime

/** 7/12/2026, 21:42:30 em Brasília — fixo para as capturas não mudarem a cada execução. */
val FixedTime = TimeSource { ZonedDateTime.of(2026, 12, 7, 21, 42, 30, 0, ZoneId.of("America/Sao_Paulo")) }

/** Ambiente fixo para capturas de tela determinísticas (só usado em testes). */
open class TestEnvironment(
    network: NetworkStatus = NetworkStatus(Transport.WIFI, internet = true, signalLevel = 4),
    haState: HaConnectionState = HaConnectionState.Connected("http://192.168.0.10:8123", "2026.12.0"),
    private val entities: Map<String, EntityState> = emptyMap(),
) : WidgetEnvironment {
    override val network: StateFlow<NetworkStatus> = MutableStateFlow(network)
    override val haState: StateFlow<HaConnectionState> = MutableStateFlow(haState)
    override fun entity(entityId: String): Flow<EntityState?> = flowOf(entities[entityId])
    override fun reconnectHomeAssistant() {}
    override fun openHomeAssistantSettings() {}
}

@Composable
fun ScreenshotFrame(
    theme: ThemeSettings = ThemeSettings(),
    env: WidgetEnvironment = TestEnvironment(),
    content: @Composable () -> Unit,
) {
    LauncherTheme(theme) {
        CompositionLocalProvider(LocalWidgetEnvironment provides env, LocalTimeSource provides FixedTime) {
            Box(Modifier.fillMaxSize().launcherBackground(LauncherTheme.colors)) { content() }
        }
    }
}
