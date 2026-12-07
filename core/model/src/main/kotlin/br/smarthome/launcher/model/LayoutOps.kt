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
