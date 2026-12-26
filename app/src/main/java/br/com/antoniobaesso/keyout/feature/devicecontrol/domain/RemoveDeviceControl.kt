package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

import javax.inject.Inject

sealed interface RemovalResult {
    data object Removed : RemovalResult
    data class AppsStillSuspended(val packages: Set<String>) : RemovalResult
    data object UninstallStillBlocked : RemovalResult
}

/**
 * Saída de emergência. Desfaz e confere cada política antes de remover o Device Owner, porque
 * depois disso o Keyout não tem mais permissão para desfazer o que tiver sobrado.
 */
class RemoveDeviceControl @Inject constructor(private val controller: DeviceController) {
    suspend operator fun invoke(): RemovalResult {
        val suspended = controller.suspendedPackages()
        // Vale a resposta do sistema: um app suspenso também por terceiros continua suspenso, e isso
        // não pode prender o responsável no modo Device Owner.
        val refused = if (suspended.isEmpty()) emptySet() else controller.setSuspended(suspended, false)
        if (refused.isNotEmpty()) return RemovalResult.AppsStillSuspended(refused)

        controller.setUninstallBlocked(false)
        if (controller.isUninstallBlocked()) return RemovalResult.UninstallStillBlocked

        controller.clearDeviceOwner()
        return RemovalResult.Removed
    }
}
