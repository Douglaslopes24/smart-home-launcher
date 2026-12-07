package br.smarthome.launcher.feature.settings

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.core.content.pm.PackageInfoCompat
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import br.smarthome.launcher.designsystem.RowDivider
import br.smarthome.launcher.designsystem.ScreenScaffold
import br.smarthome.launcher.designsystem.SettingsGroup
import br.smarthome.launcher.designsystem.SettingsRow

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("?")
    }
    val metrics = context.resources.displayMetrics
    ScreenScaffold(title = "Informações do app", onBack = onBack) {
        SettingsGroup("Aplicativo") {
            SettingsRow("Smart Home Launcher", subtitle = "Versão $version")
            RowDivider()
            SettingsRow("Pacote", subtitle = context.packageName)
        }
        SettingsGroup("Aparelho") {
            SettingsRow("Modelo", subtitle = "${Build.MANUFACTURER} ${Build.MODEL}")
            RowDivider()
            SettingsRow("Android", subtitle = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            RowDivider()
            SettingsRow(
                "Tela",
                subtitle = "${metrics.widthPixels} × ${metrics.heightPixels} px · ${metrics.densityDpi} dpi · " +
                    "${(metrics.widthPixels / metrics.density).toInt()} × ${(metrics.heightPixels / metrics.density).toInt()} dp",
            )
        }
    }
}
