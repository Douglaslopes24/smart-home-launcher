package br.smarthome.launcher.feature.launcher

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.designsystem.WallpaperBackground
import br.smarthome.launcher.feature.launcher.widgets.PageCanvas
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.Wallpaper
import br.smarthome.launcher.model.WallpaperKind
import com.android.resources.ScreenOrientation
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Tela inicial sobre os fundos do app: o vidro dos cartões mostra o fundo desfocado atrás deles. */
class WallpaperHomeScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private val page = DefaultLayouts.document().activeProfile.pages.first()

    @Test
    fun auroraComVidro() {
        paparazzi.snapshot {
            ScreenshotFrame {
                WallpaperBackground(Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "aurora", dim = 0.1f), null, Modifier.fillMaxSize()) {
                    PageCanvas(page)
                }
            }
        }
    }

    @Test
    fun porDoSolDesfocadoTabletPaisagem() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = ScreenOrientation.LANDSCAPE))
        val wallpaper = Wallpaper(kind = WallpaperKind.BUILTIN, builtinId = "por_do_sol", zoom = 1.6f, focusX = 0.3f, focusY = 0.8f, blur = 0.5f, brightness = -0.2f, contrast = 1.2f, dim = 0.3f)
        paparazzi.snapshot {
            ScreenshotFrame {
                WallpaperBackground(wallpaper, null, Modifier.fillMaxSize()) { PageCanvas(page) }
            }
        }
    }
}
