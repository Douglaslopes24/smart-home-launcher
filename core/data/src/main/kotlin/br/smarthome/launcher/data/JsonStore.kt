package br.smarthome.launcher.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import br.smarthome.launcher.model.ModelJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * DataStore com conteúdo em JSON. A escrita é atômica (arquivo temporário + rename),
 * então um desligamento no meio do salvamento nunca deixa o layout pela metade.
 * Se o arquivo estiver ilegível, uma cópia é guardada em `datastore/corrompidos/` antes de
 * voltar ao padrão — o usuário não perde o layout sem deixar rastro.
 */
internal fun <T> jsonDataStore(
    context: Context,
    name: String,
    serializer: KSerializer<T>,
    defaultValue: T,
    scope: CoroutineScope,
): DataStore<T> {
    val dir = File(context.filesDir, "datastore")
    return DataStoreFactory.create(
        serializer = JsonFileSerializer(serializer, defaultValue, File(dir, "corrompidos"), name),
        corruptionHandler = ReplaceFileCorruptionHandler { defaultValue },
        scope = scope,
        produceFile = { File(dir, "$name.json") },
    )
}

private class JsonFileSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
    private val backupDir: File,
    private val name: String,
) : Serializer<T> {

    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        return try {
            ModelJson.decodeFromString(serializer, bytes.decodeToString())
        } catch (e: SerializationException) {
            keepCopy(bytes)
            throw CorruptionException("$name ilegível", e)
        } catch (e: IllegalArgumentException) {
            keepCopy(bytes)
            throw CorruptionException("$name ilegível", e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(ModelJson.encodeToString(serializer, t).encodeToByteArray())
    }

    private fun keepCopy(bytes: ByteArray) {
        runCatching {
            backupDir.mkdirs()
            File(backupDir, "$name-${System.currentTimeMillis()}.json").writeBytes(bytes)
        }.onFailure { Log.w("JsonStore", "Não foi possível guardar cópia de $name", it) }
    }
}
