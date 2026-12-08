package br.smarthome.launcher.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------- brilho e modo noturno

/**
 * Brilho da central e modo noturno.
 *
 * O brilho da **janela** (só enquanto a central está na tela) funciona em qualquer aparelho.
 * Com [systemWide], o painel ajusta o brilho do aparelho todo — isso exige a permissão
 * "Modificar configurações do sistema" e é gravado direto no sistema, não aqui.
 */
@Serializable
data class DisplaySettings(
    /** Brilho da central, 0..1. null = segue o sistema (inclusive o brilho automático). */
    val brightness: Float? = null,
    /** O controle de brilho do painel altera o brilho do aparelho todo. */
    val systemWide: Boolean = false,
    /** Modo noturno da central: tema preto absoluto e brilho reduzido. */
    val nightMode: Boolean = false,
    val nightBrightness: Float = 0.08f,
) {
    /** Brilho a aplicar à janela da central; null = sem ajuste próprio (vale o do sistema). */
    val windowBrightness: Float?
        get() = when {
            nightMode -> nightBrightness.coerceIn(MIN_BRIGHTNESS, 1f)
            systemWide -> null
            else -> brightness?.coerceIn(MIN_BRIGHTNESS, 1f)
        }

    companion object {
        /** Abaixo disso alguns aparelhos apagam a tela por completo. */
        const val MIN_BRIGHTNESS = 0.01f
    }
}

// ---------------------------------------------------------------- controle lateral

enum class HandleSide(val label: String) { LEFT("Esquerda"), RIGHT("Direita") }

enum class HandleSize(val label: String, val widthDp: Int, val heightDp: Int) {
    SMALL("Pequena", 16, 64),
    MEDIUM("Média", 22, 92),
    LARGE("Grande", 30, 128),
}

enum class HandleStyle(val label: String) {
    TAB("Aba com seta"),
    LINE("Linha"),
    ICON("Ícone"),
}

/** Como o painel de atalhos aparece. */
enum class PanelAnimation(val label: String) {
    SLIDE("Deslizar"),
    FADE("Esmaecer"),
    SCALE("Expandir"),
}

enum class HandleAction(val label: String) {
    SHORTCUTS("Abrir atalhos"),
    QUICK_PANEL("Abrir painel rápido"),
    APPS("Abrir apps"),
    CAMERAS("Abrir câmeras"),
    NONE("Nada"),
}

/**
 * A seta flutuante na lateral da tela e o painel de atalhos que ela abre.
 * Arrastar a seta para dentro abre os atalhos; arrastar ao longo da borda muda a posição.
 */
@Serializable
data class SideHandleSettings(
    val enabled: Boolean = true,
    val side: HandleSide = HandleSide.RIGHT,
    /** Centro vertical da seta, em fração da altura (0 = topo, 1 = base). */
    val position: Float = 0.45f,
    val size: HandleSize = HandleSize.MEDIUM,
    val opacity: Float = 0.7f,
    val style: HandleStyle = HandleStyle.TAB,
    val animation: PanelAnimation = PanelAnimation.SLIDE,
    val tapAction: HandleAction = HandleAction.SHORTCUTS,
    val longPressAction: HandleAction = HandleAction.QUICK_PANEL,
    /** Atalhos antigos (antes das seções); continuam valendo enquanto [sections] for null. */
    val shortcuts: List<Shortcut> = emptyList(),
    /** Seções do painel, na ordem; null = uma seção só com os [shortcuts] antigos. */
    val sections: List<ShortcutSection>? = null,
    /** Cabeçalho com hora, data, tempo e estado da conexão. */
    val showHeader: Boolean = true,
    val headerWeatherEntityId: String? = null,
    val panelWidth: PanelWidth = PanelWidth.MEDIUM,
    /** Seções como abas (uma de cada vez) em vez de todas em sequência. */
    val useTabs: Boolean = false,
    /** Fecha o painel depois de abrir um app, uma página, um perfil ou uma ação. */
    val closeAfterAction: Boolean = true,
) {
    /** As seções de fato (com a seção única dos atalhos antigos, se ainda não houver seções). */
    val effectiveSections: List<ShortcutSection>
        get() = sections ?: listOf(ShortcutSection(LEGACY_SECTION_ID, "", SectionLayout.GRID, shortcuts))

    private fun withSections(transform: (List<ShortcutSection>) -> List<ShortcutSection>) =
        copy(sections = transform(effectiveSections), shortcuts = emptyList())

    private fun updateSection(id: String, transform: (ShortcutSection) -> ShortcutSection) =
        withSections { list -> list.map { if (it.id == id) transform(it) else it } }

    fun addSection(section: ShortcutSection) = withSections { it + section }

    fun removeSection(id: String) = withSections { list -> list.filterNot { it.id == id } }

    fun renameSection(id: String, title: String) = updateSection(id) { it.copy(title = title.take(40)) }

    fun setSectionLayout(id: String, layout: SectionLayout) = updateSection(id) { it.copy(layout = layout) }

    fun moveSection(id: String, delta: Int): SideHandleSettings {
        val list = effectiveSections
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return this
        return withSections { it.toMutableList().apply { add(to, removeAt(from)) } }
    }

    /** No fim da seção; o mesmo alvo não entra duas vezes na mesma seção. */
    fun addToSection(sectionId: String, item: Shortcut): SideHandleSettings {
        val section = effectiveSections.firstOrNull { it.id == sectionId } ?: return this
        if (section.items.any { it.sameTarget(item) }) return this
        return updateSection(sectionId) { it.copy(items = it.items + item) }
    }

    fun removeFromSection(sectionId: String, itemId: String) =
        updateSection(sectionId) { s -> s.copy(items = s.items.filterNot { it.id == itemId }) }

    fun moveInSection(sectionId: String, itemId: String, delta: Int): SideHandleSettings {
        val section = effectiveSections.firstOrNull { it.id == sectionId } ?: return this
        val from = section.items.indexOfFirst { it.id == itemId }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, section.items.lastIndex)
        if (to == from) return this
        return updateSection(sectionId) { s -> s.copy(items = s.items.toMutableList().apply { add(to, removeAt(from)) }) }
    }

    companion object {
        const val LEGACY_SECTION_ID = "atalhos"
    }

    fun withPosition(value: Float) = copy(position = value.coerceIn(0.08f, 0.92f))

    /** Adiciona no fim; a mesma entidade ou o mesmo app não entra duas vezes. */
    fun addShortcut(shortcut: Shortcut): SideHandleSettings =
        if (shortcuts.any { it.sameTarget(shortcut) }) this else copy(shortcuts = shortcuts + shortcut)

    fun removeShortcut(id: String) = copy(shortcuts = shortcuts.filterNot { it.id == id })

    fun moveShortcut(id: String, delta: Int): SideHandleSettings {
        val from = shortcuts.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, shortcuts.lastIndex)
        if (to == from) return this
        val list = shortcuts.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(shortcuts = list)
    }
}

/** Item do painel de atalhos. */
@Serializable
sealed interface Shortcut {
    val id: String

    fun sameTarget(other: Shortcut): Boolean = when {
        this is EntityShortcut && other is EntityShortcut -> entityId == other.entityId
        this is AppShortcut && other is AppShortcut ->
            packageName == other.packageName && className == other.className && userSerial == other.userSerial
        this is PageShortcut && other is PageShortcut -> pageId == other.pageId
        this is ProfileShortcut && other is ProfileShortcut -> profileId == other.profileId
        this is ActionShortcut && other is ActionShortcut -> action == other.action
        else -> false
    }
}

/** Entidade do Home Assistant, desenhada com o widget do seu tipo. */
@Serializable
@SerialName("entity")
data class EntityShortcut(
    override val id: String,
    val entityId: String,
    val title: String? = null,
) : Shortcut

/** App instalado. [userSerial] distingue o perfil pessoal do de trabalho. */
@Serializable
@SerialName("app")
data class AppShortcut(
    override val id: String,
    val packageName: String,
    val className: String,
    /** Nome no momento em que foi adicionado — exibido se o app for removido. */
    val label: String,
    val userSerial: Long = 0,
) : Shortcut

/** Vai para uma página do perfil atual. */
@Serializable
@SerialName("page")
data class PageShortcut(override val id: String, val pageId: String) : Shortcut

/** Troca de perfil (pede o PIN no modo bloqueado, como em qualquer troca de perfil). */
@Serializable
@SerialName("profile")
data class ProfileShortcut(override val id: String, val profileId: String) : Shortcut

/** Ação da própria central. */
@Serializable
@SerialName("action")
data class ActionShortcut(override val id: String, val action: PanelAction) : Shortcut

enum class PanelAction(val label: String) {
    QUICK_PANEL("Painel rápido"),
    CAMERAS("Câmeras"),
    NIGHT_MODE("Modo noturno"),
    SCREENSAVER("Protetor de tela"),
    LOCK("Bloquear a tela"),
    FIRST_PAGE("Primeira página"),
    EDIT("Editar a tela"),
    SETTINGS("Configurações"),
    RECONNECT("Reconectar o Home Assistant"),
}

/** Como os itens de uma seção são desenhados. */
enum class SectionLayout(val label: String) {
    GRID("Cartões"),
    LIST("Lista"),
    ICONS("Ícones"),
    LARGE("Grandes"),
}

enum class PanelWidth(val label: String, val dp: Int) { NARROW("Estreito", 320), MEDIUM("Médio", 400), WIDE("Largo", 520) }

/** Grupo do painel de atalhos ("Favoritos", "Sala", "Cenas"…). */
@Serializable
data class ShortcutSection(
    val id: String,
    val title: String = "",
    val layout: SectionLayout = SectionLayout.GRID,
    val items: List<Shortcut> = emptyList(),
)
