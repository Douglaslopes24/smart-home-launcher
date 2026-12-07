package br.smarthome.launcher.data

import br.smarthome.launcher.model.PinHasher
import br.smarthome.launcher.model.PinPolicy
import br.smarthome.launcher.model.ProtectedAction
import br.smarthome.launcher.model.SecuritySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PinCheck {
    data object Ok : PinCheck
    data class Wrong(val attemptsBeforeWait: Int) : PinCheck
    data class Wait(val untilMillis: Long) : PinCheck
}

/**
 * PIN, modo bloqueado e liberação temporária. O PIN só existe como hash, no cofre cifrado; os
 * erros seguidos e a espera também ficam no cofre — fechar o app não zera a contagem.
 */
class SecurityRepository(
    private val secrets: SecretStore,
    private val settingsRepository: SettingsRepository,
    scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _hasPin = MutableStateFlow(secrets.contains(KEY_PIN))
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    val settings: StateFlow<SecuritySettings> = settingsRepository.settings
        .map { it?.security ?: SecuritySettings() }
        .stateIn(scope, SharingStarted.Eagerly, settingsRepository.settings.value?.security ?: SecuritySettings())

    private val _sessionUntil = MutableStateFlow(0L)

    /** Até quando as ações protegidas estão liberadas (depois do PIN certo). */
    val sessionUntil: StateFlow<Long> = _sessionUntil.asStateFlow()

    private val mutex = Mutex()

    fun needsPin(action: ProtectedAction): Boolean =
        settings.value.needsPin(action, _hasPin.value, clock() < _sessionUntil.value)

    suspend fun verify(pin: String): PinCheck = mutex.withLock {
        withContext(Dispatchers.IO) {
            val now = clock()
            val (failures, until) = readFailures()
            if (now < until) return@withContext PinCheck.Wait(until)
            val stored = secrets.get(KEY_PIN) ?: return@withContext PinCheck.Ok
            if (PinHasher.verify(pin, stored)) {
                secrets.put(KEY_FAILURES, null)
                _sessionUntil.value = now + SecuritySettings.SESSION_MILLIS
                PinCheck.Ok
            } else {
                val count = failures + 1
                val wait = PinPolicy.waitAfter(count)
                secrets.put(KEY_FAILURES, "$count:${if (wait > 0) now + wait else 0}")
                if (wait > 0) PinCheck.Wait(now + wait) else PinCheck.Wrong(PinPolicy.FREE_ATTEMPTS - count)
            }
        }
    }

    suspend fun setPin(pin: String) {
        require(PinPolicy.isValid(pin)) { "PIN deve ter de ${PinPolicy.MIN_LENGTH} a ${PinPolicy.MAX_LENGTH} dígitos" }
        withContext(Dispatchers.Default) { PinHasher.create(pin) }.let { hash ->
            withContext(Dispatchers.IO) {
                secrets.put(KEY_PIN, hash)
                secrets.put(KEY_FAILURES, null)
            }
        }
        _hasPin.value = true
    }

    /** Sem PIN, não há bloqueio: desliga o modo bloqueado e a fixação junto. */
    suspend fun removePin() {
        withContext(Dispatchers.IO) {
            secrets.put(KEY_PIN, null)
            secrets.put(KEY_FAILURES, null)
        }
        _hasPin.value = false
        update { it.copy(locked = false) }
    }

    /** "Bloquear tela": liga o modo bloqueado e encerra a liberação temporária. */
    suspend fun lockNow() {
        if (!_hasPin.value) return
        _sessionUntil.value = 0
        update { it.copy(locked = true) }
    }

    /** "Liberar tela" (chamar depois do PIN certo). */
    suspend fun unlock() = update { it.copy(locked = false) }

    suspend fun update(transform: (SecuritySettings) -> SecuritySettings) {
        settingsRepository.update { s ->
            val next = transform(s.security)
            s.copy(security = if (!_hasPin.value) next.copy(locked = false) else next)
        }
    }

    private fun readFailures(): Pair<Int, Long> {
        val parts = secrets.get(KEY_FAILURES)?.split(':') ?: return 0 to 0L
        return (parts.getOrNull(0)?.toIntOrNull() ?: 0) to (parts.getOrNull(1)?.toLongOrNull() ?: 0L)
    }

    private companion object {
        const val KEY_PIN = "pin"
        const val KEY_FAILURES = "pin_failures"
    }
}
