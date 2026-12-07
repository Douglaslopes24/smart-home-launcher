package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

enum class ThemeMode(val label: String) {
    DARK("Escuro grafite"),
    AMOLED("Preto absoluto"),
    LIGHT("Claro"),
    CUSTOM("Personalizado"),
}

/** Tema de um perfil. Cores em ARGB (0xAARRGGBB). */
@Serializable
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.DARK,
    val accent: Long = Accents.ICE_BLUE,
    val font: FontChoice = FontChoice.SANS,
    /** Opacidade padrão do fundo dos cartões (0 = invisível, 1 = sólido). */
    val cardAlpha: Float = 0.55f,
    val cornerRadiusDp: Float = 28f,
    val customBackground: Long = 0xFF0B0C0F,
    val customCard: Long = 0xFF1B1E24,
    val customText: Long = 0xFFF2F4F7,
)

object Accents {
    const val ICE_BLUE = 0xFF7CC4FFL
    const val CYAN = 0xFF4FD1C5L
    const val AMBER = 0xFFFFB547L
    const val VIOLET = 0xFFA78BFAL
    const val GREEN = 0xFF6EE7A0L
    const val CORAL = 0xFFFF8A7AL
    const val WHITE = 0xFFF2F4F7L

    val all = listOf(ICE_BLUE, CYAN, AMBER, VIOLET, GREEN, CORAL, WHITE)
}
