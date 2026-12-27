package br.com.antoniobaesso.keyout.feature.limits.domain

import java.time.DayOfWeek

/** Limite diário de um app. Fora de [days] o app fica livre e o uso não conta para o limite. */
data class Limit(val minutes: Int, val days: Set<DayOfWeek> = EVERY_DAY) {
    init {
        require(days.isNotEmpty()) { "O limite precisa valer em algum dia" }
    }

    companion object {
        val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()
        val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        val WEEKDAYS: Set<DayOfWeek> = EVERY_DAY - WEEKEND
    }
}
