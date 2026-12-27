package br.com.antoniobaesso.keyout.feature.history.domain

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class AppUse(val packageName: String, val name: String, val usedMs: Long)

/** Uso de um dia, do app mais usado para o menos usado. */
data class DayUse(val apps: List<AppUse>) {
    val totalMs: Long = apps.sumOf { it.usedMs }
}

interface UsageHistory {
    fun today(): LocalDate

    /** Primeiro dia com registro, ou null se ainda não há nenhum. */
    fun firstDay(): Flow<LocalDate?>

    /** Só os dias do mês com uso registrado. Atualiza sozinho enquanto o dia corre. */
    fun month(month: YearMonth): Flow<Map<LocalDate, DayUse>>
}

/** Semanas completas do calendário. Os espaços antes do dia 1 e depois do último dia são null. */
fun weeksOf(month: YearMonth, firstDayOfWeek: DayOfWeek): List<List<LocalDate?>> {
    val before = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = List(before) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return days.chunked(7) { it + List(7 - it.size) { null } }
}
