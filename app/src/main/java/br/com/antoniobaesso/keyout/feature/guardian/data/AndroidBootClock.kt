package br.com.antoniobaesso.keyout.feature.guardian.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootClock
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootTime
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidBootClock @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : BootClock {
    // Sem BOOT_COUNT, o reinício ainda é percebido quando elapsedRealtime volta para trás.
    override fun now() = BootTime(
        elapsedMs = SystemClock.elapsedRealtime(),
        bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1),
    )
}
