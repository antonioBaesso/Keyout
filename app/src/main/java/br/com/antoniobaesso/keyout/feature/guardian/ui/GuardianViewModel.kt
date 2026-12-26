package br.com.antoniobaesso.keyout.feature.guardian.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.antoniobaesso.keyout.feature.guardian.domain.AuthResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianAuth
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecordDamagedException
import br.com.antoniobaesso.keyout.feature.guardian.domain.PendingCredentials
import br.com.antoniobaesso.keyout.feature.guardian.domain.ResetResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.Secret
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface GuardianScreen {
    data object Loading : GuardianScreen
    data object Create : GuardianScreen
    data class ShowCode(val code: Secret) : GuardianScreen
    data object Locked : GuardianScreen
    data object Recover : GuardianScreen
    data object Unlocked : GuardianScreen
    data class Failed(val damaged: Boolean) : GuardianScreen
}

enum class GuardianError { TooShort, Mismatch, WrongPassword, WrongCode }

data class GuardianUiState(
    val screen: GuardianScreen = GuardianScreen.Loading,
    val working: Boolean = false,
    val error: GuardianError? = null,
    val waitMs: Long = 0,
)

/** O desbloqueio vive só aqui: sobrevive à rotação e se perde com o processo. */
@HiltViewModel
class GuardianViewModel @Inject constructor(private val auth: GuardianAuth) : ViewModel() {
    private val _state = MutableStateFlow(GuardianUiState())
    val state = _state.asStateFlow()

    private var pending: PendingCredentials? = null
    private var operation: Job? = null
    private var countdown: Job? = null

    fun onAppShown() {
        if (_state.value.screen == GuardianScreen.Loading) load()
    }

    /** Cancela a verificação em curso, para um acerto tardio não desbloquear o app em segundo plano. */
    fun onAppHidden() {
        operation?.cancel()
        operation = null
        pending = null
        show(GuardianScreen.Loading)
    }

    fun load() = run {
        if (auth.isConfigured()) showWithWait(GuardianScreen.Locked) else show(GuardianScreen.Create)
    }

    fun create(password: String, confirmation: String) {
        if (!accepts(password, confirmation)) return
        run { showCode(auth.prepareSetup(password)) }
    }

    fun unlock(password: String) = run {
        when (auth.verify(password)) {
            AuthResult.Ok -> show(GuardianScreen.Unlocked)
            AuthResult.Wrong -> show(GuardianScreen.Locked, GuardianError.WrongPassword)
            is AuthResult.Wait -> showWithWait(GuardianScreen.Locked)
        }
    }

    fun openRecovery() = run { showWithWait(GuardianScreen.Recover) }

    fun closeRecovery() = run { showWithWait(GuardianScreen.Locked) }

    fun recover(code: String, newPassword: String, confirmation: String) {
        if (!accepts(newPassword, confirmation)) return
        run {
            when (val result = auth.prepareReset(code, newPassword)) {
                is ResetResult.Ready -> showCode(result.pending)
                ResetResult.WrongCode -> show(GuardianScreen.Recover, GuardianError.WrongCode)
                is ResetResult.Wait -> showWithWait(GuardianScreen.Recover)
            }
        }
    }

    fun confirmCode() {
        val credentials = pending ?: return
        run {
            // O responsável já guardou o código novo: sair do app agora não pode descartar a gravação.
            withContext(NonCancellable) { auth.confirm(credentials) }
            currentCoroutineContext().ensureActive()
            pending = null
            show(GuardianScreen.Unlocked)
        }
    }

    private fun accepts(password: String, confirmation: String): Boolean {
        val error = when {
            password.length < GuardianAuth.MIN_PASSWORD_LENGTH -> GuardianError.TooShort
            password != confirmation -> GuardianError.Mismatch
            else -> null
        }
        _state.update { it.copy(error = error) }
        return error == null
    }

    private fun showCode(credentials: PendingCredentials) {
        pending = credentials
        show(GuardianScreen.ShowCode(credentials.recoveryCode))
    }

    private fun show(screen: GuardianScreen, error: GuardianError? = null) {
        countdown?.cancel()
        _state.value = GuardianUiState(screen, error = error)
    }

    /** Mostra a tela e atualiza a espera a cada segundo, sempre perguntando ao domínio. */
    private suspend fun showWithWait(screen: GuardianScreen) {
        val remaining: suspend () -> Long =
            if (screen == GuardianScreen.Recover) auth::recoveryWaitMs else auth::passwordWaitMs
        val first = remaining()
        show(screen)
        _state.update { it.copy(waitMs = first) }
        if (first == 0L) return
        countdown = viewModelScope.launch {
            guarded {
                var wait = first
                while (wait > 0) {
                    delay(wait.coerceAtMost(TICK_MS))
                    wait = remaining()
                    _state.update { it.copy(waitMs = wait) }
                }
            }
        }
    }

    /** Executa uma operação por vez. */
    private fun run(block: suspend () -> Unit) {
        if (operation?.isActive == true) return
        _state.update { it.copy(working = true, error = null) }
        operation = viewModelScope.launch { guarded(block) }
    }

    private suspend fun guarded(block: suspend () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        pending = null
        show(GuardianScreen.Failed(damaged = e is GuardianRecordDamagedException))
    }

    private companion object {
        const val TICK_MS = 1000L
    }
}
