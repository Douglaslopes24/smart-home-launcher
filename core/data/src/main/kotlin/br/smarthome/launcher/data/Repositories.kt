package br.smarthome.launcher.data

import android.content.Context
import br.smarthome.launcher.model.AppSettings
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.LayoutDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Layout da tela (perfis, páginas, widgets). Toda alteração é salva na hora. */
class LayoutRepository(context: Context, private val scope: CoroutineScope) {

    private val store = jsonDataStore(
        context, "layout", LayoutDocument.serializer(),
        // Documento vazio = "ainda não existe": é semeado (e gravado) na primeira leitura,
        // para que os ids do layout inicial sejam estáveis entre aberturas do app.
        LayoutDocument(activeProfileId = "", profiles = emptyList()),
        scope,
    )

    /** null apenas durante a primeira leitura do disco. */
    val document: StateFlow<LayoutDocument?> = store.data
        .onEach { if (it.profiles.isEmpty()) scope.launch { seed() } }
        .filter { it.profiles.isNotEmpty() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private suspend fun seed() {
        store.updateData { if (it.profiles.isEmpty()) DefaultLayouts.document() else it }
    }

    suspend fun update(transform: (LayoutDocument) -> LayoutDocument) {
        store.updateData { current ->
            val base = if (current.profiles.isEmpty()) DefaultLayouts.document() else current
            transform(base)
        }
    }

    suspend fun current(): LayoutDocument = document.filter { it != null }.first()!!
}

/** Configurações globais do aparelho. */
class SettingsRepository(context: Context, scope: CoroutineScope) {

    private val store = jsonDataStore(context, "settings", AppSettings.serializer(), AppSettings(), scope)

    val settings: StateFlow<AppSettings?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.updateData(transform)
    }
}
