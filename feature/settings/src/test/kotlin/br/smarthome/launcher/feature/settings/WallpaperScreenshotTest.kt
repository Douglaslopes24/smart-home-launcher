package br.smarthome.launcher.feature.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.feature.settings.wallpaper.WallpaperEditor
import br.smarthome.launcher.model.ThemeSettings
import br.smarthome.launcher.model.TimedWallpaper
import br.smarthome.launcher.model.Wallpaper
import br.smarthome.launcher.model.WallpaperKind
import br.smarthome.launcher.model.WallpaperSettings
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class WallpaperScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        // Alto o bastante para a tela inteira caber na captura (a prévia usa a proporção de um celular).
        deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 6200),
        showSystemUi = false,
        maxPercentDifference = 0.1,
    )

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private val settings = WallpaperSettings(
        main = Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "aurora", blur = 0.2f, dim = 0.15f),
        schedule = listOf(
            TimedWallpaper("noite", 19 * 60, 6 * 60, Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "brasa", dim = 0.4f)),
        ),
    )

    private fun snapshot(target: String?, settings: WallpaperSettings) {
        paparazzi.snapshot {
            LauncherTheme(ThemeSettings()) {
                ScreenScaffold(title = "Papel de parede", onBack = {}, subtitle = "Do perfil atual") {
                    WallpaperEditor(
                        settings = settings, target = target, image = null, hasCamera = true, importing = false, error = null,
                        previewAspect = 1080f / 2400f, onSelectTarget = {}, onChange = {}, onPickPhoto = {}, onTakePhoto = {},
                    )
                }
            }
        }
    }

    @Test
    fun centralDeFundos() = snapshot(target = null, settings)

    @Test
    fun editandoFundoDaNoite() = snapshot(target = "noite", settings)

    @Test
    fun fundoDoTema() = snapshot(target = null, WallpaperSettings())
}
