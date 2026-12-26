package br.com.antoniobaesso.keyout.feature.limits.data

import br.com.antoniobaesso.keyout.feature.limits.domain.LimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.SavedUsage
import javax.inject.Inject

class RoomLimitsStore @Inject constructor(private val dao: LimitsDao) : LimitsStore {
    override suspend fun limits() = dao.limits().associate { it.packageName to it.minutes }

    override suspend fun setLimit(packageName: String, minutes: Int?) =
        if (minutes == null) dao.deleteLimit(packageName) else dao.saveLimit(AppLimit(packageName, minutes))

    override suspend fun extraMs(day: String) = dao.extra(day).associate { it.packageName to it.extraMs }

    override suspend fun addExtra(day: String, packageName: String, ms: Long) = dao.addExtra(day, packageName, ms)

    override suspend fun usage(day: String) = dao.measuredUntil(day)?.let { untilMs ->
        SavedUsage(dao.usage(day).associate { it.packageName to it.usedMs }, untilMs)
    }

    override suspend fun saveUsage(day: String, usage: SavedUsage) = dao.saveUsage(
        MeasuredDay(day, usage.untilMs),
        usage.usedMs.map { (packageName, ms) -> DailyUsage(day, packageName, ms) },
    )
}
