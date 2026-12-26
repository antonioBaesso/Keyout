package br.com.antoniobaesso.keyout.feature.devicecontrol.data

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import br.com.antoniobaesso.keyout.AdminReceiver
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceControlStatus
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class DevicePolicyController @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DeviceController {
    private val policyManager = context.getSystemService(DevicePolicyManager::class.java)
    private val packageManager = context.packageManager
    private val admin = ComponentName(context, AdminReceiver::class.java)

    override suspend fun status(): DeviceControlStatus = withContext(Dispatchers.IO) {
        if (!policyManager.isDeviceOwnerApp(context.packageName)) {
            return@withContext DeviceControlStatus(isDeviceOwner = false)
        }
        DeviceControlStatus(
            isDeviceOwner = true,
            uninstallBlocked = policyManager.isUninstallBlocked(admin, context.packageName),
            apps = launcherApps(),
        )
    }

    override suspend fun isUninstallBlocked(): Boolean = withContext(Dispatchers.IO) {
        policyManager.isUninstallBlocked(admin, context.packageName)
    }

    override suspend fun suspendedPackages(): Set<String> = withContext(Dispatchers.IO) {
        packageManager.getInstalledApplications(0)
            .map { it.packageName }
            .filter(::isSuspended)
            .toSet()
    }

    override suspend fun setSuspended(packages: Set<String>, suspended: Boolean): Set<String> =
        withContext(Dispatchers.IO) {
            // Só a suspensão é recusada aqui: reativar precisa funcionar para qualquer app.
            val refused = if (suspended) packages intersect protectedPackages() else emptySet()
            val allowed = packages - refused
            if (allowed.isEmpty()) return@withContext refused
            refused + policyManager.setPackagesSuspended(admin, allowed.toTypedArray(), suspended)
        }

    override suspend fun setUninstallBlocked(blocked: Boolean) = withContext(Dispatchers.IO) {
        policyManager.setUninstallBlocked(admin, context.packageName, blocked)
    }

    // Obsoleto e sem substituto: é a única forma de sair do modo Device Owner sem restaurar o aparelho.
    @Suppress("DEPRECATION")
    override suspend fun clearDeviceOwner() = withContext(Dispatchers.IO) {
        policyManager.clearDeviceOwnerApp(context.packageName)
    }

    private fun launcherApps(): List<ControlledApp> {
        val protected = protectedPackages()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filterNot { it.packageName in protected }
            .map {
                ControlledApp(
                    packageName = it.packageName,
                    label = it.loadLabel(packageManager).toString(),
                    suspended = isSuspended(it.packageName),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun isSuspended(packageName: String): Boolean = try {
        policyManager.isPackageSuspended(admin, packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        false // desinstalado durante a consulta
    }

    /** Keyout, launcher, telefone e chamadas de emergência nunca podem ser suspensos. */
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
            telecom?.defaultDialerPackage,
            telecom?.systemDialerPackage,
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
        )
    }
}
