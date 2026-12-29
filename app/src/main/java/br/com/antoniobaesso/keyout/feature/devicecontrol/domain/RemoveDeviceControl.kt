package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

import br.com.antoniobaesso.keyout.feature.guardian.domain.AuthResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianAuth
import javax.inject.Inject

sealed interface RemovalResult {
    data object Removed : RemovalResult
    data object WrongPassword : RemovalResult
    data class Wait(val remainingMs: Long) : RemovalResult
    data class AppsStillSuspended(val packages: Set<String>) : RemovalResult
    data object UninstallStillBlocked : RemovalResult
}

/**
 * Saída de emergência, protegida pela senha do responsável. Desfaz as
 * políticas, conferindo as que prenderiam o aparelho (suspensão e desinstalação), antes de remover o Device Owner, porque
 * depois disso o Keyout não tem mais permissão para desfazer o que tiver sobrado.
 */
class RemoveDeviceControl @Inject constructor(
    private val controller: DeviceController,
    private val auth: GuardianAuth,
    private val lock: PolicyLock,
) {
    suspend operator fun invoke(password: String): RemovalResult {
        when (val result = auth.verify(password)) {
            AuthResult.Ok -> Unit
            AuthResult.Wrong -> return RemovalResult.WrongPassword
            is AuthResult.Wait -> return RemovalResult.Wait(result.remainingMs)
        }

        // Sem a trava, o monitoramento poderia suspender um app de novo logo antes de o controle acabar.
        return lock.withLock { undoPolicies() }.also { lock.notifyChange() }
    }

    private suspend fun undoPolicies(): RemovalResult {
        if (controller.mode() == ControlMode.Basic) {
            controller.setBasic(false)
            return RemovalResult.Removed
        }
        val suspended = controller.suspendedPackages()
        // Vale a resposta do sistema: um app suspenso também por terceiros continua suspenso, e isso
        // não pode prender o responsável no modo Device Owner.
        val refused = if (suspended.isEmpty()) emptySet() else controller.setSuspended(suspended, false)
        if (refused.isNotEmpty()) return RemovalResult.AppsStillSuspended(refused)

        controller.setUninstallBlocked(false)
        if (controller.isUninstallBlocked()) return RemovalResult.UninstallStillBlocked

        controller.setMonitoringPolicies(false)
        controller.setEscapesBlocked(false)
        controller.clearDeviceOwner()
        return RemovalResult.Removed
    }
}
