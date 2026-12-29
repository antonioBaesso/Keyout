package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

data class ControlledApp(val packageName: String, val label: String, val suspended: Boolean)

/** Como o Keyout bloqueia os apps. */
enum class ControlMode {
    Off,

    /**
     * Sem Device Owner: o Keyout cobre o app bloqueado com a tela de senha. Quem usa o aparelho consegue
     * desligar isso, forçando a parada, tirando as permissões ou desinstalando.
     */
    Basic,

    /** O próprio Android suspende os apps e protege o Keyout. */
    DeviceOwner,
}

data class DeviceControlStatus(
    val mode: ControlMode,
    val uninstallBlocked: Boolean = false,
    val apps: List<ControlledApp> = emptyList(),
)

/**
 * Controle do dispositivo. As operações de desinstalação e de monitoramento lançam [SecurityException] se o Keyout
 * não for o Device Owner. Na proteção básica, "suspenso" é o app que o Keyout deve cobrir.
 */
interface DeviceController {
    suspend fun status(): DeviceControlStatus

    suspend fun mode(): ControlMode

    /** Liga ou desliga a proteção básica. Desligar também esquece os apps suspensos nela. */
    suspend fun setBasic(enabled: Boolean)

    /** Com o Device Owner ativo, suspende de verdade o que a proteção básica cobria e a desliga. */
    suspend fun adoptBasic()

    suspend fun isUninstallBlocked(): Boolean

    /**
     * Todos os pacotes suspensos visíveis ao Keyout, inclusive os que não aparecem em [status] e os
     * suspensos por outro app (o Bem-estar digital, por exemplo), que o Keyout não consegue reativar.
     */
    suspend fun suspendedPackages(): Set<String>

    /** Quais destes pacotes estão suspensos agora. */
    suspend fun suspendedAmong(packages: Set<String>): Set<String>

    /** Devolve os pacotes que o sistema se recusou a alterar. */
    suspend fun setSuspended(packages: Set<String>, suspended: Boolean): Set<String>

    /** Bloqueia ou libera a desinstalação do próprio Keyout. */
    suspend fun setUninstallBlocked(blocked: Boolean)

    /** Se [setMonitoringPolicies] está em vigor. */
    suspend fun hasMonitoringPolicies(): Boolean

    /**
     * Impede que o Keyout seja parado à força e que a data e a hora sejam alteradas, mantém visível a notificação do monitoramento e explica o
     * bloqueio no aviso do sistema. Com false, desfaz tudo.
     */
    suspend fun setMonitoringPolicies(enabled: Boolean)

    /** Se [setEscapesBlocked] está em vigor. */
    suspend fun areEscapesBlocked(): Boolean

    /**
     * Impede criar usuários, trocar de usuário (inclusive para o convidado) e ligar em modo seguro: a suspensão só vale
     * no usuário principal, e o Keyout não roda no modo seguro. Bloquear também volta ao usuário principal. Com false,
     * desfaz tudo.
     */
    suspend fun setEscapesBlocked(blocked: Boolean)

    /** Só deve ser chamado por [RemoveDeviceControl], depois de desfazer as políticas. */
    suspend fun clearDeviceOwner()
}
