package br.smarthome.launcher.model

import kotlinx.serialization.json.Json

/** Json único do app: tolerante a campos desconhecidos (layouts de versões futuras/antigas). */
val ModelJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
    classDiscriminator = "type"
    prettyPrint = false
}

// Operações puras sobre o documento. Toda edição da tela passa por aqui, o que facilita
// testar, desfazer e salvar automaticamente.

fun LayoutDocument.updateProfile(profileId: String, transform: (Profile) -> Profile): LayoutDocument =
    copy(profiles = profiles.map { if (it.id == profileId) transform(it) else it })

fun LayoutDocument.updateActiveProfile(transform: (Profile) -> Profile): LayoutDocument =
    updateProfile(activeProfile.id, transform)

fun Profile.updatePage(pageId: String, transform: (Page) -> Page): Profile =
    copy(pages = pages.map { if (it.id == pageId) transform(it) else it })

fun Page.updateWidget(widgetId: String, transform: (Widget) -> Widget): Page =
    copy(widgets = widgets.map { if (it.id == widgetId) transform(it) else it })

fun Page.removeWidget(widgetId: String): Page = copy(widgets = widgets.filterNot { it.id == widgetId })

fun Page.addWidget(widget: Widget): Page = copy(widgets = widgets + widget)

/** Cópia com novo id, levemente deslocada para o usuário perceber que foi criada. */
fun Page.duplicateWidget(widgetId: String, newId: String): Page {
    val source = widgets.firstOrNull { it.id == widgetId } ?: return this
    fun Frame.shifted() = copy(x = x + 0.03f, y = y + 0.03f).clamped()
    val copy = source.copy(id = newId, portrait = source.portrait.shifted(), landscape = source.landscape.shifted())
    return copy(widgets = widgets + copy)
}

fun Page.bringToFront(widgetId: String): Page {
    val target = widgets.firstOrNull { it.id == widgetId } ?: return this
    return copy(widgets = widgets.filterNot { it.id == widgetId } + target)
}

fun Page.sendToBack(widgetId: String): Page {
    val target = widgets.firstOrNull { it.id == widgetId } ?: return this
    return copy(widgets = listOf(target) + widgets.filterNot { it.id == widgetId })
}

fun LayoutDocument.findPage(pageId: String): Page? =
    profiles.asSequence().flatMap { it.pages }.firstOrNull { it.id == pageId }

fun Page.setFrame(widgetId: String, orientation: ScreenOrientation, frame: Frame): Page =
    updateWidget(widgetId) { it.withFrame(orientation, frame) }

fun Page.setHidden(widgetId: String, hidden: Boolean): Page =
    updateWidget(widgetId) { it.copy(hidden = hidden) }

/** Copia as posições de [from] para a outra orientação (ponto de partida para ajustar). */
fun Page.copyFrames(from: ScreenOrientation): Page = copy(
    widgets = widgets.map {
        if (from == ScreenOrientation.PORTRAIT) it.copy(landscape = it.portrait) else it.copy(portrait = it.landscape)
    },
)

fun Profile.addPage(page: Page, index: Int = pages.size): Profile =
    copy(pages = pages.toMutableList().apply { add(index.coerceIn(0, size), page) })

/** A última página nunca é removida: a tela inicial sempre tem onde desenhar. */
fun Profile.removePage(pageId: String): Profile =
    if (pages.size <= 1) this else copy(pages = pages.filterNot { it.id == pageId })

fun Profile.renamePage(pageId: String, name: String): Profile =
    updatePage(pageId) { it.copy(name = name) }

/** Move a página [delta] posições (negativo = para a esquerda), limitado às pontas. */
fun Profile.movePage(pageId: String, delta: Int): Profile {
    val from = pages.indexOfFirst { it.id == pageId }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, pages.lastIndex)
    if (to == from) return this
    val list = pages.toMutableList()
    list.add(to, list.removeAt(from))
    return copy(pages = list)
}

fun Profile.findWidget(widgetId: String): Pair<Page, Widget>? =
    pages.firstNotNullOfOrNull { page -> page.widgets.firstOrNull { it.id == widgetId }?.let { page to it } }
