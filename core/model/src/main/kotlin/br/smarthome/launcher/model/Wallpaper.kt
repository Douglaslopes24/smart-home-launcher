package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

enum class WallpaperKind(val label: String) {
    /** Gradiente do tema (sem imagem). */
    THEME("Do tema"),
    /** Fundo desenhado pelo app ([Wallpaper.builtinId]). */
    BUILTIN("Do app"),
    /** Foto do usuário, copiada para o armazenamento privado do app. */
    IMAGE("Foto"),
}

/**
 * Um fundo de tela com seus ajustes. O enquadramento é um zoom e um ponto de foco: a imagem
 * cobre a tela inteira (como "center crop") centrada no foco — o mesmo ajuste serve para
 * retrato e paisagem.
 */
@Serializable
data class Wallpaper(
    val kind: WallpaperKind = WallpaperKind.THEME,
    val builtinId: String = "aurora",
    /** Nome do arquivo no armazenamento do app. Fica guardado mesmo ao trocar de tipo. */
    val imageFile: String? = null,
    /** 1 = cobre a tela exatamente; até 4×. */
    val zoom: Float = 1f,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.5f,
    /** 0..1 (até ~40 dp de raio). */
    val blur: Float = 0f,
    /** -1..1 */
    val brightness: Float = 0f,
    /** 0,5..1,5 */
    val contrast: Float = 1f,
    /** Sobreposição escura, 0..0,85. */
    val dim: Float = 0.2f,
) {
    fun withFraming(zoom: Float = this.zoom, focusX: Float = this.focusX, focusY: Float = this.focusY) =
        copy(zoom = zoom.coerceIn(1f, MAX_ZOOM), focusX = focusX.coerceIn(0f, 1f), focusY = focusY.coerceIn(0f, 1f))

    fun resetFraming() = copy(zoom = 1f, focusX = 0.5f, focusY = 0.5f)

    companion object {
        const val MAX_ZOOM = 4f
        const val MAX_DIM = 0.85f
    }
}

/** Fundo usado num intervalo do dia. Se o fim for antes do início, o intervalo vira a noite. */
@Serializable
data class TimedWallpaper(
    val id: String,
    /** Minutos desde a meia-noite. */
    val startMinute: Int,
    val endMinute: Int,
    val wallpaper: Wallpaper,
) {
    /** Início igual ao fim = o dia todo. */
    fun covers(minuteOfDay: Int): Boolean = when {
        startMinute == endMinute -> true
        startMinute < endMinute -> minuteOfDay in startMinute until endMinute
        else -> minuteOfDay >= startMinute || minuteOfDay < endMinute
    }

    val label: String get() = "${hhmm(startMinute)}–${hhmm(endMinute)}"

    companion object {
        fun hhmm(minute: Int): String {
            val m = Math.floorMod(minute, 24 * 60)
            return "%02d:%02d".format(m / 60, m % 60)
        }
    }
}

/** Fundos de um perfil: o principal e trocas por horário (o primeiro intervalo que vale ganha). */
@Serializable
data class WallpaperSettings(
    val main: Wallpaper = Wallpaper(),
    val schedule: List<TimedWallpaper> = emptyList(),
) {
    fun activeAt(minuteOfDay: Int): Wallpaper = schedule.firstOrNull { it.covers(minuteOfDay) }?.wallpaper ?: main

    /** Arquivos de imagem ainda usados (para apagar os que sobraram). */
    fun images(): Set<String> = (listOf(main) + schedule.map { it.wallpaper }).mapNotNullTo(HashSet()) { it.imageFile }

    fun updateSlot(id: String, transform: (TimedWallpaper) -> TimedWallpaper) =
        copy(schedule = schedule.map { if (it.id == id) transform(it) else it })

    fun removeSlot(id: String) = copy(schedule = schedule.filterNot { it.id == id })
}
