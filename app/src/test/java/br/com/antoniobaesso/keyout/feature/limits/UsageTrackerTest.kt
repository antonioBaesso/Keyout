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
    fun `janela flutuante e o app em pausa que continua visivel`() {
        tracker.add(listOf(event(start, Kind.Resumed, "video"), event(start + 1000, Kind.Paused, "video")))
        assertEquals(emptySet<String>(), tracker.floating(start + 3999)) // ainda pode estar só sendo coberto
        assertEquals(setOf("video"), tracker.floating(start + 4000))

        tracker.add(listOf(event(start + 5000, Kind.Resumed, "video")))
        assertEquals(emptySet<String>(), tracker.floating(start + 9000))
        tracker.add(listOf(event(start + 9500, Kind.Paused, "video"), event(start + 9900, Kind.Stopped, "video")))
        assertEquals(emptySet<String>(), tracker.floating(start + 20_000))
    }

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

    private val settled = UsageTracker.NOTICE_SETTLE_MS

    @Test
    fun `o aviso de bloqueio e entregue uma vez e so depois de fechado`() {
        tracker.add(listOf(event(start, Kind.BlockedNoticeShown)))
        assertFalse(tracker.takeNotice(start + 5000))

        tracker.add(listOf(event(start + 6000, Kind.BlockedNoticeClosed)))
        assertFalse(tracker.takeNotice(start + 6000 + settled - 1))
        assertTrue(tracker.takeNotice(start + 6000 + settled))
        assertFalse(tracker.takeNotice(start + 9000))
    }

    @Test
    fun `girar a tela com o aviso aberto nao conta como fechar`() {
        tracker.add(listOf(event(start, Kind.BlockedNoticeShown), event(start + 1000, Kind.BlockedNoticeClosed)))
        assertFalse(tracker.takeNotice(start + 1050)) // conferência entre fechar e reabrir
        tracker.add(listOf(event(start + 1100, Kind.BlockedNoticeShown)))
        assertFalse(tracker.takeNotice(start + 5000))
    }

    @Test
    fun `apagar a tela com o aviso aberto nao conta como fechar`() {
        tracker.add(listOf(event(start + 1000, Kind.BlockedNoticeClosed), event(start + 1100, Kind.AllClosed)))
        assertFalse(tracker.takeNotice(start + 5000))
        tracker.add(listOf(event(start + 6000, Kind.AllClosed), event(start + 6100, Kind.BlockedNoticeClosed)))
        assertFalse(tracker.takeNotice(start + 9000))
    }

    @Test
    fun `aviso anterior a mudanca de hora nao e entregue de novo`() {
        val closed = event(start + 1000, Kind.BlockedNoticeClosed)
        tracker.add(listOf(closed))
        assertTrue(tracker.takeNotice(start + 2000))
        val restarted = tracker.restart(day(1), start + 2000, emptyMap())
        restarted.add(listOf(closed))
        assertFalse(restarted.takeNotice(start + 5000))
    }
}
