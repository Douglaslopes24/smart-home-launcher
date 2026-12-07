package br.smarthome.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

/**
 * Fotos de papel de parede. A imagem escolhida é copiada (reduzida e já na orientação certa)
 * para o armazenamento privado do app: não depende de a foto continuar na galeria nem de
 * permissão de leitura, e não entra em backup (o app não faz backup).
 */
class WallpaperRepository(private val context: Context) {

    private val dir = File(context.filesDir, "wallpapers")
    private val captureDir = File(context.cacheDir, "capture")
    private val cache = LruCache<String, Bitmap>(2)

    /** Copia a imagem de [uri] e devolve o nome do arquivo salvo. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = decode(uri) ?: throw IOException("Formato de imagem não reconhecido")
        dir.mkdirs()
        val name = "wp_" + java.lang.Long.toHexString(System.currentTimeMillis()) + ".jpg"
        val file = File(dir, name)
        try {
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw IOException("Falha ao gravar a imagem")
            }
        } catch (e: IOException) {
            file.delete()
            throw e
        } finally {
            bitmap.recycle()
        }
        name
    }

    /** Imagem salva, pronta para desenhar; null se o arquivo sumiu ou o nome é inválido. */
    suspend fun load(name: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!VALID_NAME.matches(name)) return@withContext null
        synchronized(cache) { cache.get(name) }?.let { return@withContext it }
        val file = File(dir, name)
        if (!file.isFile) return@withContext null
        BitmapFactory.decodeFile(file.path)?.also { synchronized(cache) { cache.put(name, it) } }
    }

    /** Conteúdo de uma foto salva (para o backup); null se o nome é inválido ou o arquivo sumiu. */
    fun bytesOf(name: String): ByteArray? {
        if (!VALID_NAME.matches(name)) return null
        return File(dir, name).takeIf { it.isFile }?.readBytes()
    }

    /** Grava uma foto vinda de um backup. Nomes fora do padrão do app são recusados. */
    fun restore(name: String, bytes: ByteArray): Boolean {
        if (!VALID_NAME.matches(name)) return false
        dir.mkdirs()
        File(dir, name).writeBytes(bytes)
        synchronized(cache) { cache.remove(name) }
        return true
    }

    fun isValidName(name: String): Boolean = VALID_NAME.matches(name)

    /** Endereço onde o app de câmera grava a foto tirada (o arquivo é temporário). */
    fun captureUri(): Uri {
        captureDir.mkdirs()
        val file = File(captureDir, "foto.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    fun clearCapture() {
        captureDir.listFiles()?.forEach { it.delete() }
    }

    /** Apaga fotos que nenhum fundo usa mais. */
    suspend fun cleanup(keep: Set<String>) = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { file ->
            if (file.name !in keep) {
                synchronized(cache) { cache.remove(file.name) }
                if (!file.delete()) Log.w(TAG, "Não foi possível apagar ${file.name}")
            }
        }
    }

    private fun decode(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees() } ?: 0
        }.getOrDefault(0)
        val longSide = max(decoded.width, decoded.height)
        val scale = if (longSide > MAX_SIDE) MAX_SIDE.toFloat() / longSide else 1f
        if (rotation == 0 && scale == 1f) return decoded
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation.toFloat())
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun ExifInterface.rotationDegrees(): Int = when (getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    private companion object {
        const val TAG = "Wallpapers"

        /** Lado maior das fotos guardadas: nítido em tablets e com folga para o zoom. */
        const val MAX_SIDE = 2560

        /** Só nomes gerados aqui (o nome vem do arquivo de layout; nada de "../"). */
        val VALID_NAME = Regex("wp_[0-9a-f]{1,16}\\.jpg")
    }
}
