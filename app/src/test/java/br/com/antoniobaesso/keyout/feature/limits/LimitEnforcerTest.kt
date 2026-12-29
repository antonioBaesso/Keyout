package br.com.antoniobaesso.keyout.feature.limits

import br.com.antoniobaesso.keyout.feature.devicecontrol.FakeDeviceController
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.PolicyLock
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemovalResult
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import br.com.antoniobaesso.keyout.feature.guardian.PASSWORD
import br.com.antoniobaesso.keyout.feature.guardian.WRONG
import br.com.antoniobaesso.keyout.feature.guardian.setUp
import br.com.antoniobaesso.keyout.feature.guardian.testAuth
import br.com.antoniobaesso.keyout.feature.limits.domain.GrantResult
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent.Kind
import java.time.DayOfWeek
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LimitEnforcerTest {
    private val controller = FakeDeviceController()
    private val store = FakeLimitsStore()
    private val usage = FakeUsageSource()
    private val clock = FakeDayClock()
    private val auth = testAuth()
    private val lock = PolicyLock()
    private val enforcer = newEnforcer()

    private fun newEnforcer() = LimitEnforcer(controller, lock, store, usage, clock, auth)

    private fun open(app: String) = usage.events.add(event(clock.wall, Kind.Resumed, app))

    private fun closeAll() = usage.events.add(event(clock.wall, Kind.AllClosed))

    @Test
    fun `com device owner fecha outros usuarios e modo seguro uma vez, mesmo sem limites`() = runTest {
        enforcer.check()
        enforcer.check()

        assertTrue(controller.escapesBlocked)
        assertEquals(1, controller.calls.count { it == "close escapes" })
    }

    @Test
    fun `sem device owner nao mexe nos usuarios`() = runTest {
        controller.owner = false
        enforcer.check()
        controller.basic = true
        enforcer.check()

        assertFalse(controller.escapesBlocked)
        assertTrue("close escapes" !in controller.calls)
    }

    @Test
    fun `falha ao fechar outros usuarios nao impede bloquear nem gravar o uso`() = runTest {
        controller.escapesFailure = SecurityException()
        enforcer.setLimit("chrome", 10)
        open("chrome")
        clock.advance(10 * MINUTE)

        assertNotNull(enforcer.check().problem)
        assertEquals(setOf("chrome"), controller.suspended)
        assertEquals(10 * MINUTE, store.usage(clock.dayOf(clock.wall).name)?.usedMs?.get("chrome"))

        controller.escapesFailure = null
        assertNull(enforcer.check().problem)
        assertTrue(controller.escapesBlocked)
    }

    @Test
    fun `bloqueia quando o tempo acaba e informa o app interrompido`() = runTest {
        enforcer.setLimit("chrome", 10)
        enforcer.check()
        open("chrome")

        clock.advance(10 * MINUTE - 1)
        val before = enforcer.check()
        assertNull(before.interrupted)
        assertTrue(controller.suspended.isEmpty())
        assertEquals(200, before.nextInMs)

        clock.advance(1)
        assertEquals("chrome", enforcer.check().interrupted)
        assertEquals(setOf("chrome"), controller.suspended)
        assertNull(enforcer.check().interrupted)
    }

    @Test
    fun `apps sem limite sao medidos mas nunca bloqueados`() = runTest {
        enforcer.setLimit("chrome", 1)
        enforcer.check()
        open("mapas")
        clock.advance(60 * MINUTE)
        enforcer.check(saveNow = true)

        assertTrue(controller.suspended.isEmpty())
        assertEquals(60 * MINUTE, store.usage["dia10"]!!.usedMs["mapas"])
    }

    @Test
    fun `limite menor que o uso de hoje bloqueia na hora e remover libera`() = runTest {
        open("chrome")
        clock.advance(30 * MINUTE)
        closeAll()

        enforcer.setLimit("chrome", 20)
        assertEquals(setOf("chrome"), controller.suspended)

        enforcer.setLimit("chrome", null)
        assertTrue(controller.suspended.isEmpty())
        assertFalse(controller.monitoring)
    }

    @Test
    fun `a senha certa libera os minutos pedidos e depois bloqueia de novo`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 10)
        enforcer.check()
        open("chrome")
        clock.advance(25 * MINUTE)
        enforcer.check()
        closeAll()

        assertEquals(GrantResult.Granted, enforcer.grant(PASSWORD, "chrome", 5))
        assertTrue(controller.suspended.isEmpty())

        clock.advance(60 * MINUTE) // tempo parado não gasta os minutos
        open("chrome")
        clock.advance(5 * MINUTE - 1)
        enforcer.check()
        assertTrue(controller.suspended.isEmpty())
        clock.advance(1)
        enforcer.check()
        assertEquals(setOf("chrome"), controller.suspended)
    }

    @Test
    fun `senha errada nao libera e gera espera`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 1)
        enforcer.check()
        open("chrome")
        clock.advance(MINUTE)
        enforcer.check()

        repeat(4) { assertEquals(GrantResult.WrongPassword, enforcer.grant(WRONG, "chrome", 5)) }
        assertEquals(GrantResult.Wait(30_000), enforcer.grant(WRONG, "chrome", 5))
        assertEquals(GrantResult.Wait(30_000), enforcer.grant(PASSWORD, "chrome", 5))
        assertEquals(setOf("chrome"), controller.suspended)
        assertTrue(store.extra.isEmpty())
    }

    @Test
    fun `nao libera app sem limite nem sem acesso ao uso`() = runTest {
        auth.setUp()
        assertEquals(GrantResult.NotPossible, enforcer.grant(PASSWORD, "chrome", 5))
        enforcer.setLimit("chrome", 1)
        usage.access = false
        assertEquals(GrantResult.NotPossible, enforcer.grant(PASSWORD, "chrome", 5))
        assertTrue(store.extra.isEmpty())
    }

    @Test
    fun `a meia-noite zera o uso e o tempo extra`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 10)
        enforcer.check()
        open("chrome")
        clock.advance(10 * MINUTE)
        enforcer.check()
        enforcer.grant(PASSWORD, "chrome", 5)
        clock.advance(5 * MINUTE)
        enforcer.check()
        closeAll()
        assertEquals(setOf("chrome"), controller.suspended)

        clock.advance(DAY_MS / 2)
        val status = enforcer.check().status

        assertTrue(controller.suspended.isEmpty())
        assertEquals(0L, status.apps["chrome"]!!.usedMs)
        assertEquals(10 * MINUTE, status.apps["chrome"]!!.allowedMs)
        assertEquals(15 * MINUTE, store.usage["dia10"]!!.usedMs["chrome"])
    }

    @Test
    fun `uso que atravessa a meia-noite e dividido entre os dias`() = runTest {
        enforcer.setLimit("chrome", 600)
        clock.advance(DAY_MS / 2 - 10 * MINUTE)
        enforcer.check()
        open("chrome")
        clock.advance(13 * MINUTE)
        enforcer.check(saveNow = true)

        assertEquals(10 * MINUTE, store.usage["dia10"]!!.usedMs["chrome"])
        assertEquals(3 * MINUTE, store.usage["dia11"]!!.usedMs["chrome"])
    }

    @Test
    fun `um processo novo continua a contagem e mantem o bloqueio`() = runTest {
        enforcer.setLimit("chrome", 10)
        enforcer.check()
        open("chrome")
        clock.advance(4 * MINUTE)
        enforcer.check()

        val restarted = newEnforcer()
        clock.advance(2 * MINUTE)
        assertEquals(6 * MINUTE, restarted.check().status.apps["chrome"]!!.usedMs)
        clock.advance(4 * MINUTE)
        assertEquals("chrome", restarted.check().interrupted)
    }

    private fun changeClock(ms: Long) {
        clock.wall += ms
        usage.shift(ms)
    }

    @Test
    fun `atrasar o relogio no mesmo dia nao devolve tempo ja usado`() = runTest {
        enforcer.setLimit("chrome", 90)
        enforcer.check()
        open("chrome")
        clock.advance(80 * MINUTE)
        enforcer.check()
        closeAll()
        clock.advance(1000)
        enforcer.check()

        changeClock(-13 * 60 * MINUTE) // de 13:20 para 00:20: parte do uso cai no dia anterior
        assertEquals(80 * MINUTE, enforcer.check().status.apps["chrome"]!!.usedMs)

        open("chrome")
        clock.advance(10 * MINUTE)
        assertEquals("chrome", enforcer.check().interrupted)
        // E o bloqueio continua em um processo novo.
        assertEquals(setOf("chrome"), newEnforcer().check().status.blocked)
    }

    @Test
    fun `mudar o relogio varias vezes com o app aberto nao para a contagem`() = runTest {
        enforcer.setLimit("chrome", 60)
        enforcer.check()
        open("chrome")
        repeat(12) {
            clock.advance(5000)
            changeClock(if (it % 2 == 0) -10 * MINUTE else 10 * MINUTE)
            enforcer.check()
        }

        assertEquals(MINUTE, enforcer.status.value.apps["chrome"]!!.usedMs)
    }

    @Test
    fun `falha ao gravar o uso ou aplicar politicas nao impede o bloqueio`() = runTest {
        store.limits["chrome"] = Limit(10)
        store.usageSaveFails = true
        controller.monitoringFailure = SecurityException()
        enforcer.check()
        open("chrome")
        clock.advance(10 * MINUTE)

        val check = enforcer.check()

        assertEquals("chrome", check.interrupted)
        assertNotNull(check.problem)
        assertEquals(setOf("chrome"), controller.suspended)
        assertEquals(setOf("chrome"), enforcer.status.value.blocked)

        clock.advance(DAY_MS)
        closeAll()
        enforcer.check()
        assertEquals("o dia novo também é medido", day(11), clock.dayOf(clock.wall))
        assertTrue(enforcer.status.value.apps["chrome"]!!.usedMs > 0)
    }

    @Test
    fun `app desinstalado nao aparece como bloqueado`() = runTest {
        controller.refuses = setOf("chrome")
        store.limits["chrome"] = Limit(1)
        open("chrome")
        clock.advance(MINUTE)

        val check = enforcer.check()

        assertTrue(check.status.blocked.isEmpty())
        assertNull(check.interrupted)
        assertEquals(5000, check.nextInMs)
    }

    @Test
    fun `o monitoramento nao bloqueia de novo durante a saida de emergencia`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 1)
        enforcer.check()
        open("chrome")
        clock.advance(MINUTE)
        enforcer.check()
        assertEquals(setOf("chrome"), controller.suspended)

        // O serviço tenta conferir com os apps já liberados e o controle ainda ativo.
        controller.duringUnblock = {
            launch { enforcer.check() }
            yield()
        }
        assertEquals(RemovalResult.Removed, RemoveDeviceControl(controller, auth, lock)(PASSWORD))
        testScheduler.advanceUntilIdle()

        assertTrue(controller.suspended.isEmpty())
        assertFalse(controller.owner)
        assertFalse(enforcer.status.value.active)
    }

    @Test
    fun `remover o controle acorda o servico`() = runTest {
        auth.setUp()
        val waiting = launch { enforcer.awaitNext(60_000) }
        RemoveDeviceControl(controller, auth, lock)(PASSWORD)
        waiting.join()

        assertEquals(0, testScheduler.currentTime)
    }

    @Test
    fun `sem acesso ao uso bloqueia os apps com limite e libera quando ele volta`() = runTest {
        enforcer.setLimit("chrome", 10)
        usage.access = false
        enforcer.check()
        assertEquals(setOf("chrome"), controller.suspended)

        usage.access = true
        enforcer.check()
        assertTrue(controller.suspended.isEmpty())
    }

    @Test
    fun `avisa quando tocam em um app bloqueado`() = runTest {
        enforcer.setLimit("chrome", 10)
        usage.events += event(clock.wall, Kind.BlockedNoticeClosed)
        clock.advance(1000)
        assertFalse("nada bloqueado por tempo", enforcer.check().blockedAppTapped)

        open("chrome")
        clock.advance(10 * MINUTE)
        enforcer.check()
        usage.events += event(clock.wall, Kind.BlockedNoticeClosed)
        clock.advance(1000)
        assertTrue(enforcer.check().blockedAppTapped)
        assertFalse(enforcer.check().blockedAppTapped)
    }

    @Test
    fun `sem Device Owner nao altera nada`() = runTest {
        controller.owner = false
        store.limits["chrome"] = Limit(1)

        assertFalse(enforcer.check().status.active)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun `grava o uso em intervalos e nao a cada conferencia`() = runTest {
        enforcer.setLimit("chrome", 60)
        enforcer.check()
        open("chrome")
        repeat(30) {
            clock.advance(1000)
            enforcer.check()
        }

        assertEquals(3, store.usageSaves) // ao iniciar, aos 15 s e aos 30 s
    }

    private val weekdays = Limit(10, Limit.WEEKDAYS)

    @Test
    fun `fora dos dias escolhidos o app fica livre e o uso nao conta`() = runTest {
        enforcer.setLimit("chrome", weekdays) // quinta
        open("chrome")
        clock.advance(10 * MINUTE)
        enforcer.check()
        assertEquals(setOf("chrome"), controller.suspended)

        clock.wall = 12 * DAY_MS + DAY_MS / 2 // sábado
        val saturday = enforcer.check().status
        assertTrue(controller.suspended.isEmpty())
        assertTrue(saturday.apps["chrome"]!!.freeToday)

        open("chrome")
        clock.advance(60 * MINUTE)
        assertTrue(enforcer.check().status.blocked.isEmpty())
        assertTrue(controller.suspended.isEmpty())
    }

    @Test
    fun `na segunda o limite volta e comeca do zero`() = runTest {
        clock.wall = 13 * DAY_MS + DAY_MS - 30 * MINUTE // domingo, 23h30
        enforcer.setLimit("chrome", weekdays)
        open("chrome")
        clock.advance(35 * MINUTE)
        val monday = enforcer.check().status.apps["chrome"]!!
        assertFalse(monday.freeToday)
        assertEquals(5 * MINUTE, monday.usedMs)

        clock.advance(5 * MINUTE)
        assertEquals("chrome", enforcer.check().interrupted)
    }

    @Test
    fun `cada dia tem o seu tempo e nada passa para o dia seguinte`() = runTest {
        val limit = Limit(mapOf(DayOfWeek.THURSDAY to 60, DayOfWeek.FRIDAY to 180))
        enforcer.setLimit("chrome", limit) // quinta
        open("chrome")
        clock.advance(20 * MINUTE)
        val thursday = enforcer.check().status.apps["chrome"]!!
        assertEquals(60 * MINUTE, thursday.allowedMs)
        assertEquals(20 * MINUTE, thursday.usedMs)

        clock.wall = 11 * DAY_MS + DAY_MS / 2 // sexta
        usage.events.clear()
        val friday = enforcer.check().status.apps["chrome"]!!
        assertEquals(180 * MINUTE, friday.allowedMs)

        clock.wall = 12 * DAY_MS + DAY_MS / 2 // sábado
        assertTrue(enforcer.check().status.apps["chrome"]!!.freeToday)
    }

    @Test
    fun `em dia livre a proxima conferencia nao passa da meia-noite`() = runTest {
        clock.wall = 13 * DAY_MS + DAY_MS / 2 // domingo
        enforcer.setLimit("chrome", weekdays)
        assertEquals(MINUTE, enforcer.check().nextInMs)

        clock.wall = 14 * DAY_MS - 5_000
        assertEquals(5_000L, enforcer.check().nextInMs)
    }

    @Test
    fun `em dia livre a falta do acesso ao uso nao bloqueia`() = runTest {
        clock.wall = 12 * DAY_MS + DAY_MS / 2
        usage.access = false
        enforcer.setLimit("chrome", weekdays)
        assertTrue(controller.suspended.isEmpty())
    }

    @Test
    fun `tirar o dia de hoje libera um app esgotado`() = runTest {
        enforcer.setLimit("chrome", 10)
        open("chrome")
        clock.advance(10 * MINUTE)
        enforcer.check()
        assertEquals(setOf("chrome"), controller.suspended)

        enforcer.setLimit("chrome", Limit(10, Limit.WEEKEND))
        assertTrue(controller.suspended.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `limite sem nenhum dia nao existe`() {
        Limit(10, emptySet())
    }

    /** Sem Device Owner: o Keyout cobre o app em vez de o Android suspendê-lo. */
    private fun basic() {
        controller.owner = false
        controller.basic = true
    }

    @Test
    fun `na protecao basica o app sem tempo e coberto sempre que for aberto`() = runTest {
        basic()
        enforcer.setLimit("chrome", 10)
        open("chrome")
        clock.advance(10 * MINUTE - 1)
        assertNull(enforcer.check().toCover)
        clock.advance(1)
        assertEquals("chrome", enforcer.check().toCover)

        usage.events += event(clock.wall, Kind.Paused, "chrome")
        usage.events += event(clock.wall, Kind.Resumed, "inicio")
        clock.advance(1000)
        assertNull(enforcer.check().toCover)

        open("chrome")
        clock.advance(1000)
        assertEquals("chrome", enforcer.check().toCover)
        assertTrue(controller.calls.none { it == "monitor" })
    }

    @Test
    fun `na protecao basica a senha libera e para de cobrir`() = runTest {
        auth.setUp()
        basic()
        enforcer.setLimit("chrome", 1)
        open("chrome")
        clock.advance(MINUTE)
        assertEquals("chrome", enforcer.check().toCover)

        assertEquals(GrantResult.Granted, enforcer.grant(PASSWORD, "chrome", 5))
        assertNull(enforcer.check().toCover)
    }

    @Test
    fun `na protecao basica cobre o app suspenso pelo responsavel`() = runTest {
        basic()
        controller.setSuspended(setOf("jogo"), true)
        open("jogo")
        clock.advance(1000)
        val check = enforcer.check()
        assertEquals("jogo", check.toCover)
        assertEquals(setOf("jogo"), check.status.suspendedByHand)
        assertEquals(700, check.nextInMs)
    }

    @Test
    fun `na protecao basica sem acesso ao uso nao diz que bloqueou`() = runTest {
        basic()
        usage.access = false
        enforcer.setLimit("chrome", 10)
        val check = enforcer.check()
        assertTrue(check.status.blocked.isEmpty())
        assertNull(check.toCover)
    }

    @Test
    fun `com device owner nada precisa ser coberto`() = runTest {
        enforcer.setLimit("chrome", 1)
        open("chrome")
        clock.advance(MINUTE)
        assertNull(enforcer.check().toCover)
        assertEquals(setOf("chrome"), controller.suspended)
    }

    @Test
    fun `ao virar device owner mantem os suspensos e a protecao basica nao volta`() = runTest {
        auth.setUp()
        basic()
        controller.setSuspended(setOf("jogo"), true)
        enforcer.check()

        controller.owner = true
        enforcer.check()
        enforcer.check()
        assertEquals(1, controller.calls.count { it == "adopt" })
        assertEquals(setOf("jogo"), controller.suspended)

        assertEquals(RemovalResult.Removed, RemoveDeviceControl(controller, auth, lock)(PASSWORD))
        assertFalse(enforcer.check().status.active)
    }

    @Test
    fun `na protecao basica acha o app bloqueado em janela flutuante`() = runTest {
        basic()
        enforcer.setLimit("video", 1)
        open("video")
        usage.events += event(clock.wall + 1000, Kind.Paused, "video")
        clock.advance(MINUTE - 1)
        assertNull(enforcer.check().floating)
        clock.advance(1)
        val check = enforcer.check()
        assertEquals("video", check.floating)
        assertNull(check.toCover)
    }

    @Test
    fun `mudar o tempo de hoje descarta o tempo extra`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 2)
        open("chrome")
        clock.advance(2 * MINUTE)
        enforcer.check()
        enforcer.grant(PASSWORD, "chrome", 2)
        clock.advance(2 * MINUTE)
        val before = enforcer.check().status.apps["chrome"]!!
        assertEquals(4 * MINUTE, before.allowedMs)
        assertEquals(2 * MINUTE, before.extraMs)

        enforcer.setLimit("chrome", 3)
        val after = enforcer.status.value.apps["chrome"]!!
        assertEquals(3 * MINUTE, after.allowedMs)
        assertEquals(0L, after.extraMs)
        assertTrue(after.blocked)

        enforcer.setLimit("chrome", 5)
        assertFalse(enforcer.status.value.apps["chrome"]!!.blocked)
    }

    @Test
    fun `mudar so outros dias mantem o tempo extra de hoje`() = runTest {
        auth.setUp()
        enforcer.setLimit("chrome", 2) // quinta
        enforcer.grant(PASSWORD, "chrome", 10)
        enforcer.setLimit("chrome", Limit(mapOf(DayOfWeek.THURSDAY to 2, DayOfWeek.FRIDAY to 60)))
        assertEquals(12 * MINUTE, enforcer.status.value.apps["chrome"]!!.allowedMs)

        enforcer.setLimit("chrome", null)
        enforcer.setLimit("chrome", 2)
        assertEquals(2 * MINUTE, enforcer.status.value.apps["chrome"]!!.allowedMs)
    }
}
