package br.smarthome.launcher.feature.settings.ha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.LabeledTextField
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.PillButton
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow
import br.smarthome.launcher.ha.HaDiscoveredServer
import br.smarthome.launcher.ha.HaPairing
import br.smarthome.launcher.ha.HaUrl

/** Resultado do último pareamento, para mostrar abaixo do botão. */
data class PairingFeedback(val success: Boolean, val message: String)

/**
 * Conexão pela integração Smart Home Launcher (HACS): escolher o servidor encontrado na rede
 * (ou digitar), digitar o código mostrado no Home Assistant e pronto — sem copiar token.
 */
@Composable
fun IntegrationPairingSection(
    discovered: List<HaDiscoveredServer>,
    address: String,
    onAddressChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    namePlaceholder: String,
    pairing: Boolean,
    feedback: PairingFeedback?,
    onPair: () -> Unit,
) {
    val c = LauncherTheme.colors
    val addressInvalid = address.isNotBlank() && HaUrl.normalize(address) == null
    val codeComplete = HaPairing.normalizeCode(code) != null
    val canPair = !pairing && !addressInvalid && HaUrl.normalize(address) != null && codeComplete

    SettingsGroup("Conectar pela integração (recomendado)") {
        Text(
            "Com a integração Smart Home Launcher instalada pelo HACS, esta central recebe um acesso só dela, " +
                "sem copiar token. No Home Assistant, abra Configurações → Dispositivos e serviços → " +
                "Smart Home Launcher → Configurar e digite aqui o código que aparecer.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        if (discovered.isEmpty()) {
            Text(
                "Procurando o Home Assistant nesta rede… Se não aparecer (rede de convidados, VLAN, multicast bloqueado), digite o endereço.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        } else {
            discovered.forEach { server ->
                val selected = HaUrl.normalize(address) == server.baseUrl
                SettingsRow(
                    title = server.name,
                    subtitle = listOfNotNull(server.baseUrl, server.version?.let { "Home Assistant $it" }).joinToString(" · "),
                    icon = Icons.Filled.Router,
                    onClick = { onAddressChange(server.baseUrl) },
                    showChevron = false,
                    trailing = if (selected) {
                        { Icon(Icons.Filled.CheckCircle, "Selecionado", tint = c.success, modifier = Modifier.size(22.dp)) }
                    } else {
                        null
                    },
                )
                RowDivider()
            }
        }
        LabeledTextField(
            "Endereço do Home Assistant", address, onAddressChange,
            placeholder = "http://192.168.0.10:8123", keyboardType = KeyboardType.Uri,
            isError = addressInvalid,
            supportingText = if (addressInvalid) "Endereço inválido" else "Local ou remoto; o outro é preenchido pelo próprio Home Assistant.",
        )
        LabeledTextField(
            "Código de pareamento", code, { onCodeChange(it.uppercase().take(12)) },
            placeholder = "ABCD-EFGH", keyboardType = KeyboardType.Ascii,
            supportingText = "8 letras e números · vale 10 minutos e uma única vez.",
        )
        LabeledTextField(
            "Nome desta central", name, onNameChange,
            placeholder = namePlaceholder,
            supportingText = "Aparece como dispositivo no Home Assistant e é o nome usado nos alvos dos alertas.",
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton("Conectar", onClick = onPair, icon = Icons.Filled.Link, enabled = canPair)
            if (pairing) CircularProgressIndicator(Modifier.size(22.dp), color = c.accent, strokeWidth = 2.dp)
        }
        feedback?.let {
            Text(
                it.message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (it.success) c.success else c.danger,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            )
        }
    }
}
