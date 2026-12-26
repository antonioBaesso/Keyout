package br.com.antoniobaesso.keyout.feature.limits

import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent.Kind
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageTrackerTest {
    private val start = day(1).startMs
    private val tracker = UsageTracker(day(1))

    @Test
    fun `soma o tempo aberto inclusive o que ainda esta em curso`() {
        tracker.add(
            listOf(
                event(start + 1000, Kind.Resumed, "a"),
                event(start + 3000, Kind.Paused, "a"),
                event(start + 3100, Kind.Resumed, "b"),
                event(start + 3500, Kind.Stopped, "a"),
            ),
        )

        assertEquals(mapOf("a" to 2500L, "b" to 6900L), tracker.usedMs(start + 10_000))
        assertEquals(setOf("b"), tracker.open)
    }

    @Test
    fun `em pausa mas visivel continua contando ate parar`() {
        tracker.add(listOf(event(start, Kind.Resumed, "video"), event(start + 1000, Kind.Paused, "video")))
        assertEquals(5000L, tracker.usedMs(start + 5000)["video"])

        tracker.add(listOf(event(start + 6000, Kind.Stopped, "video")))
        assertEquals(6000L, tracker.usedMs(start + 9000)["video"])
    }

    @Test
    fun `trocar de tela no mesmo app nao interrompe a contagem`() {
        tracker.add(
            listOf(
                event(start, Kind.Resumed, "a"),
                event(start + 1000, Kind.Paused, "a"),
                event(start + 1010, Kind.Resumed, "a"), // outra cópia da mesma tela
                event(start + 1500, Kind.Stopped, "a"),
            ),
        )

        assertEquals(4000L, tracker.usedMs(start + 4000)["a"])
    }

    @Test
    fun `app que trava em uso para de contar`() {
        tracker.add(listOf(event(start, Kind.Resumed, "a"), event(start + 3000, Kind.Stopped, "a")))
        assertEquals(3000L, tracker.usedMs(start + 60_000)["a"])

        // Também depois de uma pausa curta, como um aviso por cima.
        tracker.add(
            listOf(
                event(start + 70_000, Kind.Resumed, "b"),
                event(start + 71_000, Kind.Paused, "b"),
                event(start + 72_000, Kind.Resumed, "b"),
                event(start + 90_000, Kind.Stopped, "b"),
            ),
        )
        assertEquals(20_000L, tracker.usedMs(start + 200_000)["b"])
    }

    @Test
    fun `apagar a tela encerra tudo`() {
        tracker.add(listOf(event(start, Kind.Resumed, "a"), event(start + 2000, Kind.AllClosed)))

        assertEquals(2000L, tracker.usedMs(start + 60_000)["a"])
        assertTrue(tracker.open.isEmpty())
    }

    @Test
    fun `conta so a parte dentro do dia`() {
        tracker.add(listOf(event(start - 5000, Kind.Resumed, "a")))
        assertEquals(3000L, tracker.usedMs(start + 3000)["a"])

        tracker.add(listOf(event(day(1).endMs + 9000, Kind.AllClosed)))
        assertEquals(DAY_MS, tracker.usedMs(day(1).endMs + 9000)["a"])
    }

    @Test
    fun `reler a mesma janela nao conta duas vezes`() {
        val window = listOf(event(start, Kind.Resumed, "a"), event(start + 1000, Kind.AllClosed))
        tracker.add(window)
        tracker.add(window + event(start + 2000, Kind.Resumed, "a"))

        assertEquals(1000L + 3000L, tracker.usedMs(start + 5000)["a"])
    }

    @Test
    fun `o aviso de bloqueio e entregue uma vez`() {
        tracker.add(listOf(event(start, Kind.BlockedNotice)))

        assertTrue(tracker.takeNotice())
        assertFalse(tracker.takeNotice())
    }
}
