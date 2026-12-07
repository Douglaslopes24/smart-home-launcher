package br.smarthome.launcher.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import br.smarthome.launcher.MainActivity
import br.smarthome.launcher.R
import br.smarthome.launcher.data.AlertCenter
import br.smarthome.launcher.data.AlertSounds
import br.smarthome.launcher.data.HomeAssistantRepository
import br.smarthome.launcher.data.SettingsRepository
import br.smarthome.launcher.model.Alert
import br.smarthome.launcher.model.AlertPriority
import br.smarthome.launcher.model.AlertSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Leva cada alerta novo ao usuário: com a central na tela, toca o som (o alerta aparece na
 * própria tela); fora dela, publica uma notificação no canal da prioridade — e, nos críticos,
 * abre a central por cima de outros apps quando o Android permite (tela cheia).
 */
class AlertNotifier(
    private val context: Context,
    private val scope: CoroutineScope,
    private val alerts: AlertCenter,
    private val sounds: AlertSounds,
    private val homeAssistant: HomeAssistantRepository,
    private val settingsRepository: SettingsRepository,
    private val visible: StateFlow<Boolean>,
) {
    private val manager = NotificationManagerCompat.from(context)
    private var soundingId: String? = null

    private val settings: AlertSettings get() = settingsRepository.settings.value?.alerts ?: AlertSettings()

    fun start() {
        createChannels(context)
        scope.launch {
            alerts.arrivals.collect { alert ->
                if (visible.value) {
                    sounds.play(settings.soundFor(alert))
                    soundingId = alert.id
                } else {
                    notify(alert)
                }
            }
        }
        scope.launch {
            alerts.removed.collect { id ->
                manager.cancel(TAG, id.hashCode())
                if (id == soundingId) {
                    sounds.stop()
                    soundingId = null
                }
            }
        }
        // De volta à central: os alertas estão na tela, as notificações viram repetição.
        scope.launch {
            visible.collect { shown ->
                if (shown) alerts.active.value.forEach { manager.cancel(TAG, it.alert.id.hashCode()) }
            }
        }
    }

    private suspend fun notify(alert: Alert) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val open = PendingIntent.getActivity(
            context, alert.id.hashCode(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val channel = when (alert.priority) {
            AlertPriority.LOW -> CHANNEL_LOW
            AlertPriority.NORMAL -> CHANNEL_NORMAL
            AlertPriority.HIGH -> CHANNEL_HIGH
            AlertPriority.CRITICAL -> CHANNEL_CRITICAL
        }
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.title.ifBlank { "Home Assistant" })
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setWhen(alert.receivedAt)
            .setCategory(if (alert.priority == AlertPriority.CRITICAL) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_EVENT)
            .setPriority(
                when (alert.priority) {
                    AlertPriority.LOW -> NotificationCompat.PRIORITY_LOW
                    AlertPriority.NORMAL -> NotificationCompat.PRIORITY_DEFAULT
                    else -> NotificationCompat.PRIORITY_HIGH
                },
            )
        alert.color?.let { builder.setColor(it.toInt()) }
        alert.actions.take(3).forEachIndexed { index, action ->
            builder.addAction(0, action.title, AlertActionReceiver.pendingIntent(context, alert.id, index))
        }
        if (alert.priority == AlertPriority.CRITICAL && manager.canUseFullScreenIntent()) {
            builder.setFullScreenIntent(open, true)
        }
        val imagePath = alert.image ?: alert.camera?.let { "/api/camera_proxy/$it" }
        if (imagePath != null) {
            withTimeoutOrNull(5_000) { homeAssistant.fetchImage(imagePath, 1024) }?.let { picture ->
                builder.setLargeIcon(picture).setStyle(NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(alert.message))
            }
        }
        try {
            manager.notify(TAG, alert.id.hashCode(), builder.build())
        } catch (e: SecurityException) {
            // Permissão retirada entre a checagem e a publicação.
        }
    }

    companion object {
        private const val TAG = "alerta"
        const val CHANNEL_LOW = "alertas_baixa"
        const val CHANNEL_NORMAL = "alertas"
        const val CHANNEL_HIGH = "alertas_importantes"
        const val CHANNEL_CRITICAL = "alertas_criticos"
        const val CHANNEL_CONNECTION = "conexao"

        /** Canais criados uma vez; depois o usuário ajusta som e vibração de cada um no Android. */
        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannels(
                listOf(
                    NotificationChannel(CHANNEL_LOW, "Alertas de baixa prioridade", NotificationManager.IMPORTANCE_LOW),
                    NotificationChannel(CHANNEL_NORMAL, "Alertas", NotificationManager.IMPORTANCE_DEFAULT),
                    NotificationChannel(CHANNEL_HIGH, "Alertas importantes", NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(CHANNEL_CRITICAL, "Alertas críticos", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Segurança, alarme e emergências"
                        setSound(
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                        )
                    },
                    NotificationChannel(CHANNEL_CONNECTION, "Conexão em segundo plano", NotificationManager.IMPORTANCE_MIN).apply {
                        description = "Aviso fixo enquanto a central mantém a conexão para alertas"
                        setShowBadge(false)
                    },
                ),
            )
        }
    }
}
