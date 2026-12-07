package br.smarthome.launcher.feature.settings.wallpaper

import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.model.Wallpaper
import br.smarthome.launcher.model.WallpaperKind
import kotlinx.coroutines.delay

/**
 * Central de fundos do perfil ativo. Os ajustes valem na prévia na hora e são gravados
 * sozinhos (meio segundo depois do último toque) e ao sair.
 */
@Composable
fun WallpaperScreen(viewModel: WallpaperViewModel, onBack: () -> Unit) {
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    val initial = saved
    if (initial == null) {
        ScreenScaffold(title = "Papel de parede", onBack = onBack) { }
        return
    }
    val context = LocalContext.current
    var working by remember { mutableStateOf(initial) }
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }

    LaunchedEffect(working) {
        delay(500)
        viewModel.save(working)
    }
    val latest by rememberUpdatedState(working)
    DisposableEffect(Unit) { onDispose { viewModel.saveAndCleanup(latest) } }

    val slot = target?.let { id -> working.schedule.firstOrNull { it.id == id } }
    val current = slot?.wallpaper ?: working.main
    fun update(transform: (Wallpaper) -> Wallpaper) {
        val id = slot?.id
        working = if (id == null) working.copy(main = transform(working.main)) else working.updateSlot(id) { it.copy(wallpaper = transform(it.wallpaper)) }
    }
    val image by produceState<ImageBitmap?>(null, current.imageFile) {
        value = current.imageFile?.let { viewModel.load(it) }
    }

    fun import(uri: Uri) {
        importing = true
        error = null
        viewModel.importImage(uri) { result ->
            importing = false
            result
                .onSuccess { name -> update { it.copy(kind = WallpaperKind.IMAGE, imageFile = name).resetFraming() } }
                .onFailure { error = "Não foi possível usar esta imagem." }
        }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::import) }
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = captureUri
        if (ok && uri != null) import(Uri.parse(uri))
    }

    ScreenScaffold(title = "Papel de parede", onBack = onBack, subtitle = "Do perfil atual") {
        WallpaperEditor(
            settings = working,
            target = slot?.id,
            image = image,
            hasCamera = hasCamera,
            importing = importing,
            error = error,
            previewAspect = LocalConfiguration.current.let { it.screenWidthDp.toFloat() / it.screenHeightDp.coerceAtLeast(1) },
            onSelectTarget = { target = it },
            onChange = { working = it },
            onPickPhoto = {
                error = null
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onTakePhoto = {
                error = null
                val uri = viewModel.captureUri()
                captureUri = uri.toString()
                try {
                    takePhoto.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    error = "Nenhum app de câmera disponível."
                }
            },
        )
    }
}
