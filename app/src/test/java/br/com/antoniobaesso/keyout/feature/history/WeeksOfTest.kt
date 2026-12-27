package br.com.antoniobaesso.keyout.feature.history

import br.com.antoniobaesso.keyout.feature.history.domain.weeksOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WeeksOfTest {
    @Test
    fun `alinha o dia 1 ao dia da semana`() {
        val december = YearMonth.of(2026, 12) // começa numa terça

        val fromSunday = weeksOf(december, DayOfWeek.SUNDAY)
        assertEquals(listOf(null, null, LocalDate.of(2026, 12, 1)), fromSunday.first().take(3))
        val fromMonday = weeksOf(december, DayOfWeek.MONDAY)
        assertEquals(listOf(null, LocalDate.of(2026, 12, 1)), fromMonday.first().take(2))
    }

    @Test
    fun `cada mes tem todos os dias em semanas completas`() {
        (1..12).map { YearMonth.of(2028, it) }.forEach { month ->
            DayOfWeek.entries.forEach { first ->
                val weeks = weeksOf(month, first)
                assertTrue(weeks.all { it.size == 7 })
                assertEquals((1..month.lengthOfMonth()).toList(), weeks.flatten().filterNotNull().map { it.dayOfMonth })
                weeks.forEach { week ->
                    week.forEachIndexed { i, date -> if (date != null) assertEquals(first.plus(i.toLong()), date.dayOfWeek) }
                }
            }
        }
    }

    @Test
    fun `mes que comeca no primeiro dia da semana nao tem espacos antes`() {
        val february = weeksOf(YearMonth.of(2026, 2), DayOfWeek.SUNDAY)

        assertEquals(4, february.size)
        assertEquals(1, february.first().first()?.dayOfMonth)
        assertNull(weeksOf(YearMonth.of(2026, 3), DayOfWeek.SUNDAY).last().last())
    }
}
