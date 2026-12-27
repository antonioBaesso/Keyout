package br.com.antoniobaesso.keyout.feature.devicecontrol.data

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.SharedPreferences
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** O modo em vigor agora. O Device Owner tem prioridade sobre a proteção básica. */
fun controlMode(context: Context): ControlMode = when {
    context.getSystemService(DevicePolicyManager::class.java).isDeviceOwnerApp(context.packageName) -> ControlMode.DeviceOwner
    context.basicPreferences().getBoolean(ENABLED, false) -> ControlMode.Basic
    else -> ControlMode.Off
}

/**
 * O que a proteção básica precisa lembrar: se está ligada e quais apps cobrir. O arquivo fica fora do backup: ver
 * backup_rules.xml e data_extraction_rules.xml.
 */
@Singleton
class BasicProtection @Inject constructor(@param:ApplicationContext private val context: Context) {
    val isEnabled: Boolean get() = context.basicPreferences().getBoolean(ENABLED, false)

    val suspended: Set<String> get() = context.basicPreferences().getStringSet(SUSPENDED, null).orEmpty().toSet()

    fun setEnabled(enabled: Boolean) = save {
        clear()
        if (enabled) putBoolean(ENABLED, true)
    }

    @Synchronized
    fun setSuspended(packages: Set<String>, suspended: Boolean) {
        val before = this.suspended
        val after = if (suspended) before + packages else before - packages
        if (after != before) save { putStringSet(SUSPENDED, after) }
    }

    private fun save(change: SharedPreferences.Editor.() -> Unit) {
        check(context.basicPreferences().edit().apply(change).commit()) { "Não foi possível gravar" }
    }
}

private fun Context.basicPreferences() = getSharedPreferences("basic_protection", Context.MODE_PRIVATE)

private const val ENABLED = "enabled"
private const val SUSPENDED = "suspended"
