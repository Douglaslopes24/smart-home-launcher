package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

/**
 * Documento raiz de tudo o que o usuário desenha na tela: perfis, páginas e widgets.
 * É persistido como JSON (ver `core:data`), por isso todo campo novo precisa de valor padrão.
 */
@Serializable
data class LayoutDocument(
    val schemaVersion: Int = CURRENT_SCHEMA,
    val activeProfileId: String,
    val profiles: List<Profile>,
) {
    val activeProfile: Profile
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()

    companion object {
        const val CURRENT_SCHEMA = 1
    }
}

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val pages: List<Page>,
    val theme: ThemeSettings = ThemeSettings(),
    /** Cada perfil tem seus fundos (e suas trocas por horário). */
    val wallpaper: WallpaperSettings = WallpaperSettings(),
)

@Serializable
data class Page(
    val id: String,
    val name: String,
    /** Ordem da lista = ordem de desenho (o último fica por cima). */
    val widgets: List<Widget> = emptyList(),
)

enum class ScreenOrientation { PORTRAIT, LANDSCAPE }

/**
 * Retângulo em frações da área útil da tela (0..1). Usar frações faz o layout acompanhar
 * qualquer resolução/densidade; cada orientação guarda o seu próprio retângulo.
 */
@Serializable
data class Frame(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val centerX: Float get() = x + w / 2f
    val centerY: Float get() = y + h / 2f

    /** Garante tamanho mínimo e mantém o retângulo inteiro dentro da tela. */
    fun clamped(minW: Float = MIN_SIZE, minH: Float = MIN_SIZE): Frame {
        val cw = w.coerceIn(minW, 1f)
        val ch = h.coerceIn(minH, 1f)
        return Frame(x.coerceIn(0f, 1f - cw), y.coerceIn(0f, 1f - ch), cw, ch)
    }

    companion object {
        const val MIN_SIZE = 0.04f
    }
}

@Serializable
data class Widget(
    val id: String,
    val portrait: Frame,
    val landscape: Frame,
    val spec: WidgetSpec,
    val style: WidgetStyle = WidgetStyle(),
    val hidden: Boolean = false,
) {
    fun frame(orientation: ScreenOrientation): Frame =
        if (orientation == ScreenOrientation.PORTRAIT) portrait else landscape

    fun withFrame(orientation: ScreenOrientation, frame: Frame): Widget =
        if (orientation == ScreenOrientation.PORTRAIT) copy(portrait = frame) else copy(landscape = frame)
}

/**
 * Aparência individual. Campos nulos herdam do tema do perfil, o que mantém
 * a tela consistente até o usuário decidir personalizar um widget específico.
 */
@Serializable
data class WidgetStyle(
    val showBackground: Boolean = true,
    val backgroundAlpha: Float? = null,
    val cornerRadiusDp: Float? = null,
    val paddingDp: Float? = null,
    val accentColor: Long? = null,
    val textColor: Long? = null,
    val font: FontChoice? = null,
    val textScale: Float = 1f,
    /** Opacidade do widget inteiro (conteúdo + fundo). */
    val opacity: Float = 1f,
    /** Ícone escolhido pelo usuário (chave do catálogo de ícones); null = o do tipo e estado. */
    val icon: String? = null,
    /** Quanto o widget mostra: simples, padrão ou completo. */
    val detail: WidgetDetail = WidgetDetail.STANDARD,
    /** Partes escolhidas uma a uma; null = as do [detail]. */
    val parts: Set<WidgetPart>? = null,
) {
    /** O que aparece de fato. */
    val visibleParts: Set<WidgetPart> get() = parts ?: detail.defaultParts

    fun shows(part: WidgetPart): Boolean = part in visibleParts

    /** Trocar o nível volta às partes padrão dele. */
    fun withDetail(detail: WidgetDetail) = copy(detail = detail, parts = null)

    fun togglePart(part: WidgetPart): WidgetStyle {
        val current = visibleParts
        return copy(parts = if (part in current) current - part else current + part)
    }
}

/** Nível de informação de um widget. */
enum class WidgetDetail(val label: String, val description: String, val defaultParts: Set<WidgetPart>) {
    SIMPLE("Simples", "Só ícone, nome e estado, em letras maiores", setOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE)),
    STANDARD(
        "Padrão", "Com botões e barras",
        setOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.CONTROLS, WidgetPart.BAR),
    ),
    FULL("Completo", "Tudo, mais detalhes como última mudança e atributos", WidgetPart.entries.toSet()),
}

/** Partes de um widget que o usuário pode mostrar ou esconder. */
enum class WidgetPart(val label: String) {
    ICON("Ícone"),
    NAME("Nome"),
    STATE("Estado"),
    CONTROLS("Botões"),
    BAR("Barra ou previsão"),
    INFO("Detalhes extras"),
}

enum class FontChoice(val label: String) {
    SANS("Padrão"),
    SANS_THIN("Fina"),
    SANS_LIGHT("Leve"),
    SANS_MEDIUM("Média"),
    SANS_BLACK("Pesada"),
    CONDENSED("Condensada"),
    SERIF("Serifada"),
    MONO("Monoespaçada"),
}
