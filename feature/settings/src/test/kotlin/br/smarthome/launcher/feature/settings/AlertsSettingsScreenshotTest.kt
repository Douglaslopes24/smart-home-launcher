package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.alerts.AlertPermissions
import br.smarthome.launcher.feature.settings.alerts.AlertsContent
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertOutcome
import br.smarthome.launcher.model.AlertPriority
import br.smarthome.launcher.model.AlertRecord
import br.smarthome.launcher.model.AlertSettings
import br.smarthome.launcher.model.ThemeSettings
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.TimeZone

class AlertsSettingsScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 7600), showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))
    }

    private val at = ZonedDateTime.of(2026, 12, 7, 21, 42, 0, 0, ZoneId.of("America/Sao_Paulo")).toInstant().toEpochMilli()

    private val history = listOf(
        AlertRecord(Alert("a", "Porta aberta", "Porta da frente", priority = AlertPriority.HIGH, receivedAt = at), AlertOutcome.ACTION, "Trancar", at + 30_000),
        AlertRecord(Alert("b", "Movimento detectado", "Quintal", receivedAt = at - 600_000), AlertOutcome.EXPIRED, null, at - 580_000),
        AlertRecord(Alert("c", "Alerta de teste", "É assim que os alertas aparecem.", receivedAt = at - 3_600_000, test = true), AlertOutcome.DISMISSED, null, at),
    )

    @Test
    fun secaoDeAlertas() {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Alertas", onBack = {}, subtitle = "Avisos do Home Assistant na tela") {
                    AlertsContent(
                        settings = AlertSettings(deviceName = "Painel da Sala", backgroundDelivery = true),
                        defaultDeviceName = "Pixel Tablet",
                        history = history,
                        permissions = AlertPermissions(notifications = true, fullScreen = false, batteryUnrestricted = false),
                        onChange = {}, onRequestNotifications = {}, onRequestFullScreen = {}, onOpenBattery = {}, onShowTest = {}, onClearHistory = {},
                    )
                }
            }
        }
    }
}
