package br.com.antoniobaesso.keyout.feature.limits.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class SystemUsageSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : UsageSource {
    private val usageStats = context.getSystemService(UsageStatsManager::class.java)
    private val appOps = context.getSystemService(AppOpsManager::class.java)

    override suspend fun hasAccess(): Boolean = withContext(Dispatchers.IO) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    override suspend fun events(fromMs: Long, toMs: Long): List<UsageEvent> = withContext(Dispatchers.IO) {
        // Null com o usuário ainda bloqueado, logo depois de ligar.
        val events: UsageEvents? = usageStats.queryEvents(fromMs, toMs)
        val event = UsageEvents.Event()
        buildList {
            while (events != null && events.getNextEvent(event)) {
                val kind = event.kind() ?: continue
                add(UsageEvent(event.timeStamp, kind, event.packageName.orEmpty(), event.className.orEmpty()))
            }
        }
    }

    private fun UsageEvents.Event.kind(): UsageEvent.Kind? = when (eventType) {
        // Aviso do Android ao tocar em um app suspenso pelo Device Owner. O nome da classe não é API
        // pública: se mudar, a tela de senha ainda abre pela notificação do Keyout.
        UsageEvents.Event.ACTIVITY_RESUMED ->
            if (className.orEmpty().endsWith(".ActionDisabledByAdminDialog")) {
                UsageEvent.Kind.BlockedNotice
            } else {
                UsageEvent.Kind.Resumed
            }
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEvent.Kind.Paused
        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEvent.Kind.Stopped
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN,
        UsageEvents.Event.DEVICE_STARTUP,
        -> UsageEvent.Kind.AllClosed
        else -> null
    }
}
