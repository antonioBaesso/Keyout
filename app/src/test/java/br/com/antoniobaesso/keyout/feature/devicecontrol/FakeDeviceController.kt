package br.com.antoniobaesso.keyout.feature.devicecontrol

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
        return DeviceControlStatus(owner, blocked, if (owner) apps else emptyList())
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
        if (if (blocked) !ignoresBlock else !ignoresUnblock) this.blocked = blocked
    }

    override suspend fun clearDeviceOwner() {
        failure?.let { throw it }
        calls += "clear"
        owner = false
    }
}
