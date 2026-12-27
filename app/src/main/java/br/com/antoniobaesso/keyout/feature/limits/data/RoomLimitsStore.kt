package br.com.antoniobaesso.keyout.feature.limits.data

import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.SavedUsage
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomLimitsStore @Inject constructor(
    private val dao: LimitsDao,
    private val names: AppNames,
) : LimitsStore {
    /** Pacotes sem nome já consultados neste processo: são partes do sistema, sem ícone. */
    private val nameless = mutableSetOf<String>()

    override suspend fun limits() = dao.limits().groupBy { it.packageName }.mapValues { (_, days) ->
        Limit(days.associate { DayOfWeek.of(it.weekday) to it.minutes })
    }

    override suspend fun setLimit(packageName: String, limit: Limit?) = if (limit == null) {
        dao.deleteLimit(packageName)
    } else {
        dao.replaceLimit(packageName, limit.minutes.map { (day, minutes) -> DayLimit(packageName, day.value, minutes) })
    }

    override suspend fun extraMs(day: String) = dao.extra(day).associate { it.packageName to it.extraMs }

    override suspend fun addExtra(day: String, packageName: String, ms: Long) = dao.addExtra(day, packageName, ms)

    override suspend fun clearExtra(day: String, packageName: String) = dao.clearExtra(day, packageName)

    override suspend fun usage(day: String) = dao.measuredUntil(day)?.let { untilMs ->
        SavedUsage(dao.usage(day).associate { it.packageName to it.usedMs }, untilMs)
    }

    override suspend fun saveUsage(day: String, usage: SavedUsage) {
        dao.saveUsage(
            MeasuredDay(day, usage.untilMs),
            usage.usedMs.map { (packageName, ms) -> DailyUsage(day, packageName, ms) },
        )
        val unknown = dao.unnamedPackages() - nameless
        if (unknown.isEmpty()) return
        val found = names.find(unknown)
        dao.saveNames(found.map { (packageName, name) -> KnownApp(packageName, name) })
        nameless += unknown - found.keys
    }
}
