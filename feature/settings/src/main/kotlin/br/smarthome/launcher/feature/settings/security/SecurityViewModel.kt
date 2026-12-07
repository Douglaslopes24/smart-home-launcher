package br.smarthome.launcher.feature.settings.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.smarthome.launcher.data.KioskManager
import br.smarthome.launcher.data.PinCheck
import br.smarthome.launcher.data.SecurityRepository
import br.smarthome.launcher.model.SecuritySettings
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SecurityViewModel(private val security: SecurityRepository, val kiosk: KioskManager) : ViewModel() {

    val settings: StateFlow<SecuritySettings> = security.settings
    val hasPin: StateFlow<Boolean> = security.hasPin

    fun update(transform: (SecuritySettings) -> SecuritySettings) {
        viewModelScope.launch { security.update(transform) }
    }

    suspend fun setPin(pin: String) = security.setPin(pin)

    suspend fun verify(pin: String): PinCheck = security.verify(pin)

    fun removePin() {
        viewModelScope.launch { security.removePin() }
    }

    /** Liga o modo bloqueado já sem a liberação temporária. */
    fun lockNow() {
        viewModelScope.launch { security.lockNow() }
    }

    fun unlock() {
        viewModelScope.launch { security.unlock() }
    }

    fun releaseOwner(): Boolean = kiosk.releaseOwner()
}
