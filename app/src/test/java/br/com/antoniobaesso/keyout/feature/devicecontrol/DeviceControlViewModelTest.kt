package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlMessage
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlViewModel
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
class DeviceControlViewModelTest {
    private val controller = FakeDeviceController()
    private val viewModel by lazy { DeviceControlViewModel(controller, RemoveDeviceControl(controller)) }
    private val state get() = viewModel.state.value

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `carrega o estado do sistema`() = runTest {
        viewModel.refresh()
        assertTrue(state.working)
        assertNull(state.status)

        advanceUntilIdle()

        assertFalse(state.working)
        assertTrue(state.status!!.isDeviceOwner)
    }

    @Test
    fun `suspende e reativa um app`() = runTest {
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.setSuspended(state.status!!.apps.first(), true)
        advanceUntilIdle()
        assertTrue(state.status!!.apps.first().suspended)

        viewModel.setSuspended(state.status!!.apps.first(), false)
        advanceUntilIdle()
        assertFalse(state.status!!.apps.first().suspended)
    }

    @Test
    fun `informa quando o sistema recusa a suspensao`() = runTest {
        controller.refuses = setOf("a")
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.setSuspended(state.status!!.apps.first(), true)
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Refused("A"), state.message)
        assertFalse(state.status!!.apps.first().suspended)
    }

    @Test
    fun `nao remove o controle sem confirmacao`() = runTest {
        viewModel.confirmRemoval()
        viewModel.askRemoval()
        assertTrue(state.confirmingRemoval)
        viewModel.cancelRemoval()
        viewModel.confirmRemoval()
        advanceUntilIdle()

        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun `remove o controle depois da confirmacao`() = runTest {
        viewModel.askRemoval()
        viewModel.confirmRemoval()
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Removed, state.message)
        assertFalse(state.status!!.isDeviceOwner)
        assertFalse(state.confirmingRemoval)
    }

    @Test
    fun `mostra falha e mantem o controle quando a remocao da erro`() = runTest {
        controller.failure = SecurityException()
        viewModel.askRemoval()
        viewModel.confirmRemoval()
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Failed, state.message)
        assertTrue(state.status!!.isDeviceOwner)
        assertFalse(state.working)
    }

    @Test
    fun `mostra falha quando nao consegue ler o estado`() = runTest {
        controller.statusFailure = SecurityException()
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Failed, state.message)
        assertFalse(state.working)

        viewModel.askRemoval()
        viewModel.confirmRemoval()
        advanceUntilIdle()
        assertFalse(controller.owner)
    }

    @Test
    fun `confirmar durante outra operacao mantem o dialogo aberto`() = runTest {
        viewModel.askRemoval()
        viewModel.refresh()
        viewModel.confirmRemoval()
        assertTrue(state.confirmingRemoval)

        advanceUntilIdle()
        viewModel.confirmRemoval()
        advanceUntilIdle()
        assertFalse(controller.owner)
    }

    @Test
    fun `bloqueia a desinstalacao e confirma com o sistema`() = runTest {
        viewModel.setUninstallBlocked(true)
        advanceUntilIdle()

        assertNull(state.message)
        assertTrue(state.status!!.uninstallBlocked)
    }

    @Test
    fun `avisa quando o sistema nao confirma o bloqueio da desinstalacao`() = runTest {
        controller.ignoresBlock = true
        viewModel.setUninstallBlocked(true)
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.UninstallNotConfirmed, state.message)
        assertFalse(state.status!!.uninstallBlocked)
    }
}
