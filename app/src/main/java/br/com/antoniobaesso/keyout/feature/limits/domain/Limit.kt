package br.com.antoniobaesso.keyout.feature.limits.domain

import java.time.DayOfWeek

/** Minutos por dia de um app. Em um dia que não está em [minutes] ele fica livre e o uso não conta para o limite. */
data class Limit(val minutes: Map<DayOfWeek, Int>) {
    init {
        require(minutes.isNotEmpty()) { "O limite precisa valer em algum dia" }
        require(minutes.values.all { it in MINUTES }) { "Minutos fora do intervalo" }
    }

    /** O mesmo tempo em todos os [days]. */
    constructor(minutes: Int, days: Set<DayOfWeek> = EVERY_DAY) : this(days.associateWith { minutes })

    /** Dias agrupados pelo tempo, na ordem da semana. */
    fun groups(): List<Pair<Int, Set<DayOfWeek>>> =
        minutes.keys.sorted().groupBy { minutes.getValue(it) }.map { (time, days) -> time to days.toSet() }

    companion object {
        val MINUTES = 1..24 * 60
        val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()
        val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        val WEEKDAYS: Set<DayOfWeek> = EVERY_DAY - WEEKEND
    }
}
