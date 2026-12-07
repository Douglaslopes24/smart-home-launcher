package br.smarthome.launcher.feature.launcher.editor

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.EditorPrefs
import br.smarthome.launcher.model.Frame
import br.smarthome.launcher.model.LayoutDocument
import br.smarthome.launcher.model.Page
import br.smarthome.launcher.model.ScreenOrientation
import br.smarthome.launcher.model.UndoHistory
import br.smarthome.launcher.model.Widget
import br.smarthome.launcher.model.WidgetCatalog
import br.smarthome.launcher.model.WidgetKind
import br.smarthome.launcher.model.WidgetSpec
import br.smarthome.launcher.model.WidgetStyle
import br.smarthome.launcher.model.addPage
import br.smarthome.launcher.model.addWidget
import br.smarthome.launcher.model.bringToFront
import br.smarthome.launcher.model.copyFrames
import br.smarthome.launcher.model.duplicateWidget
import br.smarthome.launcher.model.findWidget
import br.smarthome.launcher.model.movePage
import br.smarthome.launcher.model.removePage
import br.smarthome.launcher.model.removeWidget
import br.smarthome.launcher.model.renamePage
import br.smarthome.launcher.model.sendToBack
import br.smarthome.launcher.model.setFrame
import br.smarthome.launcher.model.setHidden
import br.smarthome.launcher.model.updateActiveProfile
import br.smarthome.launcher.model.updatePage
import br.smarthome.launcher.model.updateWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

data class EditorHistory(val canUndo: Boolean = false, val canRedo: Boolean = false)

/**
 * Editor da tela inicial.
 *
 * As edições acontecem num rascunho em memória — a tela reflete cada mudança na hora, inclusive
 * durante o arraste de um controle deslizante — e o rascunho é salvo automaticamente pouco
 * depois de cada alteração e ao sair do editor (ou do app). Desfazer/refazer guardam cópias
 * do documento inteiro: ele é pequeno e imutável, então isso é simples e à prova de erro.
 *
 * @param persistScope escopo do processo: a gravação termina mesmo se a tela for destruída.
 */
class EditorViewModel(
    private val layoutRepository: LayoutRepository,
    private val settingsRepository: SettingsRepository,
    private val persistScope: CoroutineScope,
) : ViewModel() {

    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()

    /** Documento em edição; null fora do editor (a tela mostra o salvo). */
    private val _draft = MutableStateFlow<LayoutDocument?>(null)
    val draft: StateFlow<LayoutDocument?> = _draft.asStateFlow()

    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    private val _history = MutableStateFlow(EditorHistory())
    val history: StateFlow<EditorHistory> = _history.asStateFlow()

    val prefs: StateFlow<EditorPrefs> = settingsRepository.settings
        .map { it?.editor ?: EditorPrefs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EditorPrefs())

    private val undoHistory = UndoHistory<LayoutDocument>(maxSize = MAX_HISTORY, coalesceMillis = COALESCE_MS)

    private var saveJob: Job? = null
    private val saveMutex = Mutex()
    @Volatile private var pendingSave: LayoutDocument? = null

    fun enter(selectWidgetId: String? = null) {
        if (_editing.value) {
            if (selectWidgetId != null) _selectedId.value = selectWidgetId
            return
        }
        // Se a gravação da sessão anterior ainda não terminou, continua do rascunho, não do disco.
        val base = _draft.value ?: layoutRepository.document.value ?: return
        _draft.value = base
        undoHistory.clear()
        publishHistory()
        _selectedId.value = selectWidgetId
        _editing.value = true
    }

    fun exit() {
        if (!_editing.value) return
        _editing.value = false
        _selectedId.value = null
        save(releaseDraft = true)
    }

    fun select(widgetId: String?) {
        _selectedId.value = widgetId
    }

    /** Grava agora o que estiver pendente (o app foi para segundo plano, por exemplo). */
    fun flush() {
        if (_draft.value != null) save(releaseDraft = !_editing.value)
    }

    // --- Histórico ---------------------------------------------------------------------------

    /**
     * Aplica [transform] ao rascunho. Alterações seguidas com a mesma [key] (o mesmo controle
     * deslizante, o mesmo campo de texto) viram um único passo de "desfazer".
     */
    fun edit(key: String? = null, transform: (LayoutDocument) -> LayoutDocument) {
        val current = _draft.value ?: return
        val next = transform(current)
        if (next == current) return
        undoHistory.record(current, key, SystemClock.uptimeMillis())
        _draft.value = next
        publishHistory()
        scheduleSave()
    }

    fun undo() = restore(undoHistory::undo)

    fun redo() = restore(undoHistory::redo)

    private fun restore(step: (LayoutDocument) -> LayoutDocument?) {
        val current = _draft.value ?: return
        val target = step(current) ?: return
        _draft.value = target
        // O widget selecionado pode não existir no estado restaurado.
        val selected = _selectedId.value
        if (selected != null && target.activeProfile.findWidget(selected) == null) _selectedId.value = null
        publishHistory()
        scheduleSave()
    }

    private fun publishHistory() {
        _history.value = EditorHistory(undoHistory.canUndo, undoHistory.canRedo)
    }

    // --- Widgets -----------------------------------------------------------------------------

    private fun editPage(pageId: String, key: String? = null, transform: (Page) -> Page) =
        edit(key) { doc -> doc.updateActiveProfile { it.updatePage(pageId, transform) } }

    private fun editWidget(pageId: String, widgetId: String, key: String?, transform: (Widget) -> Widget) =
        editPage(pageId, key) { it.updateWidget(widgetId, transform) }

    fun setFrame(pageId: String, widgetId: String, orientation: ScreenOrientation, frame: Frame) =
        editPage(pageId) { it.setFrame(widgetId, orientation, frame) }

    fun setSpec(pageId: String, widgetId: String, spec: WidgetSpec, key: String) =
        editWidget(pageId, widgetId, "spec:$widgetId:$key") { it.copy(spec = spec) }

    fun setStyle(pageId: String, widgetId: String, style: WidgetStyle, key: String) =
        editWidget(pageId, widgetId, "style:$widgetId:$key") { it.copy(style = style) }

    fun resetStyle(pageId: String, widgetId: String) =
        editWidget(pageId, widgetId, null) { it.copy(style = WidgetCatalog.defaultStyle(WidgetCatalog.kindOf(it.spec))) }

    fun addWidget(pageId: String, kind: WidgetKind, entityId: String? = null) {
        if (kind.needsEntity && entityId.isNullOrBlank()) return
        val page = _draft.value?.activeProfile?.pages?.firstOrNull { it.id == pageId } ?: return
        val widget = WidgetCatalog.create(kind, DefaultLayouts.newId(), page, entityId)
        editPage(pageId) { it.addWidget(widget) }
        _selectedId.value = widget.id
    }

    fun duplicate(pageId: String, widgetId: String) {
        val newId = DefaultLayouts.newId()
        editPage(pageId) { it.duplicateWidget(widgetId, newId) }
        _selectedId.value = newId
    }

    fun delete(pageId: String, widgetId: String) {
        editPage(pageId) { it.removeWidget(widgetId) }
        if (_selectedId.value == widgetId) _selectedId.value = null
    }

    fun setHidden(pageId: String, widgetId: String, hidden: Boolean) =
        editPage(pageId) { it.setHidden(widgetId, hidden) }

    fun bringToFront(pageId: String, widgetId: String) = editPage(pageId) { it.bringToFront(widgetId) }

    fun sendToBack(pageId: String, widgetId: String) = editPage(pageId) { it.sendToBack(widgetId) }

    // --- Páginas -----------------------------------------------------------------------------

    /** Cria uma página depois de [afterIndex] e devolve o índice dela. */
    fun addPage(afterIndex: Int): Int {
        val count = _draft.value?.activeProfile?.pages?.size ?: return afterIndex
        val index = (afterIndex + 1).coerceIn(0, count)
        val page = DefaultLayouts.emptyPage("Página ${count + 1}")
        edit { doc -> doc.updateActiveProfile { it.addPage(page, index) } }
        _selectedId.value = null
        return index
    }

    fun removePage(pageId: String) {
        edit { doc -> doc.updateActiveProfile { it.removePage(pageId) } }
        _selectedId.value = null
    }

    fun renamePage(pageId: String, name: String) =
        edit { doc -> doc.updateActiveProfile { it.renamePage(pageId, name.trim().ifEmpty { "Página" }) } }

    fun movePage(pageId: String, delta: Int) = edit { doc -> doc.updateActiveProfile { it.movePage(pageId, delta) } }

    fun copyFrames(pageId: String, from: ScreenOrientation) = editPage(pageId) { it.copyFrames(from) }

    // --- Preferências ------------------------------------------------------------------------

    fun updatePrefs(prefs: EditorPrefs) {
        persistScope.launch { settingsRepository.update { it.copy(editor = prefs) } }
    }

    // --- Gravação ----------------------------------------------------------------------------

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MS)
            save(releaseDraft = false)
        }
    }

    private fun save(releaseDraft: Boolean) {
        saveJob?.cancel()
        val doc = _draft.value ?: return
        pendingSave = doc
        persistScope.launch {
            // Sempre grava o rascunho mais recente, mesmo que as gravações terminem fora de ordem.
            saveMutex.withLock {
                val latest = pendingSave
                if (latest != null) {
                    pendingSave = null
                    if (latest != layoutRepository.document.value) layoutRepository.update { latest }
                }
            }
            if (releaseDraft) {
                // Só solta o rascunho quando a tela já pode mostrar a versão salva (sem "piscar").
                withTimeoutOrNull(RELEASE_TIMEOUT_MS) { layoutRepository.document.first { it == doc } }
                if (!_editing.value) _draft.compareAndSet(doc, null)
            }
        }
    }

    override fun onCleared() {
        if (_draft.value != null) save(releaseDraft = false)
    }

    private companion object {
        const val SAVE_DELAY_MS = 600L
        const val COALESCE_MS = 1_500L
        const val MAX_HISTORY = 60
        const val RELEASE_TIMEOUT_MS = 3_000L
    }
}
