package br.smarthome.launcher.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Telas do Android que a central abre quando o sistema não deixa um app mudar algo sozinho. */
enum class SystemScreen {
    INTERNET,
    WIFI,
    BLUETOOTH,
    BATTERY_SAVER,
    DISPLAY,
    DEVICE_INFO,
    /** Permissão "Modificar configurações do sistema" (brilho do aparelho todo). */
    WRITE_SETTINGS,
    /** Escolha do app de tela inicial (para voltar ao launcher do Android). */
    HOME_APP,
    SETTINGS,
}

object SystemScreens {

    /** Abre a tela; se o fabricante não a tiver, cai na tela geral de configurações. */
    fun open(context: Context, screen: SystemScreen): Boolean {
        val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val candidates = when (screen) {
            // Painéis flutuantes do Android 10+, que deixam ligar/desligar sem sair da central.
            SystemScreen.INTERNET -> listOfNotNull(
                if (q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else null,
                Intent(Settings.ACTION_WIRELESS_SETTINGS),
            )
            SystemScreen.WIFI -> listOfNotNull(if (q) Intent(Settings.Panel.ACTION_WIFI) else null, Intent(Settings.ACTION_WIFI_SETTINGS))
            SystemScreen.BLUETOOTH -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            SystemScreen.BATTERY_SAVER -> listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            SystemScreen.DISPLAY -> listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            SystemScreen.DEVICE_INFO -> listOf(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
            SystemScreen.WRITE_SETTINGS -> listOf(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
            SystemScreen.HOME_APP -> listOf(Intent(Settings.ACTION_HOME_SETTINGS))
            SystemScreen.SETTINGS -> emptyList()
        } + Intent(Settings.ACTION_SETTINGS)
        for (intent in candidates) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: ActivityNotFoundException) {
                // tenta a próxima
            } catch (e: SecurityException) {
                // idem
            }
        }
        return false
    }
}
