package br.com.antoniobaesso.keyout.feature.devicecontrol.data

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.util.Log
import br.com.antoniobaesso.keyout.AdminReceiver
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceControlStatus
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DevicePolicyController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val basic: BasicProtection,
) : DeviceController {
    private val policyManager = context.getSystemService(DevicePolicyManager::class.java)
    private val packageManager = context.packageManager
    private val admin = ComponentName(context, AdminReceiver::class.java)

    override suspend fun status(): DeviceControlStatus = withContext(Dispatchers.IO) {
        when (val mode = controlMode(context)) {
            ControlMode.Off -> DeviceControlStatus(mode)
            ControlMode.Basic -> DeviceControlStatus(mode, apps = launcherApps())
            ControlMode.DeviceOwner -> DeviceControlStatus(
                mode = mode,
                uninstallBlocked = policyManager.isUninstallBlocked(admin, context.packageName),
                apps = launcherApps(),
            )
        }
    }

    override suspend fun mode(): ControlMode = withContext(Dispatchers.IO) { controlMode(context) }

    override suspend fun setBasic(enabled: Boolean) = withContext(Dispatchers.IO) { basic.setEnabled(enabled) }

    override suspend fun adoptBasic() = withContext(Dispatchers.IO) {
        if (!basic.isEnabled) return@withContext
        setSuspended(basic.suspended, true)
        basic.setEnabled(false)
    }

    override suspend fun isUninstallBlocked(): Boolean = withContext(Dispatchers.IO) {
        policyManager.isUninstallBlocked(admin, context.packageName)
    }

    override suspend fun suspendedPackages(): Set<String> = withContext(Dispatchers.IO) {
        if (!isOwner) return@withContext basicSuspended()
        packageManager.getInstalledApplications(0)
            .map { it.packageName }
            .filter(::isSuspended)
            .toSet()
    }

    override suspend fun suspendedAmong(packages: Set<String>): Set<String> = withContext(Dispatchers.IO) {
        if (isOwner) packages.filter(::isSuspended).toSet() else packages intersect basicSuspended()
    }

    override suspend fun setSuspended(packages: Set<String>, suspended: Boolean): Set<String> =
        withContext(Dispatchers.IO) {
            // Só a suspensão é recusada aqui: reativar precisa funcionar para qualquer app.
            val refused = if (suspended) packages intersect protectedPackages() else emptySet()
            val allowed = packages - refused
            if (allowed.isEmpty()) return@withContext refused
            if (isOwner) {
                refused + policyManager.setPackagesSuspended(admin, allowed.toTypedArray(), suspended)
            } else {
                basic.setSuspended(allowed, suspended)
                refused
            }
        }

    override suspend fun setUninstallBlocked(blocked: Boolean) = withContext(Dispatchers.IO) {
        policyManager.setUninstallBlocked(admin, context.packageName, blocked)
    }

    override suspend fun hasMonitoringPolicies(): Boolean = withContext(Dispatchers.IO) {
        context.packageName in policyManager.getUserControlDisabledPackages(admin) &&
            policyManager.getUserRestrictions(admin).getBoolean(UserManager.DISALLOW_CONFIG_DATE_TIME)
    }

    override suspend fun setMonitoringPolicies(enabled: Boolean) = withContext(Dispatchers.IO) {
        policyManager.setUserControlDisabledPackages(
            admin,
            if (enabled) listOf(context.packageName) else emptyList(),
        )
        // Mudar a data para o dia seguinte zeraria os limites.
        if (enabled) {
            policyManager.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        } else {
            policyManager.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        }
        policyManager.setShortSupportMessage(
            admin,
            if (enabled) context.getString(R.string.blocked_support_message) else null,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            policyManager.setPermissionGrantState(
                admin,
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
                if (enabled) {
                    DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
                } else {
                    DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT
                },
            )
        }
    }

    override suspend fun areEscapesBlocked(): Boolean = withContext(Dispatchers.IO) {
        val active = policyManager.getUserRestrictions(admin)
        ESCAPES.all(active::getBoolean)
    }

    override suspend fun setEscapesBlocked(blocked: Boolean) = withContext(Dispatchers.IO) {
        if (blocked) {
            (ESCAPES - UserManager.DISALLOW_USER_SWITCH).forEach { policyManager.addUserRestriction(admin, it) }
            // Vale para todos: sem voltar antes, quem estivesse em outro usuário ficaria preso nele. Se a volta falhar,
            // a próxima conferência tenta de novo.
            check(policyManager.switchUser(admin, null)) { "Não foi possível voltar ao usuário principal" }
            policyManager.addUserRestriction(admin, UserManager.DISALLOW_USER_SWITCH)
        } else {
            ESCAPES.forEach { policyManager.clearUserRestriction(admin, it) }
        }
    }

    // Obsoleto e sem substituto: é a única forma de sair do modo Device Owner sem restaurar o aparelho.
    @Suppress("DEPRECATION")
    override suspend fun clearDeviceOwner() = withContext(Dispatchers.IO) {
        // Se a proteção básica foi usada antes, ela não pode voltar sozinha. Mas uma falha ao gravar isso não pode
        // prender o responsável no modo Device Owner.
        try {
            basic.setEnabled(false)
        } catch (e: IllegalStateException) {
            Log.w("DevicePolicyController", "A proteção básica não foi apagada", e)
        }
        policyManager.clearDeviceOwnerApp(context.packageName)
    }

    private fun launcherApps(): List<ControlledApp> {
        val protected = protectedPackages()
        val covered = basicSuspended()
        val isSuspended: (String) -> Boolean = if (isOwner) ::isSuspended else covered::contains
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in protected || isSuspended(it.packageName) }
            .map {
                ControlledApp(
                    packageName = it.packageName,
                    label = it.loadLabel(packageManager).toString(),
                    suspended = isSuspended(it.packageName),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private val isOwner get() = policyManager.isDeviceOwnerApp(context.packageName)

    /** Confere de novo os protegidos: um app já suspenso pode ter virado o launcher ou o telefone padrão. */
    private fun basicSuspended(): Set<String> {
        if (controlMode(context) != ControlMode.Basic) return emptySet()
        val stored = basic.suspended
        return if (stored.isEmpty()) stored else stored - protectedPackages()
    }

    private fun isSuspended(packageName: String): Boolean = try {
        policyManager.isPackageSuspended(admin, packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        false // desinstalado durante a consulta
    }

    /**
     * Keyout, launcher, telefone e chamadas de emergência nunca podem ser suspensos. Configurações também não:
     * é ela que mostra o aviso de app bloqueado e onde o responsável devolve o acesso ao uso.
     */
    private fun protectedPackages(): Set<String> {
        val telecom = context.getSystemService(TelecomManager::class.java)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        // Sem launcher padrão, o sistema responde com o seletor ("android"): protege todos eles.
        val launchers = if (launcher == null || launcher == "android") {
            packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
                .map { it.activityInfo.packageName }
        } else {
            listOf(launcher)
        }
        return launchers.toSet() + setOfNotNull(
            context.packageName,
            packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName,
            telecom?.defaultDialerPackage,
            telecom?.systemDialerPackage,
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
        )
    }

    private companion object {
        val ESCAPES = listOf(
            UserManager.DISALLOW_ADD_USER,
            UserManager.DISALLOW_USER_SWITCH,
            UserManager.DISALLOW_SAFE_BOOT,
        )
    }
}
