package br.smarthome.launcher.model

// Operações de perfis: cada perfil tem suas páginas, tema e fundos.

fun LayoutDocument.activateProfile(id: String): LayoutDocument =
    if (profiles.any { it.id == id }) copy(activeProfileId = id) else this

fun LayoutDocument.addProfile(profile: Profile, activate: Boolean = true): LayoutDocument =
    copy(profiles = profiles + profile, activeProfileId = if (activate) profile.id else activeProfileId)

fun LayoutDocument.renameProfile(id: String, name: String): LayoutDocument =
    updateProfile(id) { it.copy(name = name.trim().ifEmpty { it.name }) }

/** Nunca remove o último perfil; se remover o ativo, o primeiro restante passa a valer. */
fun LayoutDocument.removeProfile(id: String): LayoutDocument {
    if (profiles.size <= 1 || profiles.none { it.id == id }) return this
    val rest = profiles.filterNot { it.id == id }
    return copy(profiles = rest, activeProfileId = if (activeProfileId == id) rest.first().id else activeProfileId)
}

fun LayoutDocument.moveProfile(id: String, delta: Int): LayoutDocument {
    val from = profiles.indexOfFirst { it.id == id }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, profiles.lastIndex)
    if (to == from) return this
    return copy(profiles = profiles.toMutableList().apply { add(to, removeAt(from)) })
}

/** Cópia completa (páginas e widgets com ids novos — nada é compartilhado com o original). */
fun LayoutDocument.duplicateProfile(sourceId: String, name: String, newId: () -> String): LayoutDocument {
    val source = profiles.firstOrNull { it.id == sourceId } ?: return this
    val copy = source.copy(
        id = newId(),
        name = name,
        pages = source.pages.map { page -> page.copy(id = newId(), widgets = page.widgets.map { it.copy(id = newId()) }) },
    )
    return addProfile(copy)
}
