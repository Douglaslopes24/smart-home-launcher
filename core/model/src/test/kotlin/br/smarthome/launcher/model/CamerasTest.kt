package br.smarthome.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CamerasTest {

    @Test
    fun mosaico() {
        var l = CameraLayout("a", "Entrada")
        l = l.toggle("camera.portao").toggle("camera.garagem").toggle("camera.quintal")
        assertEquals(listOf("camera.portao", "camera.garagem", "camera.quintal"), l.cameras)
        assertEquals(listOf("camera.portao", "camera.quintal"), l.toggle("camera.garagem").cameras)
        assertEquals(listOf("camera.quintal", "camera.portao", "camera.garagem"), l.move("camera.quintal", -5).cameras)
        val s = CameraSettings().upsert(l).upsert(l.copy(name = "Frente"))
        assertEquals(listOf("Frente"), s.layouts.map { it.name })
        assertEquals(emptyList<CameraLayout>(), s.remove("a").layouts)
    }

    @Test
    fun colunas() {
        assertEquals(1, CameraGrid.columns(1, wide = true))
        assertEquals(2, CameraGrid.columns(2, wide = true))
        assertEquals(1, CameraGrid.columns(2, wide = false))
        assertEquals(2, CameraGrid.columns(4, wide = false))
        assertEquals(3, CameraGrid.columns(6, wide = true))
        assertEquals(3, CameraGrid.columns(9, wide = false))
        assertEquals("escolha do usuário vale", 4, CameraGrid.columns(2, wide = false, requested = 4))
    }

    @Test
    fun widgetDeCamera() {
        assertEquals(WidgetKind.CAMERA, WidgetCatalog.kindForDomain("camera"))
        assertEquals(CameraSpec("camera.x"), WidgetCatalog.defaultSpec(WidgetKind.CAMERA, "camera.x"))
        val s = AppSettings(cameras = CameraSettings(listOf(CameraLayout("a", "A", listOf("camera.x"), 2))))
        assertEquals(s, ModelJson.decodeFromString(AppSettings.serializer(), ModelJson.encodeToString(AppSettings.serializer(), s)))
    }
}
