package br.com.antoniobaesso.keyout.feature.limits.data

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Nomes dos apps que aparecem no histórico. */
interface AppNames {
    /** Só apps com ícone, sem o launcher nem o próprio Keyout: o resto é parte do sistema. */
    suspend fun find(packages: Collection<String>): Map<String, String>
}

class LauncherAppNames @Inject constructor(@param:ApplicationContext private val context: Context) : AppNames {
    override suspend fun find(packages: Collection<String>): Map<String, String> = withContext(Dispatchers.IO) {
        val packageManager = context.packageManager
        fun appsWith(category: String) =
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
                .map { it.activityInfo.applicationInfo }
        // Configurações também responde como launcher reserva em alguns aparelhos: vale o launcher de verdade.
        val home = packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            ?.activityInfo?.packageName
        appsWith(Intent.CATEGORY_LAUNCHER)
            .filter { it.packageName in packages && it.packageName != home && it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .associate { it.packageName to it.loadLabel(packageManager).toString() }
    }
}
