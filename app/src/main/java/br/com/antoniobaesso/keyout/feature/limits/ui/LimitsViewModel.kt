package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitsStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LimitsUiState(
    val status: LimitsStatus = LimitsStatus(),
    /** App cujo limite está sendo editado. */
    val editing: String? = null,
    /** Fica aqui, e não na tela, para sobreviver ao bloqueio do Keyout e nunca passar para outro app. */
    val draft: LimitDraft = LimitDraft.of(null),
    val working: Boolean = false,
    val failed: Boolean = false,
)

@HiltViewModel
class LimitsViewModel @Inject constructor(private val enforcer: LimitEnforcer) : ViewModel() {
    private val local = MutableStateFlow(LimitsUiState())
    val state = combine(local, enforcer.status) { state, status -> state.copy(status = status) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LimitsUiState())

    fun refresh() = run { enforcer.check() }

    fun edit(packageName: String) {
        val draft = LimitDraft.of(enforcer.status.value.apps[packageName]?.limit)
        local.update { it.copy(editing = packageName, draft = draft, failed = false) }
    }

    fun changeDraft(draft: LimitDraft) = local.update { it.copy(draft = draft) }

    fun closeEditor() = local.update { it.copy(editing = null) }

    /** Com null, remove o limite. [onSaved] só é chamado se a mudança foi gravada. */
    fun save(limit: Limit?, onSaved: () -> Unit) {
        val packageName = local.value.editing ?: return
        run {
            enforcer.setLimit(packageName, limit)
            closeEditor()
            onSaved()
        }
    }

    /** Remove o limite direto da lista, sem abrir o editor. */
    fun remove(packageName: String, onRemoved: () -> Unit) = run {
        enforcer.setLimit(packageName, null)
        onRemoved()
    }

    private fun run(block: suspend () -> Unit) {
        if (local.value.working) return
        local.update { it.copy(working = true, failed = false) }
        viewModelScope.launch {
            val failed = try {
                block()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                true
            }
            local.update { it.copy(working = false, failed = failed) }
        }
    }
}
