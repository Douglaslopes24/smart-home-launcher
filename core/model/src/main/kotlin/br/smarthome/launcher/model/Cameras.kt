package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

/** Mosaico de monitoramento: câmeras escolhidas, em ordem, numa grade. */
@Serializable
data class CameraLayout(
    val id: String,
    val name: String,
    val cameras: List<String> = emptyList(),
    /** 0 = automático (conforme a quantidade e a orientação). */
    val columns: Int = 0,
) {
    fun toggle(entityId: String) = copy(cameras = if (entityId in cameras) cameras - entityId else cameras + entityId)

    fun move(entityId: String, delta: Int): CameraLayout {
        val from = cameras.indexOf(entityId)
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, cameras.lastIndex)
        if (to == from) return this
        return copy(cameras = cameras.toMutableList().apply { add(to, removeAt(from)) })
    }
}

@Serializable
data class CameraSettings(val layouts: List<CameraLayout> = emptyList()) {
    fun upsert(layout: CameraLayout) =
        copy(layouts = if (layouts.any { it.id == layout.id }) layouts.map { if (it.id == layout.id) layout else it } else layouts + layout)

    fun remove(id: String) = copy(layouts = layouts.filterNot { it.id == id })
}

object CameraGrid {
    /** Colunas para [count] câmeras: o mosaico fica o mais "quadrado" possível na tela. */
    fun columns(count: Int, wide: Boolean, requested: Int = 0): Int {
        if (requested > 0) return requested.coerceIn(1, 4)
        return when {
            count <= 1 -> 1
            count == 2 -> if (wide) 2 else 1
            count <= 4 -> 2
            count <= 6 -> if (wide) 3 else 2
            count <= 9 -> 3
            else -> 4
        }
    }
}
