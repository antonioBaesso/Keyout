package br.com.antoniobaesso.keyout.feature.limits

import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY

class LimitDraftTest {
    private val week = Limit(mapOf(MONDAY to 120, TUESDAY to 60, WEDNESDAY to 120, THURSDAY to 60, FRIDAY to 180))

    @Test
    fun `um tempo diferente para cada grupo de dias`() {
        val draft = LimitDraft.of(null)
            .withMinutes("120").withDays(setOf(MONDAY, WEDNESDAY))
            .add().withMinutes("60").withDays(setOf(TUESDAY, THURSDAY))
            .add().withMinutes("180").withDays(setOf(FRIDAY))

        assertEquals(week, draft.toLimit())
        assertEquals(Limit.WEEKEND, draft.freeDays)
    }

    @Test
    fun `abrir um limite existente mostra os mesmos grupos`() {
        val draft = LimitDraft.of(week)
        assertEquals(listOf("120", "60", "180"), draft.times.map { it.minutes })
        assertEquals(week, draft.toLimit())
    }

    @Test
    fun `escolher um dia tira ele do outro tempo`() {
        val draft = LimitDraft.of(Limit(60)).add().withMinutes("30").withDays(setOf(MONDAY))
        assertEquals(Limit.EVERY_DAY - MONDAY, draft.times[0].days)
        assertEquals(30, draft.toLimit()!!.minutes[MONDAY])
        assertEquals(60, draft.toLimit()!!.minutes[TUESDAY])
    }

    @Test
    fun `sem tempo ou sem dias nao da para salvar`() {
        assertNull(LimitDraft.of(null).toLimit())
        assertNull(LimitDraft.of(null).withMinutes("1441").toLimit())
        assertNull(LimitDraft.of(Limit(60)).withDays(emptySet()).toLimit())
        assertNull(LimitDraft.of(Limit(60)).add().withMinutes("30").toLimit())
    }

    @Test
    fun `remover um tempo deixa os dias dele livres`() {
        val draft = LimitDraft.of(week).remove(2)
        assertEquals(Limit.WEEKEND + FRIDAY, draft.freeDays)
        assertEquals(week.minutes - FRIDAY, draft.toLimit()!!.minutes)
    }
}
