package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.security.KioskStatus
import br.smarthome.launcher.feature.settings.security.SecurityContent
import br.smarthome.launcher.model.SecuritySettings
import br.smarthome.launcher.model.ThemeSettings
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class SecurityScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 5600), showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private fun snapshot(settings: SecuritySettings, hasPin: Boolean, status: KioskStatus) {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Segurança", onBack = {}, subtitle = "PIN, modo bloqueado e quiosque") {
                    SecurityContent(settings, hasPin, status, onSetPin = {}, onRemovePin = {}, onLockedChange = {}, onChange = {}, onReleaseOwner = {})
                }
            }
        }
    }

    private val command = "adb shell dpm set-device-owner br.smarthome.launcher/br.smarthome.launcher.kiosk.KioskAdminReceiver"

    @Test
    fun bloqueadoSemDeviceOwner() = snapshot(
        SecuritySettings(locked = true, lockTask = true), hasPin = true, KioskStatus(deviceOwner = false, pinned = true, command),
    )

    @Test
    fun comDeviceOwner() = snapshot(
        SecuritySettings(locked = true, lockTask = true), hasPin = true, KioskStatus(deviceOwner = true, pinned = true, command),
    )

    @Test
    fun semPin() = snapshot(SecuritySettings(), hasPin = false, KioskStatus(deviceOwner = false, pinned = false, command))
}
