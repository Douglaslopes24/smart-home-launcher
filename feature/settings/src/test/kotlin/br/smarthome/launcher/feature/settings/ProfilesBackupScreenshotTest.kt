package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.profiles.BackupContent
import br.smarthome.launcher.feature.settings.profiles.ProfilesContent
import br.smarthome.launcher.model.BackupSummary
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.ThemeSettings
import br.smarthome.launcher.model.duplicateProfile
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.TimeZone

class ProfilesBackupScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))
    }

    @Test
    fun perfis() {
        var n = 0
        val base = DefaultLayouts.document()
        val doc = base.duplicateProfile(base.activeProfile.id, "Noite") { "p${n++}" }
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Perfis", onBack = {}, subtitle = "Cada perfil tem suas páginas, tema e fundos") {
                    ProfilesContent(doc, onActivate = {}, onNew = {}, onDuplicate = {}, onRename = {}, onMove = { _, _ -> }, onDelete = {})
                }
            }
        }
    }

    @Test
    fun restaurarBackup() {
        val at = ZonedDateTime.of(2026, 12, 7, 21, 42, 0, 0, ZoneId.of("America/Sao_Paulo")).toInstant().toEpochMilli()
        val summary = BackupSummary(profiles = 2, pages = 3, widgets = 14, wallpapers = 1, homeAssistantUrl = "http://192.168.0.10:8123", createdAt = at, appVersion = "0.1.0")
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Backup", onBack = {}, subtitle = "Guardar ou restaurar a configuração da central") {
                    BackupContent(
                        busy = false, message = null, error = null, preview = summary,
                        onExport = {}, onImport = {}, onConfirmRestore = {}, onCancelRestore = {},
                    )
                }
            }
        }
    }
}
