package br.smarthome.launcher.feature.launcher

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import br.smarthome.launcher.feature.launcher.editor.EditableCanvas
import br.smarthome.launcher.feature.launcher.editor.EditorActions
import br.smarthome.launcher.feature.launcher.editor.EditorChrome
import br.smarthome.launcher.feature.launcher.editor.EditorChromeState
import br.smarthome.launcher.feature.launcher.editor.EditorHistory
import br.smarthome.launcher.feature.launcher.editor.EditorMessage
import br.smarthome.launcher.feature.launcher.editor.EditorPanel
import br.smarthome.launcher.feature.launcher.widgets.WidgetEnvironment
import br.smarthome.launcher.ha.EntityState
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.addWidget
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle
import com.android.resources.ScreenOrientation as DeviceOrientation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class EditorScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = false, maxPercentDifference = 0.1)

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    private val home: Page = DefaultLayouts.document().activeProfile.pages.first()
    private val second = DefaultLayouts.emptyPage("Sala")

    private object NoActions : EditorActions {
        override fun done() {}
        override fun undo() {}
        override fun redo() {}
        override fun setPreview(enabled: Boolean) {}
        override fun goToPage(index: Int) {}
        override fun openPanel(panel: EditorPanel) {}
        override fun closePanel() {}
        override fun deselect() {}
        override fun duplicate() {}
        override fun toggleHidden() {}
        override fun bringToFront() {}
        override fun sendToBack() {}
        override fun delete() {}
        override fun addWidget(kind: WidgetKind, entityId: String?) {}
        override fun updateSpec(spec: WidgetSpec, key: String) {}
        override fun updateStyle(style: WidgetStyle, key: String) {}
        override fun resetStyle() {}
        override fun addPage() {}
        override fun renamePage(pageId: String, name: String) {}
        override fun movePage(pageId: String, delta: Int) {}
        override fun removePage(pageId: String) {}
        override fun copyFrames(pageId: String, from: ScreenOrientation) {}
        override fun updatePrefs(prefs: EditorPrefs) {}
        override fun messageUndo() {}
    }

    @Composable
    private fun Editor(
        page: Page,
        selectedIndex: Int?,
        panel: EditorPanel = EditorPanel.NONE,
        orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
        prefs: EditorPrefs = EditorPrefs(),
        message: EditorMessage? = null,
        env: WidgetEnvironment = TestEnvironment(),
    ) {
        val selected = selectedIndex?.let { page.widgets[it] }
        ScreenshotFrame(env = env) {
            EditableCanvas(page, selected?.id, prefs, onSelect = {}, onCommitFrame = { _, _, _ -> }, onOpenConfig = {})
            EditorChrome(
                EditorChromeState(
                    pages = listOf(page, second), pageIndex = 0, orientation = orientation, selected = selected,
                    history = EditorHistory(canUndo = true, canRedo = false), prefs = prefs, panel = panel,
                    preview = false, message = message,
                ),
                NoActions,
            )
        }
    }

    @Test
    fun edicaoSemSelecaoComGrade() {
        paparazzi.snapshot { Editor(home, selectedIndex = null, prefs = EditorPrefs(gridEnabled = true)) }
    }

    @Test
    fun widgetSelecionadoComAviso() {
        val page = home.copy(widgets = home.widgets.mapIndexed { i, w -> if (i == 1) w.copy(hidden = true) else w })
        paparazzi.snapshot { Editor(page, selectedIndex = 2, message = EditorMessage("Widget excluído", undoable = true)) }
    }

    @Test
    fun painelDeConfiguracaoDoRelogio() {
        paparazzi.snapshot { Editor(home, selectedIndex = 0, panel = EditorPanel.CONFIGURE) }
    }

    @Test
    fun painelDeConfiguracaoDaLuz() {
        val light = WidgetCatalog.create(WidgetKind.LIGHT, "luz", home, entityId = "light.sala")
        val page = home.addWidget(light)
        val attributes = """{"friendly_name":"Luz da sala","brightness":180,"supported_color_modes":["brightness"]}"""
        val env = TestEnvironment(
            entityMap = mapOf("light.sala" to EntityState("light.sala", "on", Json.parseToJsonElement(attributes).jsonObject, 0.0, 0.0)),
        )
        paparazzi.snapshot { Editor(page, selectedIndex = page.widgets.lastIndex, panel = EditorPanel.CONFIGURE, env = env) }
    }

    @Test
    fun painelAdicionarWidget() {
        paparazzi.snapshot { Editor(home, selectedIndex = null, panel = EditorPanel.ADD_WIDGET) }
    }

    @Test
    fun tabletPaisagemComPaginas() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = DeviceOrientation.LANDSCAPE))
        paparazzi.snapshot {
            Editor(home, selectedIndex = null, panel = EditorPanel.PAGES, orientation = ScreenOrientation.LANDSCAPE)
        }
    }

    @Test
    fun tabletPaisagemConfigurandoConexao() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_C.copy(orientation = DeviceOrientation.LANDSCAPE))
        paparazzi.snapshot {
            Editor(home, selectedIndex = 2, panel = EditorPanel.CONFIGURE, orientation = ScreenOrientation.LANDSCAPE)
        }
    }
}
