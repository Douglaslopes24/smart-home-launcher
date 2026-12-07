package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.util.Locale

enum class TickPrecision { MINUTE, SECOND, FRAME }

/** Fonte da hora. Substituível em testes e pré-visualizações para resultados determinísticos. */
fun interface TimeSource {
    fun now(): ZonedDateTime
}

val LocalTimeSource = staticCompositionLocalOf { TimeSource { ZonedDateTime.now() } }

/**
 * Hora atual, atualizada exatamente na virada do minuto/segundo. Para de atualizar quando o
 * launcher não está visível — nada de acordar a CPU a cada segundo com outro app na frente.
 */
@Composable
fun rememberNow(precision: TickPrecision): State<ZonedDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val source = LocalTimeSource.current
    return produceState(source.now(), precision, lifecycle, source) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = source.now()
                when (precision) {
                    TickPrecision.FRAME -> withFrameMillis { }
                    TickPrecision.SECOND -> delay(1000 - System.currentTimeMillis() % 1000 + 2)
                    TickPrecision.MINUTE -> delay(60_000 - System.currentTimeMillis() % 60_000 + 2)
                }
            }
        }
    }
}

/**
 * Idioma da interface. O Android mantém o locale padrão do processo igual ao da configuração
 * (inclusive com idioma por app no Android 13+); ler a configuração aqui só serve para
 * recompor quando o usuário troca o idioma.
 */
@Composable
fun currentLocale(): Locale {
    LocalConfiguration.current
    return Locale.getDefault()
}
