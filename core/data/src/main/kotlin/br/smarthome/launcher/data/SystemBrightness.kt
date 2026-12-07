package br.smarthome.launcher.data

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

data class SystemBrightnessState(
    /** 0..1 na escala do sistema (0..255). */
    val level: Float,
    val automatic: Boolean,
)

/**
 * Brilho do aparelho todo. Exige a permissão especial "Modificar configurações do sistema",
 * que o usuário concede numa tela do Android ([SystemScreen.WRITE_SETTINGS]); sem ela, a central
 * ajusta só o brilho da própria janela.
 *
 * O valor gravado é o da escala pública do Android (0..255). Alguns fabricantes usam escala ou
 * curva próprias, então a mesma porcentagem pode parecer mais clara ou mais escura que no
 * controle do sistema.
 */
class SystemBrightness(private val context: Context) {

    private val resolver = context.contentResolver

    fun canWrite(): Boolean = Settings.System.canWrite(context)

    fun read(): SystemBrightnessState = SystemBrightnessState(
        level = (Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128) / MAX).coerceIn(0f, 1f),
        automatic = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
    )

    /** Muda quando o brilho muda por qualquer meio (controle do sistema, sensor, esta central). */
    val state: Flow<SystemBrightnessState> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(read())
            }
        }
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, observer)
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE), false, observer)
        trySend(read())
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()

    /** Define o brilho (e desliga o automático). Retorna false sem a permissão. */
    fun setLevel(level: Float): Boolean = write {
        Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, (level * MAX).roundToInt().coerceIn(1, MAX.toInt()))
    }

    fun setAutomatic(automatic: Boolean): Boolean = write {
        Settings.System.putInt(
            resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
            if (automatic) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
    }

    private inline fun write(block: () -> Unit): Boolean {
        if (!canWrite()) return false
        return try {
            block()
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private companion object {
        const val MAX = 255f
    }
}
