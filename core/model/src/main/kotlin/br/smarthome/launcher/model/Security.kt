package br.smarthome.launcher.model

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** O que pode exigir o PIN com o modo bloqueado ligado. */
enum class ProtectedAction(val label: String) {
    SETTINGS("Abrir as configurações"),
    EDIT("Editar a tela"),
    APPS("Abrir apps"),
    SYSTEM("Abrir telas do Android"),
    UNLOCK("Liberar a tela"),
    EXIT("Retornar ao launcher do Android"),
}

/**
 * Modo bloqueado e fixação de tela. O PIN fica no cofre (só o hash), nunca aqui.
 *
 * Sem Device Owner, a fixação é a do Android ("fixar app"): o Android pede confirmação e a
 * pessoa consegue desfazer com gesto/botões. Bloqueio integral só com Device Owner.
 */
@Serializable
data class SecuritySettings(
    /** Modo bloqueado: as ações protegidas pedem o PIN. */
    val locked: Boolean = false,
    val protectApps: Boolean = true,
    val protectSystemScreens: Boolean = true,
    /** Fixar a central na tela enquanto bloqueada (Lock Task Mode). */
    val lockTask: Boolean = false,
    // Com Device Owner: o que continua acessível durante a fixação.
    val lockTaskStatusBar: Boolean = true,
    val lockTaskPowerMenu: Boolean = true,
    val lockTaskNotifications: Boolean = false,
) {
    /**
     * Precisa do PIN agora? Sem PIN definido, nada é protegido. Liberar a tela e sair pedem o PIN
     * mesmo com a liberação temporária ativa ([sessionActive]) — são as ações que desfazem o bloqueio.
     */
    fun needsPin(action: ProtectedAction, hasPin: Boolean, sessionActive: Boolean): Boolean = when {
        !hasPin || !locked -> false
        action == ProtectedAction.UNLOCK || action == ProtectedAction.EXIT -> true
        sessionActive -> false
        action == ProtectedAction.APPS -> protectApps
        action == ProtectedAction.SYSTEM -> protectSystemScreens
        else -> true
    }

    companion object {
        /** Depois do PIN certo, as ações protegidas ficam livres por este tempo. */
        const val SESSION_MILLIS = 5 * 60_000L
    }
}

/** Regras do PIN e da espera após erros. */
object PinPolicy {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    const val FREE_ATTEMPTS = 5
    private const val FIRST_WAIT = 30_000L
    private const val MAX_WAIT = 15 * 60_000L

    fun isValid(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    /** Espera depois de [failures] erros seguidos: nenhuma até 5; depois 30 s, dobrando até 15 min. */
    fun waitAfter(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val doublings = (failures - FREE_ATTEMPTS).coerceAtMost(10)
        return (FIRST_WAIT shl doublings).coerceAtMost(MAX_WAIT)
    }
}

/**
 * Hash do PIN com PBKDF2-HMAC-SHA256 e sal aleatório. Um PIN tem poucas combinações: o que
 * protege de verdade é a espera crescente ([PinPolicy]) e o cofre cifrado onde o hash fica.
 */
object PinHasher {
    private const val ITERATIONS = 60_000
    private const val BITS = 256

    fun create(pin: String, random: SecureRandom = SecureRandom()): String {
        val salt = ByteArray(16).also(random::nextBytes)
        return encode(ITERATIONS, salt, derive(pin, salt, ITERATIONS))
    }

    fun verify(pin: String, encoded: String): Boolean {
        val parts = encoded.split(':')
        if (parts.size != 4 || parts[0] != "v1") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        return MessageDigest.isEqual(derive(pin, salt, iterations), expected)
    }

    private fun encode(iterations: Int, salt: ByteArray, hash: ByteArray) =
        "v1:$iterations:${Base64.getEncoder().encodeToString(salt)}:${Base64.getEncoder().encodeToString(hash)}"

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
