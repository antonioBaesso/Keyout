package br.com.antoniobaesso.keyout.feature.limits

import br.com.antoniobaesso.keyout.feature.devicecontrol.FakeDeviceController
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.PolicyLock
import br.com.antoniobaesso.keyout.feature.guardian.PASSWORD
import br.com.antoniobaesso.keyout.feature.guardian.WRONG
import br.com.antoniobaesso.keyout.feature.guardian.setUp
import br.com.antoniobaesso.keyout.feature.guardian.testAuth
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageEvent.Kind
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockMessage
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockViewModel
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LimitsViewModelsTest {
    private val controller = FakeDeviceController()
    private val store = FakeLimitsStore()
    private val usage = FakeUsageSource()
    private val clock = FakeDayClock()
    private val auth = testAuth()
    private val enforcer = LimitEnforcer(controller, PolicyLock(), store, usage, clock, auth)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Deixa os apps com o limite esgotado. */
    private suspend fun exhaust(vararg apps: String) {
        auth.setUp()
        apps.forEach { usage.events += event(clock.wall, Kind.Resumed, it) }
        clock.advance(MINUTE)
        usage.events += event(clock.wall, Kind.AllClosed)
        clock.advance(1000)
        apps.forEach { enforcer.setLimit(it, 1) }
    }

    @Test
    fun `define e remove o limite do app escolhido`() = runTest {
        val viewModel = LimitsViewModel(enforcer)
        var saved = 0
        viewModel.edit("chrome")
        viewModel.save(Limit(30)) { saved++ }
        advanceUntilIdle()
        assertEquals(Limit(30), viewModel.state.value.status.apps["chrome"]!!.limit)
        assertNull(viewModel.state.value.editing)

        viewModel.edit("chrome")
        viewModel.save(null) { saved++ }
        advanceUntilIdle()
        assertTrue(viewModel.state.value.status.apps.isEmpty())
        assertEquals(2, saved)
    }

    @Test
    fun `o rascunho fica guardado e nao passa para outro app`() = runTest {
        enforcer.setLimit("chrome", 30)
        val viewModel = LimitsViewModel(enforcer)
        viewModel.edit("youtube")
        viewModel.changeDraft(viewModel.state.value.draft.withMinutes("90"))
        advanceUntilIdle()
        assertEquals(Limit(90), viewModel.state.value.draft.toLimit())

        viewModel.closeEditor()
        viewModel.edit("chrome")
        advanceUntilIdle()
        assertEquals(Limit(30), viewModel.state.value.draft.toLimit())
    }

    @Test
    fun `remove o limite direto da lista e libera o app`() = runTest {
        exhaust("chrome", "youtube")
        val viewModel = LimitsViewModel(enforcer)
        var removed = 0
        viewModel.remove("chrome") { removed++ }
        advanceUntilIdle()
        assertEquals(setOf("youtube"), viewModel.state.value.status.apps.keys)
        assertEquals(setOf("youtube"), controller.suspended)
        assertEquals(1, removed)

        store.fails = true
        viewModel.remove("youtube") { removed++ }
        advanceUntilIdle()
        assertTrue(viewModel.state.value.failed)
        assertEquals(1, removed)
    }

    @Test
    fun `falha ao salvar mantem o editor aberto e avisa`() = runTest {
        val viewModel = LimitsViewModel(enforcer)
        controller.owner = false
        viewModel.edit("chrome")
        viewModel.save(Limit(30)) { error("não deveria salvar") }
        assertTrue(viewModel.state.value.failed.not())
        advanceUntilIdle()

        assertTrue(viewModel.state.value.failed)
        assertFalse(viewModel.state.value.working)
        assertEquals("chrome", viewModel.state.value.editing)
    }

    @Test
    fun `com um so app bloqueado ele ja vem escolhido`() = runTest {
        exhaust("chrome")
        val viewModel = BlockViewModel(enforcer)
        viewModel.open(null)
        advanceUntilIdle()

        assertEquals("chrome", viewModel.state.value.selected)
    }

    @Test
    fun `com varios bloqueados pede para escolher`() = runTest {
        exhaust("chrome", "youtube")
        val viewModel = BlockViewModel(enforcer)
        viewModel.open(null)
        advanceUntilIdle()
        assertNull(viewModel.state.value.selected)
        viewModel.grant(PASSWORD, 5)
        advanceUntilIdle()
        assertEquals(setOf("chrome", "youtube"), controller.suspended)

        viewModel.select("youtube")
        viewModel.grant(PASSWORD, 5)
        advanceUntilIdle()
        assertEquals("youtube", viewModel.state.value.released)
        assertEquals(setOf("chrome"), controller.suspended)
    }

    @Test
    fun `senha errada mostra o erro e nao libera`() = runTest {
        exhaust("chrome")
        val viewModel = BlockViewModel(enforcer)
        viewModel.open("chrome")
        advanceUntilIdle()
        viewModel.grant(WRONG, 5)
        assertTrue(enforcer.status.value.blocked.isNotEmpty())
        advanceUntilIdle()

        assertEquals(BlockMessage.WrongPassword, viewModel.state.value.message)
        assertNull(viewModel.state.value.released)
        assertEquals(setOf("chrome"), controller.suspended)
    }

    @Test
    fun `erro no banco nao libera`() = runTest {
        exhaust("chrome")
        val viewModel = BlockViewModel(enforcer)
        viewModel.open("chrome")
        advanceUntilIdle()
        store.fails = true
        viewModel.grant(PASSWORD, 5)
        advanceUntilIdle()

        assertEquals(BlockMessage.Failed, viewModel.state.value.message)
        assertNull(viewModel.state.value.released)
        assertEquals(setOf("chrome"), controller.suspended)
    }

    @Test
    fun `app suspenso pelo responsavel nao oferece outro app bloqueado`() = runTest {
        controller.owner = false
        controller.basic = true
        exhaust("chrome")
        controller.setSuspended(setOf("jogo"), true)
        val viewModel = BlockViewModel(enforcer)
        viewModel.open("jogo")
        advanceUntilIdle()
        assertEquals("jogo", viewModel.state.value.suspended)

        viewModel.open("chrome")
        advanceUntilIdle()
        assertNull(viewModel.state.value.suspended)
        assertEquals("chrome", viewModel.state.value.selected)
    }
}
