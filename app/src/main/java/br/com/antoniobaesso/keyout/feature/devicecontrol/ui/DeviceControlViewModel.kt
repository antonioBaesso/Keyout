package br.com.antoniobaesso.keyout.feature.devicecontrol.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceControlStatus
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemovalResult
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DeviceControlMessage {
    data class Refused(val app: String) : DeviceControlMessage
    data class ExitBlocked(val packages: Set<String>) : DeviceControlMessage
    data object ExitUninstallBlocked : DeviceControlMessage
    data object UninstallNotConfirmed : DeviceControlMessage
    data object WrongPassword : DeviceControlMessage
    data class Wait(val remainingMs: Long) : DeviceControlMessage
    data object Failed : DeviceControlMessage
    data object Removed : DeviceControlMessage
}

data class DeviceControlUiState(
    val status: DeviceControlStatus? = null,
    val working: Boolean = false,
    val confirmingRemoval: Boolean = false,
    val message: DeviceControlMessage? = null,
)

@HiltViewModel
class DeviceControlViewModel @Inject constructor(
    private val controller: DeviceController,
    private val removeDeviceControl: RemoveDeviceControl,
) : ViewModel() {
    private val _state = MutableStateFlow(DeviceControlUiState())
    val state = _state.asStateFlow()

    fun refresh() = run { null }

    fun setSuspended(app: ControlledApp, suspended: Boolean) = run {
        val refused = controller.setSuspended(setOf(app.packageName), suspended)
        if (refused.isEmpty()) null else DeviceControlMessage.Refused(app.label)
    }

    fun setUninstallBlocked(blocked: Boolean) = run {
        controller.setUninstallBlocked(blocked)
        if (controller.isUninstallBlocked() == blocked) null else DeviceControlMessage.UninstallNotConfirmed
    }

    fun askRemoval() = _state.update { it.copy(confirmingRemoval = true) }

    fun cancelRemoval() = _state.update { it.copy(confirmingRemoval = false) }

    fun confirmRemoval(password: String) {
        if (!_state.value.confirmingRemoval || _state.value.working) return
        cancelRemoval()
        run {
            when (val result = removeDeviceControl(password)) {
                RemovalResult.Removed -> DeviceControlMessage.Removed
                RemovalResult.WrongPassword -> DeviceControlMessage.WrongPassword
                is RemovalResult.Wait -> DeviceControlMessage.Wait(result.remainingMs)
                RemovalResult.UninstallStillBlocked -> DeviceControlMessage.ExitUninstallBlocked
                is RemovalResult.AppsStillSuspended -> DeviceControlMessage.ExitBlocked(result.packages)
            }
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    /** Executa uma operação por vez e sempre relê o estado real do sistema no final. */
    private fun run(operation: suspend () -> DeviceControlMessage?) {
        if (_state.value.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            val message = attempt(operation) { DeviceControlMessage.Failed }
            val status = attempt({ controller.status() }) { null }
            _state.update {
                it.copy(
                    status = status ?: it.status,
                    working = false,
                    message = message ?: if (status == null) DeviceControlMessage.Failed else it.message,
                )
            }
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T, onError: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: RuntimeException) {
        onError()
    }
}
