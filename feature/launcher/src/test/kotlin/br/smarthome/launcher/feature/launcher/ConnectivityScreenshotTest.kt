package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.data.NetworkStatus
import br.smarthome.launcher.data.Transport
import br.smarthome.launcher.feature.launcher.widgets.LocalWidgetEnvironment
import br.smarthome.launcher.feature.launcher.widgets.WidgetBody
import br.smarthome.launcher.feature.launcher.widgets.WidgetContainer
import br.smarthome.launcher.ha.HaConnectionState
import br.smarthome.launcher.model.ConnectivitySpec
import br.smarthome.launcher.model.WidgetStyle
import org.junit.Rule
import org.junit.Test

class ConnectivityScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Test
    fun estadosDeConexao() {
        val cases = listOf(
            NetworkStatus(Transport.WIFI, internet = true, signalLevel = 3) to HaConnectionState.Connected("http://192.168.0.10:8123", "2026.12.0"),
            NetworkStatus(Transport.ETHERNET, internet = true) to HaConnectionState.Connecting("https://casa.duckdns.org", 1),
            NetworkStatus(Transport.CELLULAR, internet = false) to HaConnectionState.Disconnected("Servidor recusou a conexão", null),
            NetworkStatus(Transport.NONE) to HaConnectionState.AuthFailed("Token recusado pelo Home Assistant"),
            NetworkStatus(Transport.WIFI, internet = true) to HaConnectionState.NotConfigured,
        )
        paparazzi.snapshot {
            ScreenshotFrame {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    cases.forEach { (net, ha) ->
                        CompositionLocalProvider(LocalWidgetEnvironment provides TestEnvironment(net, ha)) {
                            WidgetContainer(WidgetStyle(), Modifier.fillMaxWidth().height(116.dp)) { WidgetBody(ConnectivitySpec()) }
                        }
                    }
                }
            }
        }
    }
}
