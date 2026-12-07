package br.smarthome.launcher.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.model.PinPolicy
import kotlinx.coroutines.delay

/**
 * Teclado numérico de PIN. Os dígitos aparecem como pontos; "OK" envia (a partir de 4 dígitos).
 * O que foi digitado é apagado a cada envio e sempre que [attempt] muda.
 */
@Composable
fun PinPad(
    title: String,
    subtitle: String?,
    error: String?,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    attempt: Int = 0,
    enabled: Boolean = true,
    onCancel: (() -> Unit)? = null,
) {
    val c = LauncherTheme.colors
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(attempt) { pin = "" }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).background(c.accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Lock, null, tint = c.accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = c.text, textAlign = TextAlign.Center)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)) }
        Row(
            Modifier.padding(vertical = 18.dp).height(16.dp).semantics { contentDescription = "${pin.length} dígitos" },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(maxOf(PinPolicy.MIN_LENGTH, pin.length)) { i ->
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i < pin.length) c.text else c.text.copy(alpha = 0.12f))
                        .border(1.dp, c.text.copy(alpha = 0.25f), CircleShape),
                )
            }
        }
        Text(
            error ?: " ", style = MaterialTheme.typography.bodySmall, color = c.danger, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 10.dp).widthIn(max = 280.dp),
        )
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))
        Column(Modifier.alpha(if (enabled) 1f else 0.4f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { key ->
                        val isOk = key == "OK"
                        val canPress = enabled && when (key) {
                            "⌫" -> pin.isNotEmpty()
                            "OK" -> pin.length >= PinPolicy.MIN_LENGTH
                            else -> pin.length < PinPolicy.MAX_LENGTH
                        }
                        Box(
                            Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (isOk && canPress) c.accent else c.text.copy(alpha = 0.08f))
                                .clickable(enabled = canPress, onClickLabel = if (key == "⌫") "Apagar" else if (isOk) "Confirmar" else key) {
                                    when (key) {
                                        "⌫" -> pin = pin.dropLast(1)
                                        "OK" -> {
                                            val entered = pin
                                            pin = ""
                                            onSubmit(entered)
                                        }
                                        else -> pin += key
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            when (key) {
                                "⌫" -> Icon(Icons.AutoMirrored.Filled.Backspace, "Apagar", tint = c.text)
                                "OK" -> Icon(Icons.Filled.Check, "Confirmar", tint = if (canPress) c.onAccent else c.textMuted)
                                else -> Text(key, style = MaterialTheme.typography.headlineSmall, color = c.text)
                            }
                        }
                    }
                }
            }
        }
        if (onCancel != null) {
            PillButton("Cancelar", onClick = onCancel, style = PillStyle.OUTLINE, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

/** [PinPad] por cima da tela, num cartão. Tocar fora cancela. */
@Composable
fun PinDialog(
    title: String,
    subtitle: String?,
    error: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    attempt: Int = 0,
    enabled: Boolean = true,
) {
    val c = LauncherTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.7f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            Modifier.padding(16.dp).widthIn(max = 380.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
            backgroundAlpha = 1f,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PinPad(title, subtitle, error, onSubmit, attempt = attempt, enabled = enabled, onCancel = onDismiss)
            }
        }
    }
}

/** Contagem regressiva em segundos até [untilMillis] (para mensagens de espera). */
@Composable
fun rememberSecondsLeft(untilMillis: Long): Int {
    var left by remember(untilMillis) { mutableStateOf(((untilMillis - System.currentTimeMillis()) / 1000).toInt().coerceAtLeast(0)) }
    LaunchedEffect(untilMillis) {
        while (left > 0) {
            delay(1000)
            left = ((untilMillis - System.currentTimeMillis()) / 1000).toInt().coerceAtLeast(0)
        }
    }
    return left
}
