package br.smarthome.launcher.alerts

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import br.smarthome.launcher.LauncherApplication
import kotlinx.coroutines.launch

/** Botões das notificações de alerta (executa o mesmo que o botão na tela). */
class AlertActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val index = intent.getIntExtra(EXTRA_ACTION, -1)
        val container = (context.applicationContext as LauncherApplication).container
        val alert = container.alertCenter.active.value.firstOrNull { it.alert.id == id }?.alert
            ?: container.alertCenter.history.value.firstOrNull { it.alert.id == id }?.alert
            ?: return
        val action = alert.actions.getOrNull(index) ?: return
        val pending = goAsync()
        container.appScope.launch {
            try {
                container.alertCenter.runAction(alert, action)
                    .onFailure { Log.w("Alertas", "Botão \"${action.title}\" falhou", it) }
                if (action.dismiss || action.open != null) {
                    androidx.core.app.NotificationManagerCompat.from(context).cancel("alerta", id.hashCode())
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "alerta"
        private const val EXTRA_ACTION = "botao"

        fun pendingIntent(context: Context, alertId: String, index: Int): PendingIntent = PendingIntent.getBroadcast(
            context, (alertId + index).hashCode(),
            Intent(context, AlertActionReceiver::class.java).putExtra(EXTRA_ID, alertId).putExtra(EXTRA_ACTION, index),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
