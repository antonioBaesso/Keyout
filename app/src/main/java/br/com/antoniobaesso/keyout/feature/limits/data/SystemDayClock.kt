package br.com.antoniobaesso.keyout.feature.limits.data

import android.os.SystemClock
import br.com.antoniobaesso.keyout.feature.limits.domain.Day
import br.com.antoniobaesso.keyout.feature.limits.domain.DayClock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

class SystemDayClock @Inject constructor() : DayClock {
    override fun wallMs() = System.currentTimeMillis()

    override fun elapsedMs() = SystemClock.elapsedRealtime()

    override fun dayOf(wallMs: Long): Day {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(wallMs).atZone(zone).toLocalDate()
        return Day(
            name = date.toString(),
            startMs = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            endMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            weekday = date.dayOfWeek,
        )
    }
}
