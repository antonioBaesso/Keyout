package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.AuthResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.ResetResult
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianError
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianScreen
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GuardianViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeGuardianStore()
    private val clock = FakeBootClock { dispatcher.scheduler.currentTime }
    private val auth = testAuth(store, clock, dispatcher)
    private val viewModel by lazy { GuardianViewModel(auth, clock) }
    private val state get() = viewModel.state.value

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    private fun shownCode() = (state.screen as GuardianScreen.ShowCode).code.value

    @Test
    fun `no primeiro acesso cria a senha e mostra o codigo antes de liberar`() = test {
        assertEquals(GuardianScreen.Loading, state.screen)
        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Create, state.screen)

        viewModel.create(PASSWORD, PASSWORD)
        assertTrue(state.working)
        advanceUntilIdle()
        assertTrue(state.screen is GuardianScreen.ShowCode)
        assertNull(store.record)

        viewModel.confirmCode()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `recusa senha curta ou diferente da repeticao`() = test {
        viewModel.onAppShown()
        advanceUntilIdle()

        viewModel.create("12345", "12345")
        assertEquals(GuardianError.TooShort, state.error)
        viewModel.create(PASSWORD, WRONG)
        assertEquals(GuardianError.Mismatch, state.error)
        advanceUntilIdle()
        assertEquals(GuardianScreen.Create, state.screen)
    }

    @Test
    fun `pede a senha ao abrir e ao voltar mas nao sem ter saido`() = test {
        auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)

        viewModel.unlock(WRONG)
        advanceUntilIdle()
        assertEquals(GuardianError.WrongPassword, state.error)
        viewModel.unlock(PASSWORD)
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)

        viewModel.onAppShown() // é o que acontece ao girar: onStart sem onAppHidden
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)

        viewModel.onAppHidden()
        assertEquals(GuardianScreen.Loading, state.screen)
        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)
    }

    private fun TestScope.unlocked() {
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.unlock(PASSWORD)
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)
    }

    @Test
    fun `voltar das configuracoes abertas pelo keyout nao pede a senha`() = test {
        auth.setUp()
        unlocked()
        viewModel.onSettingsOpened()
        viewModel.onAppHidden()
        advanceTimeBy(GuardianViewModel.SETTINGS_TRIP_MS - 1)
        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)

        // Vale para uma ida só: sair de novo bloqueia.
        viewModel.onAppHidden()
        assertEquals(GuardianScreen.Loading, state.screen)
    }

    @Test
    fun `volta rapida das configuracoes nao dispensa a senha na proxima saida`() = test {
        auth.setUp()
        unlocked()
        viewModel.onSettingsOpened()
        viewModel.onAppResumed() // voltou antes de a tela parar
        viewModel.onAppHidden()
        assertEquals(GuardianScreen.Loading, state.screen)
    }

    @Test
    fun `demorar nas configuracoes pede a senha`() = test {
        auth.setUp()
        unlocked()
        viewModel.onSettingsOpened()
        viewModel.onAppHidden()
        advanceTimeBy(GuardianViewModel.SETTINGS_TRIP_MS)
        viewModel.onAppShown()
        assertEquals(GuardianScreen.Loading, state.screen)
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)
    }

    @Test
    fun `abrir configuracoes sem estar desbloqueado nao dispensa a senha`() = test {
        auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.onSettingsOpened()
        viewModel.onAppHidden()
        assertEquals(GuardianScreen.Loading, state.screen)
    }

    @Test
    fun `verificacao em curso nao desbloqueia depois de sair`() = test {
        auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()

        val gate = CompletableDeferred<Unit>()
        store.gate = gate
        viewModel.unlock(PASSWORD)
        runCurrent()
        assertTrue(state.working)
        viewModel.onAppHidden()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(GuardianScreen.Loading, state.screen)

        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)
    }

    @Test
    fun `sair sem confirmar o codigo recomeca a criacao`() = test {
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.create(PASSWORD, PASSWORD)
        advanceUntilIdle()
        val discarded = shownCode()

        viewModel.onAppHidden()
        viewModel.confirmCode()
        viewModel.onAppShown()
        advanceUntilIdle()

        assertEquals(GuardianScreen.Create, state.screen)
        assertNull(store.record)
        viewModel.create(PASSWORD, PASSWORD)
        advanceUntilIdle()
        assertNotEquals(discarded, shownCode())
    }

    @Test
    fun `sair logo depois de confirmar o codigo ainda grava mas nao desbloqueia`() = test {
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.create(PASSWORD, PASSWORD)
        advanceUntilIdle()

        val gate = CompletableDeferred<Unit>()
        store.gate = gate
        viewModel.confirmCode()
        runCurrent()
        viewModel.onAppHidden()
        gate.complete(Unit)
        advanceUntilIdle()

        assertNotNull(store.record)
        assertEquals(GuardianScreen.Loading, state.screen)
    }

    @Test
    fun `recupera com o codigo e mostra um novo`() = test {
        val code = auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.openRecovery()
        advanceUntilIdle()

        viewModel.recover(WRONG_CODE, "novasenha", "novasenha")
        advanceUntilIdle()
        assertEquals(GuardianError.WrongCode, state.error)

        viewModel.recover(code, "novasenha", "novasenha")
        advanceUntilIdle()
        assertNotEquals(code, shownCode())
        viewModel.confirmCode()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Unlocked, state.screen)
        assertEquals(AuthResult.Ok, auth.verify("novasenha"))
    }

    @Test
    fun `troca a senha e mantem o codigo de recuperacao`() = test {
        val code = auth.setUp()
        unlocked()
        viewModel.openPasswordChange()
        advanceUntilIdle()
        assertEquals(GuardianScreen.ChangePassword, state.screen)

        viewModel.changePassword(PASSWORD, "novasenha", "outrasenha")
        assertEquals(GuardianError.Mismatch, state.error)
        viewModel.changePassword(WRONG, "novasenha", "novasenha")
        advanceUntilIdle()
        assertEquals(GuardianError.WrongPassword, state.error)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))

        viewModel.changePassword(PASSWORD, "novasenha", "novasenha")
        advanceUntilIdle()
        assertEquals(GuardianScreen.PasswordChanged, state.screen)
        viewModel.closePasswordChange()
        assertEquals(GuardianScreen.Unlocked, state.screen)
        assertEquals(AuthResult.Wrong, auth.verify(PASSWORD))
        assertEquals(AuthResult.Ok, auth.verify("novasenha"))
        assertTrue(auth.prepareReset(code, PASSWORD) is ResetResult.Ready)
    }

    @Test
    fun `sair antes de a senha atual ser conferida bloqueia e nao troca`() = test {
        auth.setUp()
        unlocked()
        viewModel.openPasswordChange()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        store.gate = gate
        viewModel.changePassword(PASSWORD, "novasenha", "novasenha")
        runCurrent()
        viewModel.closePasswordChange() // ignorado durante a troca
        assertEquals(GuardianScreen.ChangePassword, state.screen)
        viewModel.onAppHidden()
        gate.complete(Unit)
        advanceUntilIdle()

        viewModel.closePasswordChange()
        assertEquals(GuardianScreen.Loading, state.screen)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `falha ao gravar a troca mantem a senha atual`() = test {
        auth.setUp()
        unlocked()
        viewModel.openPasswordChange()
        advanceUntilIdle()
        store.saveFailsAfter = store.saves + 2 // a tentativa e o acerto; falha só a senha nova
        viewModel.changePassword(PASSWORD, "novasenha", "novasenha")
        advanceUntilIdle()
        assertEquals(GuardianScreen.Failed(damaged = false), state.screen)

        store.saveFailsAfter = Int.MAX_VALUE
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `sem desbloquear nao da para abrir a troca nem trocar`() = test {
        auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.openPasswordChange()
        viewModel.changePassword(PASSWORD, "novasenha", "novasenha")
        viewModel.closePasswordChange()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `errar a senha atual na troca tambem faz esperar`() = test {
        auth.setUp()
        unlocked()
        viewModel.openPasswordChange()
        advanceUntilIdle()
        repeat(5) {
            viewModel.changePassword(WRONG, "novasenha", "novasenha")
            runCurrent()
        }
        assertEquals(GuardianScreen.ChangePassword, state.screen)
        assertEquals(30_000, state.waitMs)
    }

    @Test
    fun `mostra a contagem da espera ate zerar`() = test {
        auth.setUp()
        viewModel.onAppShown()
        advanceUntilIdle()
        repeat(4) {
            viewModel.unlock(WRONG)
            advanceUntilIdle()
        }

        viewModel.unlock(WRONG)
        runCurrent()
        assertEquals(30_000, state.waitMs)
        advanceTimeBy(10_001)
        assertEquals(20_000, state.waitMs)
        advanceUntilIdle()
        assertEquals(0, state.waitMs)
        assertEquals(30_000, currentTime)
    }

    @Test
    fun `erro de leitura nao abre o app nem a criacao de senha`() = test {
        store.readFails = true
        viewModel.onAppShown()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Failed(damaged = false), state.screen)
        assertFalse(state.working)

        store.readFails = false
        auth.setUp()
        viewModel.load()
        advanceUntilIdle()
        assertEquals(GuardianScreen.Locked, state.screen)
    }

    @Test
    fun `o estado em texto nao revela o codigo`() = test {
        viewModel.onAppShown()
        advanceUntilIdle()
        viewModel.create(PASSWORD, PASSWORD)
        advanceUntilIdle()

        assertFalse(state.toString().contains(shownCode()))
        assertFalse(state.toString().contains(PASSWORD))
    }
}
