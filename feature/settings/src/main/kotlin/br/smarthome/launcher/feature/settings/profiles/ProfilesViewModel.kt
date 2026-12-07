package br.smarthome.launcher.feature.settings.profiles

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.BackupPreview
import br.smarthome.launcher.data.BackupRepository
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.model.BackupSummary
import br.smarthome.launcher.model.DefaultLayouts
import br.smarthome.launcher.model.LayoutDocument
import br.smarthome.launcher.model.activateProfile
import br.smarthome.launcher.model.addProfile
import br.smarthome.launcher.model.duplicateProfile
import br.smarthome.launcher.model.moveProfile
import br.smarthome.launcher.model.removeProfile
import br.smarthome.launcher.model.renameProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Perfis e backup (os dois mexem no documento inteiro). */
class ProfilesViewModel(
    private val layoutRepository: LayoutRepository,
    private val backups: BackupRepository,
) : ViewModel() {

    val document: StateFlow<LayoutDocument?> = layoutRepository.document

    private fun edit(transform: (LayoutDocument) -> LayoutDocument) {
        viewModelScope.launch { layoutRepository.update(transform) }
    }

    fun activate(id: String) = edit { it.activateProfile(id) }
    fun create(name: String) = edit { it.addProfile(DefaultLayouts.profile(name.trim().ifEmpty { "Novo perfil" })) }
    fun duplicate(id: String, name: String) = edit { it.duplicateProfile(id, name.trim().ifEmpty { "Cópia" }, DefaultLayouts::newId) }
    fun rename(id: String, name: String) = edit { it.renameProfile(id, name) }
    fun move(id: String, delta: Int) = edit { it.moveProfile(id, delta) }
    fun remove(id: String) = edit { it.removeProfile(id) }

    fun export(uri: Uri, onResult: (Result<BackupSummary>) -> Unit) = run(onResult) { backups.export(uri) }

    fun read(uri: Uri, onResult: (Result<BackupPreview>) -> Unit) = run(onResult) { backups.read(uri) }

    fun restore(preview: BackupPreview, onResult: (Result<Unit>) -> Unit) = run(onResult) { backups.restore(preview) }

    private fun <T> run(onResult: (Result<T>) -> Unit, block: suspend () -> T) {
        viewModelScope.launch {
            val r = try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            onResult(r)
        }
    }
}
