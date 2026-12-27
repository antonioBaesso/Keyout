package br.com.antoniobaesso.keyout.feature.limits.ui

import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import java.time.DayOfWeek

/** Um tempo e os dias em que ele vale. [minutes] é o texto digitado. */
data class DraftTime(val minutes: String, val days: Set<DayOfWeek>) {
    val validMinutes: Int? get() = minutes.toIntOrNull()?.takeIf { it in Limit.MINUTES }
}

/** Limite em edição. Cada dia fica em um tempo só, e um dia sem tempo é livre. [open] é o tempo sendo editado. */
data class LimitDraft(val times: List<DraftTime>, val open: Int = 0) {
    val freeDays: Set<DayOfWeek> get() = Limit.EVERY_DAY - times.flatMap { it.days }.toSet()

    fun withMinutes(minutes: String) = copy(times = times.mapIndexed { i, it -> if (i == open) it.copy(minutes = minutes) else it })

    /** Um dia escolhido aqui sai do tempo em que estava. */
    fun withDays(days: Set<DayOfWeek>) =
        copy(times = times.mapIndexed { i, it -> it.copy(days = if (i == open) days else it.days - days) })

    fun edit(index: Int) = copy(open = index)

    fun add() = LimitDraft(times + DraftTime("", emptySet()), open = times.size)

    /** Os dias do tempo removido ficam livres. */
    fun remove(index: Int) = LimitDraft(times.filterIndexed { i, _ -> i != index }, open = 0)

    /** Null enquanto faltar o tempo ou os dias de algum item. */
    fun toLimit(): Limit? {
        if (times.any { it.validMinutes == null || it.days.isEmpty() }) return null
        return Limit(times.flatMap { time -> time.days.map { it to checkNotNull(time.validMinutes) } }.toMap())
    }

    companion object {
        fun of(limit: Limit?) = LimitDraft(
            limit?.groups()?.map { (minutes, days) -> DraftTime(minutes.toString(), days) }
                ?: listOf(DraftTime("", Limit.EVERY_DAY)),
        )
    }
}
