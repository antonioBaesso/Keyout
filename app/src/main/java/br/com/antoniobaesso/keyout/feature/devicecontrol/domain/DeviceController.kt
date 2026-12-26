package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

data class ControlledApp(val packageName: String, val label: String, val suspended: Boolean)

data class DeviceControlStatus(
    val isDeviceOwner: Boolean,
    val uninstallBlocked: Boolean = false,
    val apps: List<ControlledApp> = emptyList(),
)

/** Políticas do dispositivo. As operações lançam [SecurityException] se o Keyout não for o Device Owner. */
interface DeviceController {
    suspend fun status(): DeviceControlStatus

    suspend fun isUninstallBlocked(): Boolean

    /**
     * Todos os pacotes suspensos visíveis ao Keyout, inclusive os que não aparecem em [status] e os
     * suspensos por outro app (o Bem-estar digital, por exemplo), que o Keyout não consegue reativar.
     */
    suspend fun suspendedPackages(): Set<String>

    /** Devolve os pacotes que o sistema se recusou a alterar. */
    suspend fun setSuspended(packages: Set<String>, suspended: Boolean): Set<String>

    /** Bloqueia ou libera a desinstalação do próprio Keyout. */
    suspend fun setUninstallBlocked(blocked: Boolean)

    /** Só deve ser chamado por [RemoveDeviceControl], depois de desfazer as políticas. */
    suspend fun clearDeviceOwner()
}
