package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.limits.domain.GrantResult
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface BlockMessage {
    data object WrongPassword : BlockMessage
    data class Wait(val remainingMs: Long) : BlockMessage
    data object NotPossible : BlockMessage
    data object Failed : BlockMessage
}

data class BlockUiState(
    val blocked: List<String> = emptyList(),
    val selected: String? = null,
    /** App aberto que o responsável suspendeu, e não o tempo. Só na proteção básica. */
    val suspended: String? = null,
    val hasUsageAccess: Boolean = true,
    val working: Boolean = false,
    val message: BlockMessage? = null,
    /** App liberado agora, que já pode ser aberto. */
    val released: String? = null,
)

@HiltViewModel
class BlockViewModel @Inject constructor(private val enforcer: LimitEnforcer) : ViewModel() {
    private val local = MutableStateFlow(BlockUiState())
    private val opened = MutableStateFlow<String?>(null)
    val state = combine(local, opened, enforcer.status) { state, opened, status ->
        val blocked = status.blocked.sorted()
        state.copy(
            blocked = blocked,
            selected = choose(state.selected, blocked),
            suspended = opened?.takeIf { it in status.suspendedByHand },
            hasUsageAccess = status.hasUsageAccess || status.mode != ControlMode.DeviceOwner,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BlockUiState())

    /** Chamado a cada abertura da tela. [packageName] é null quando não se sabe qual app foi tocado. */
    fun open(packageName: String?) {
        opened.value = packageName
        local.update { it.copy(selected = packageName, message = null, released = null) }
        attempt { enforcer.check() }
    }

    fun select(packageName: String) = local.update { it.copy(selected = packageName, message = null) }

    fun grant(password: String, minutes: Int) {
        val packageName = choose(local.value.selected, enforcer.status.value.blocked) ?: return
        attempt {
            val result = enforcer.grant(password, packageName, minutes)
            local.update {
                when (result) {
                    GrantResult.Granted -> it.copy(released = packageName)
                    GrantResult.WrongPassword -> it.copy(message = BlockMessage.WrongPassword)
                    is GrantResult.Wait -> it.copy(message = BlockMessage.Wait(result.remainingMs))
                    GrantResult.NotPossible -> it.copy(message = BlockMessage.NotPossible)
                }
            }
        }
    }

    /** O Android não informa qual app foi tocado: com um só bloqueado não há dúvida. */
    private fun choose(selected: String?, blocked: Collection<String>) =
        selected?.takeIf { it in blocked } ?: blocked.singleOrNull()

    private fun attempt(block: suspend () -> Unit) {
        if (local.value.working) return
        local.update { it.copy(working = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                local.update { it.copy(message = BlockMessage.Failed) }
            }
            local.update { it.copy(working = false) }
        }
    }
}
