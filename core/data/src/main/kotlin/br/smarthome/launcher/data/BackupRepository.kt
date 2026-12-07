package br.smarthome.launcher.data

import android.content.Context
import android.net.Uri
import br.smarthome.launcher.model.BackupCodec
import br.smarthome.launcher.model.BackupError
import br.smarthome.launcher.model.BackupManifest
import br.smarthome.launcher.model.BackupSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Backup lido e conferido, pronto para restaurar (o usuário vê o resumo antes). */
class BackupPreview internal constructor(
    val manifest: BackupManifest,
    internal val images: Map<String, ByteArray>,
) {
    val summary: BackupSummary get() = BackupCodec.summary(manifest)
}

/**
 * Exporta e restaura a configuração da central num .zip (backup.json + fotos dos fundos), no
 * lugar que o usuário escolher pelo seletor do Android. O token do Home Assistant e o PIN nunca
 * entram no arquivo.
 */
class BackupRepository(
    private val context: Context,
    private val layoutRepository: LayoutRepository,
    private val settingsRepository: SettingsRepository,
    private val wallpapers: WallpaperRepository,
    private val appVersion: String,
) {

    suspend fun export(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val layout = layoutRepository.current()
        val settings = settingsRepository.settings.value ?: throw BackupError("Configurações ainda não carregadas")
        val images = layout.profiles.flatMap { it.wallpaper.images() }.distinct()
            .mapNotNull { name -> wallpapers.bytesOf(name)?.let { name to it } }
        val manifest = BackupManifest(
            createdAt = System.currentTimeMillis(), appVersion = appVersion,
            layout = layout, settings = settings, wallpapers = images.map { it.first },
        )
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupError("Não foi possível criar o arquivo")
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(BackupCodec.MANIFEST))
            zip.write(BackupCodec.encode(manifest).encodeToByteArray())
            zip.closeEntry()
            images.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(BackupCodec.WALLPAPER_DIR + name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        BackupCodec.summary(manifest)
    }

    /** Lê e confere o arquivo, sem mudar nada ainda. */
    suspend fun read(uri: Uri): BackupPreview = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw BackupError("Não foi possível abrir o arquivo")
        var manifestText: String? = null
        val images = HashMap<String, ByteArray>()
        var total = 0L
        var entries = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw BackupError("Arquivo com itens demais")
                val name = entry.name
                when {
                    entry.isDirectory -> Unit
                    name == BackupCodec.MANIFEST -> manifestText = zip.readLimited(MAX_MANIFEST_BYTES).decodeToString()
                    name.startsWith(BackupCodec.WALLPAPER_DIR) && wallpapers.isValidName(name.removePrefix(BackupCodec.WALLPAPER_DIR)) -> {
                        val bytes = zip.readLimited(MAX_IMAGE_BYTES)
                        total += bytes.size
                        if (total > MAX_TOTAL_BYTES) throw BackupError("Arquivo grande demais")
                        images[name.removePrefix(BackupCodec.WALLPAPER_DIR)] = bytes
                    }
                    else -> Unit // ignora o que não é deste formato (nada é gravado fora do lugar)
                }
                zip.closeEntry()
            }
        }
        val manifest = BackupCodec.decode(manifestText ?: throw BackupError("O arquivo não é um backup desta central"))
        BackupPreview(manifest, images.filterKeys { it in manifest.wallpapers })
    }

    /** Substitui perfis, páginas, fundos e configurações pelos do backup. */
    suspend fun restore(preview: BackupPreview) {
        withContext(Dispatchers.IO) { preview.images.forEach { (name, bytes) -> wallpapers.restore(name, bytes) } }
        layoutRepository.update { preview.manifest.layout }
        settingsRepository.update { current -> BackupCodec.merge(current, preview.manifest.settings) }
    }

    private fun InputStream.readLimited(max: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            read += n
            if (read > max) throw BackupError("Item grande demais no arquivo")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_ENTRIES = 300
        const val MAX_MANIFEST_BYTES = 8L * 1024 * 1024
        const val MAX_IMAGE_BYTES = 20L * 1024 * 1024
        const val MAX_TOTAL_BYTES = 300L * 1024 * 1024
    }
}
