package br.smarthome.launcher.alerts

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import br.smarthome.launcher.MainActivity
import br.smarthome.launcher.R

/**
 * Serviço em primeiro plano que só existe para o Android não pausar o processo: a conexão com
 * o Home Assistant (e os alertas) continuam funcionando com outro app na frente. Mostra uma
 * notificação fixa — exigência do Android para esse tipo de serviço. Opcional, nas configurações.
 */
class AlertConnectionService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AlertNotifier.createChannels(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, AlertNotifier.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Recebendo alertas do Home Assistant")
            .setContentText("A central mantém a conexão aberta com outros apps na frente.")
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        return START_STICKY
    }

    companion object {
        private const val NOTIFICATION_ID = 1001

        /** Só funciona com a central visível (o Android barra iniciar daqui em segundo plano). */
        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, AlertConnectionService::class.java))
            true
        } catch (e: IllegalStateException) {
            Log.w("Alertas", "Serviço de conexão não iniciado agora", e)
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AlertConnectionService::class.java))
        }
    }
}
