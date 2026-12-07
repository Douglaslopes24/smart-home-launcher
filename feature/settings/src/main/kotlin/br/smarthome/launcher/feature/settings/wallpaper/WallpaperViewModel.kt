package br.smarthome.launcher.feature.settings.wallpaper

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.LayoutRepository
import br.smarthome.launcher.data.WallpaperRepository
import br.smarthome.launcher.model.WallpaperSettings
import br.smarthome.launcher.model.updateActiveProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Fundos do perfil ativo: gravação, importação de fotos e limpeza das que sobraram. */
class WallpaperViewModel(
    private val layoutRepository: LayoutRepository,
    private val wallpapers: WallpaperRepository,
) : ViewModel() {

    val settings: StateFlow<WallpaperSettings?> = layoutRepository.document
        .map { it?.activeProfile?.wallpaper }
        .stateIn(viewModelScope, SharingStarted.Eagerly, layoutRepository.document.value?.activeProfile?.wallpaper)

    private val writes = Mutex()

    fun save(value: WallpaperSettings) {
        viewModelScope.launch { write(value) }
    }

    private suspend fun write(value: WallpaperSettings) = writes.withLock {
        layoutRepository.update { doc ->
            if (doc.activeProfile.wallpaper == value) doc else doc.updateActiveProfile { it.copy(wallpaper = value) }
        }
    }

    /**
     * Grava a última versão e apaga as fotos que nenhum perfil usa mais. Só ao sair da tela:
     * durante a edição, uma foto recém-escolhida ainda pode não estar gravada.
     */
    fun saveAndCleanup(value: WallpaperSettings) {
        viewModelScope.launch {
            write(value)
            val doc = layoutRepository.current()
            wallpapers.cleanup(doc.profiles.flatMapTo(HashSet()) { it.wallpaper.images() })
            wallpapers.clearCapture()
        }
    }

    fun importImage(uri: Uri, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = try {
                Result.success(wallpapers.import(uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            onResult(result)
        }
    }

    fun captureUri(): Uri = wallpapers.captureUri()

    suspend fun load(name: String): ImageBitmap? = wallpapers.load(name)?.asImageBitmap()
}
