package br.smarthome.launcher.designsystem

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val DAY = 24 * 60

/** "HH:MM" de um minuto do dia. */
fun hhmm(minute: Int): String {
    val m = Math.floorMod(minute, DAY)
    return "%02d:%02d".format(m / 60, m % 60)
}

/** Linha com um horário e botões −/+ ([step] minutos, dando a volta na meia-noite). */
@Composable
fun TimeStepper(title: String, minute: Int, step: Int = 30, onChange: (Int) -> Unit) {
    val c = LauncherTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
        IconCircleButton(Icons.Filled.Remove, "$title $step minutos antes", { onChange(Math.floorMod(minute - step, DAY)) }, size = 36.dp)
        Text(
            hhmm(minute), style = MaterialTheme.typography.titleMedium, color = c.text, textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.width(72.dp).padding(horizontal = 8.dp),
        )
        IconCircleButton(Icons.Filled.Add, "$title $step minutos depois", { onChange(Math.floorMod(minute + step, DAY)) }, size = 36.dp)
    }
}
