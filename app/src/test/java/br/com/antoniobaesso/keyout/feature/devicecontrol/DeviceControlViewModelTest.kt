package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.PolicyLock
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlMessage
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlViewModel
import br.com.antoniobaesso.keyout.feature.guardian.PASSWORD
import br.com.antoniobaesso.keyout.feature.guardian.WRONG
import br.com.antoniobaesso.keyout.feature.guardian.setUp
import br.com.antoniobaesso.keyout.feature.guardian.testAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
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
    private val auth = testAuth().also { runBlocking { it.setUp() } }
    private val lock = PolicyLock()
    private val viewModel by lazy { DeviceControlViewModel(controller, RemoveDeviceControl(controller, auth, lock), lock) }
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
        assertEquals(ControlMode.DeviceOwner, state.status!!.mode)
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
        viewModel.confirmRemoval(PASSWORD)
        viewModel.askRemoval()
        assertTrue(state.confirmingRemoval)
        viewModel.cancelRemoval()
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()

        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun `remove o controle depois da confirmacao`() = runTest {
        viewModel.askRemoval()
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Removed, state.message)
        assertEquals(ControlMode.Off, state.status!!.mode)
        assertFalse(state.confirmingRemoval)
    }

    @Test
    fun `mostra falha e mantem o controle quando a remocao da erro`() = runTest {
        controller.failure = SecurityException()
        viewModel.askRemoval()
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Failed, state.message)
        assertEquals(ControlMode.DeviceOwner, state.status!!.mode)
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
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()
        assertFalse(controller.owner)
    }

    @Test
    fun `confirmar durante outra operacao mantem o dialogo aberto`() = runTest {
        viewModel.askRemoval()
        viewModel.refresh()
        viewModel.confirmRemoval(PASSWORD)
        assertTrue(state.confirmingRemoval)

        advanceUntilIdle()
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()
        assertFalse(controller.owner)
    }

    @Test
    fun `senha errada mantem o controle e avisa`() = runTest {
        repeat(4) {
            viewModel.askRemoval()
            viewModel.confirmRemoval(WRONG)
            advanceUntilIdle()
            assertEquals(DeviceControlMessage.WrongPassword, state.message)
        }
        viewModel.askRemoval()
        viewModel.confirmRemoval(WRONG)
        advanceUntilIdle()

        assertEquals(DeviceControlMessage.Wait(30_000), state.message)
        assertTrue(controller.calls.isEmpty())
        assertEquals(ControlMode.DeviceOwner, state.status!!.mode)
    }

    @Test
    fun `ativa a protecao basica e so desativa com a senha`() = runTest {
        controller.owner = false
        viewModel.enableBasic()
        advanceUntilIdle()
        assertEquals(ControlMode.Basic, state.status!!.mode)

        viewModel.askRemoval()
        viewModel.confirmRemoval(WRONG)
        advanceUntilIdle()
        assertEquals(ControlMode.Basic, state.status!!.mode)

        viewModel.askRemoval()
        viewModel.confirmRemoval(PASSWORD)
        advanceUntilIdle()
        assertEquals(ControlMode.Off, state.status!!.mode)
        assertEquals(listOf("basic", "unbasic"), controller.calls)
    }

    @Test
    fun `com device owner a protecao basica nao e ligada`() = runTest {
        viewModel.enableBasic()
        advanceUntilIdle()
        assertEquals(ControlMode.DeviceOwner, state.status!!.mode)
        assertTrue(controller.calls.isEmpty())
    }
}
