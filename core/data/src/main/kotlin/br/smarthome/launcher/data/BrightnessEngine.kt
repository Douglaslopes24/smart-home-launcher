package br.smarthome.launcher.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import br.smarthome.launcher.model.BrightnessDecision
import br.smarthome.launcher.model.BrightnessInputs
import br.smarthome.launcher.model.BrightnessRules
import br.smarthome.launcher.model.DisplaySettings
import br.smarthome.launcher.model.EffectiveDisplay
import br.smarthome.launcher.model.SmartBrightnessSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalTime
import kotlin.math.abs

/**
 * Brilho inteligente: avalia as regras do usuário com hora, entidades do HA, sensor de luz,
 * bateria e economia de energia, e entrega o brilho/modo que a janela da central deve usar.
 *
 * Só trabalha enquanto alguém observa [effective] (a central na tela): o sensor de luz e os
 * cálculos param com o app fora da tela.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BrightnessEngine(
    context: Context,
    scope: CoroutineScope,
    settingsRepository: SettingsRepository,
    homeAssistant: HomeAssistantRepository,
    deviceStatus: DeviceStatusMonitor,
) {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    val hasLightSensor: Boolean get() = lightSensor != null

    private val rules: Flow<SmartBrightnessSettings> =
        settingsRepository.settings.map { it?.brightness ?: SmartBrightnessSettings() }.distinctUntilChanged()

    private val display: Flow<DisplaySettings> =
        settingsRepository.settings.map { it?.display ?: DisplaySettings() }.distinctUntilChanged()

    /** Lux suavizado (média móvel), só enquanto observado. null sem sensor ou antes da 1ª leitura. */
    val ambientLux: StateFlow<Float?> = callbackFlow<Float?> {
        val sensor = lightSensor
        if (sensor == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        var smoothed: Float? = null
        var lastSent = -1f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values.firstOrNull() ?: return
                val s = smoothed?.let { it + (lux - it) * 0.25f } ?: lux
                smoothed = s
                // Só avisa mudanças que importam (evita recalcular a cada flutuação).
                if (lastSent < 0 || abs(s - lastSent) > maxOf(2f, lastSent * 0.1f)) {
                    lastSent = s
                    trySend(s)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        awaitClose { sensorManager.unregisterListener(listener) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** Minuto do dia, emitido na virada de cada minuto. */
    private val minuteOfDay: Flow<Int> = flow {
        while (true) {
            val now = LocalTime.now()
            emit(now.hour * 60 + now.minute)
            delay((60 - now.second) * 1000L - now.nano / 1_000_000 + 5)
        }
    }.distinctUntilChanged()

    private val inputs: Flow<BrightnessInputs> = rules.flatMapLatest { r ->
        val ids = r.entityIds
        val entityStates = if (ids.isEmpty()) flowOf(emptyMap()) else homeAssistant.entities
            .map { all -> ids.mapNotNull { id -> all[id]?.let { id to it.state } }.toMap() }
            .distinctUntilChanged()
        val lux = if (r.usesAmbient) ambientLux else flowOf(null)
        combine(minuteOfDay, entityStates, lux, deviceStatus.battery, deviceStatus.powerSave) { minute, states, l, battery, powerSave ->
            BrightnessInputs(minute, states, l, battery?.percent, battery?.charging ?: false, powerSave)
        }
    }

    val decision: StateFlow<BrightnessDecision?> = combine(rules, inputs) { r, i -> BrightnessRules.evaluate(r, i) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    private val override = MutableStateFlow<Pair<String, Float>?>(null)
    private val awakeUntil = MutableStateFlow(0L)

    /** Acende a tela escura por [seconds] segundos. */
    fun wake(seconds: Int) {
        awakeUntil.value = System.currentTimeMillis() + seconds * 1000L
    }

    /**
     * Ajuste manual feito com uma regra ativa: vale até outra regra entrar.
     * Retorna false se não há regra ativa (aí vale o brilho manual normal).
     */
    fun overrideCurrentRule(level: Float): Boolean {
        val rule = decision.value?.rule ?: return false
        override.value = rule.id to level
        return true
    }

    private val awake: Flow<Boolean> = awakeUntil.flatMapLatest { until ->
        flow {
            val left = until - System.currentTimeMillis()
            if (left > 0) {
                emit(true)
                delay(left)
            }
            emit(false)
        }
    }

    val effective: StateFlow<EffectiveDisplay> = combine(display, decision, awake, override) { d, dec, isAwake, ov ->
        // Outra regra entrou: o ajuste manual feito na anterior é esquecido.
        if (ov != null && ov.first != dec?.rule?.id) override.value = null
        val manual = ov?.takeIf { it.first == dec?.rule?.id }?.second
        BrightnessRules.effective(d, dec, isAwake, manual)
    }.distinctUntilChanged().stateIn(scope, SharingStarted.WhileSubscribed(5_000), EffectiveDisplay(null, false, false, null))
}
