package br.com.antoniobaesso.keyout.feature.limits

import br.com.antoniobaesso.keyout.feature.limits.domain.Day
import br.com.antoniobaesso.keyout.feature.limits.domain.DayClock
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.SavedUsage
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent.Kind
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageSource

const val MINUTE = 60_000L
const val DAY_MS = 24 * 60 * MINUTE

fun day(number: Long) = Day("dia$number", number * DAY_MS, (number + 1) * DAY_MS)

fun event(timeMs: Long, kind: Kind, app: String = "", screen: String = "Tela") = UsageEvent(timeMs, kind, app, screen)

class FakeLimitsStore : LimitsStore {
    val limits = mutableMapOf<String, Int>()
    val extra = mutableMapOf<String, MutableMap<String, Long>>()
    val usage = mutableMapOf<String, SavedUsage>()
    var usageSaves = 0
    var fails = false
    var usageSaveFails = false

    override suspend fun limits(): Map<String, Int> {
        check(!fails) { "banco" }
        return limits.toMap()
    }

    override suspend fun setLimit(packageName: String, minutes: Int?) {
        if (minutes == null) limits -= packageName else limits[packageName] = minutes
    }

    override suspend fun extraMs(day: String): Map<String, Long> = extra[day].orEmpty().toMap()

    override suspend fun addExtra(day: String, packageName: String, ms: Long) {
        extra.getOrPut(day) { mutableMapOf() }.merge(packageName, ms, Long::plus)
    }

    override suspend fun usage(day: String): SavedUsage? = usage[day]

    override suspend fun saveUsage(day: String, usage: SavedUsage) {
        check(!usageSaveFails) { "disco cheio" }
        this.usage[day] = usage
        usageSaves++
    }
}

class FakeUsageSource : UsageSource {
    val events = mutableListOf<UsageEvent>()
    var access = true

    /** Quando a hora do aparelho muda, o Android desloca os eventos já gravados. */
    fun shift(ms: Long) = events.replaceAll { it.copy(timeMs = it.timeMs + ms) }

    override suspend fun hasAccess() = access

    override suspend fun events(fromMs: Long, toMs: Long) =
        events.filter { it.timeMs in fromMs until toMs }.sortedBy { it.timeMs }
}

/** Começa ao meio-dia do dia 10. */
class FakeDayClock(var wall: Long = 10 * DAY_MS + DAY_MS / 2, var elapsed: Long = 0) : DayClock {
    override fun wallMs() = wall
    override fun elapsedMs() = elapsed
    override fun dayOf(wallMs: Long) = day(wallMs / DAY_MS)

    fun advance(ms: Long) {
        wall += ms
        elapsed += ms
    }
}
