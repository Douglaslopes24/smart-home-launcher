package br.smarthome.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import br.smarthome.launcher.model.AlertSound

/**
 * Som dos alertas com a central na tela, usando os sons escolhidos no próprio Android
 * (notificação e alarme). O de alarme repete até o alerta sair da tela (Android 9+).
 * Com o app em segundo plano, quem toca é o canal de notificação.
 */
class AlertSounds(private val context: Context) {

    private var current: Ringtone? = null

    fun play(sound: AlertSound) {
        stop()
        val (type, usage) = when (sound) {
            AlertSound.NONE -> return
            AlertSound.DEFAULT -> RingtoneManager.TYPE_NOTIFICATION to AudioAttributes.USAGE_NOTIFICATION_EVENT
            AlertSound.ALARM -> RingtoneManager.TYPE_ALARM to AudioAttributes.USAGE_ALARM
        }
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, type) ?: RingtoneManager.getDefaultUri(type) ?: return
        val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (sound == AlertSound.ALARM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone.isLooping = true
        runCatching { ringtone.play() }
        current = ringtone
    }

    fun stop() {
        current?.let { runCatching { it.stop() } }
        current = null
    }
}
