package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceControlStatus
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController

/** Simula o sistema e registra a ordem das chamadas que alteram políticas. */
class FakeDeviceController(
    var owner: Boolean = true,
    var blocked: Boolean = false,
    val suspended: MutableSet<String> = mutableSetOf(),
) : DeviceController {
    val calls = mutableListOf<String>()
    var refuses: Set<String> = emptySet()
    var suspendedByOthers: Set<String> = emptySet()
    var ignoresUnblock = false
    var ignoresBlock = false
    var failure: RuntimeException? = null
    var statusFailure: RuntimeException? = null

    override suspend fun status(): DeviceControlStatus {
        statusFailure?.let { throw it }
        val apps = listOf("a", "b").map { ControlledApp(it, it.uppercase(), it in suspended) }
        return DeviceControlStatus(mode(), blocked, if (mode() != ControlMode.Off) apps else emptyList())
    }

    var monitoring = false

    var basic = false

    override suspend fun mode() = when {
        owner -> ControlMode.DeviceOwner
        basic -> ControlMode.Basic
        else -> ControlMode.Off
    }

    override suspend fun adoptBasic() {
        if (basic) calls += "adopt"
        basic = false
    }

    override suspend fun setBasic(enabled: Boolean) {
        failure?.let { throw it }
        calls += if (enabled) "basic" else "unbasic"
        basic = enabled
        suspended.clear()
    }

    override suspend fun suspendedAmong(packages: Set<String>): Set<String> = packages intersect suspended

    var monitoringFailure: RuntimeException? = null

    /** Chamado no meio da operação, para simular outra tarefa rodando junto. */
    var duringUnblock: suspend () -> Unit = {}

    override suspend fun hasMonitoringPolicies(): Boolean = monitoring

    override suspend fun setMonitoringPolicies(enabled: Boolean) {
        (monitoringFailure ?: failure)?.let { throw it }
        calls += if (enabled) "monitor" else "unmonitor"
        monitoring = enabled
    }

    var escapesBlocked = false
    var escapesFailure: RuntimeException? = null

    override suspend fun areEscapesBlocked(): Boolean = escapesBlocked

    override suspend fun setEscapesBlocked(blocked: Boolean) {
        (escapesFailure ?: failure)?.let { throw it }
        calls += if (blocked) "close escapes" else "open escapes"
        escapesBlocked = blocked
    }

    override suspend fun isUninstallBlocked(): Boolean = blocked

    override suspend fun suspendedPackages(): Set<String> = suspended + suspendedByOthers

    override suspend fun setSuspended(packages: Set<String>, suspended: Boolean): Set<String> {
        failure?.let { throw it }
        calls += if (suspended) "suspend" else "unsuspend"
        val changed = packages - refuses
        if (suspended) this.suspended += changed else this.suspended -= changed
        return packages intersect refuses
    }

    override suspend fun setUninstallBlocked(blocked: Boolean) {
        failure?.let { throw it }
        calls += if (blocked) "block" else "unblock"
        duringUnblock()
        if (if (blocked) !ignoresBlock else !ignoresUnblock) this.blocked = blocked
    }

    override suspend fun clearDeviceOwner() {
        failure?.let { throw it }
        calls += "clear"
        owner = false
    }
}
