package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.PolicyLock
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemovalResult
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import br.com.antoniobaesso.keyout.feature.guardian.PASSWORD
import br.com.antoniobaesso.keyout.feature.guardian.WRONG
import br.com.antoniobaesso.keyout.feature.guardian.setUp
import br.com.antoniobaesso.keyout.feature.guardian.testAuth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoveDeviceControlTest {
    private suspend fun removal(controller: FakeDeviceController) =
        RemoveDeviceControl(controller, testAuth().apply { setUp() }, PolicyLock())

    @Test
    fun `desfaz as politicas antes de remover o controle`() = runTest {
        val controller = FakeDeviceController(blocked = true, suspended = mutableSetOf("a", "oculto"))

        assertEquals(RemovalResult.Removed, removal(controller)(PASSWORD))

        assertEquals(listOf("unsuspend", "unblock", "unmonitor", "open escapes", "clear"), controller.calls)
        assertTrue(controller.suspended.isEmpty())
    }

    @Test
    fun `nao remove se um app continuar suspenso`() = runTest {
        val controller = FakeDeviceController(suspended = mutableSetOf("a", "b")).apply { refuses = setOf("b") }

        assertEquals(RemovalResult.AppsStillSuspended(setOf("b")), removal(controller)(PASSWORD))

        assertTrue(controller.owner)
    }

    @Test
    fun `app suspenso por terceiros nao impede a remocao`() = runTest {
        val controller = FakeDeviceController(suspended = mutableSetOf("a")).apply { suspendedByOthers = setOf("b") }

        assertEquals(RemovalResult.Removed, removal(controller)(PASSWORD))
    }

    @Test
    fun `nao remove se a desinstalacao continuar bloqueada`() = runTest {
        val controller = FakeDeviceController(blocked = true).apply { ignoresUnblock = true }

        assertEquals(RemovalResult.UninstallStillBlocked, removal(controller)(PASSWORD))

        assertTrue(controller.owner)
    }

    @Test
    fun `nao remove se o sistema lancar erro`() {
        val controller = FakeDeviceController(suspended = mutableSetOf("a")).apply { failure = SecurityException() }

        assertThrows(SecurityException::class.java) { runTest { removal(controller)(PASSWORD) } }

        assertTrue(controller.owner)
    }

    @Test
    fun `nao remove se nao conseguir liberar os outros usuarios`() {
        val controller = FakeDeviceController().apply {
            escapesBlocked = true
            escapesFailure = SecurityException()
        }

        assertThrows(SecurityException::class.java) { runTest { removal(controller)(PASSWORD) } }

        assertTrue(controller.owner)
        assertTrue("clear" !in controller.calls)
    }

    @Test
    fun `senha errada ou em espera nao altera nenhuma politica`() = runTest {
        val controller = FakeDeviceController(blocked = true, suspended = mutableSetOf("a"))
        val remove = removal(controller)

        repeat(4) { assertEquals(RemovalResult.WrongPassword, remove(WRONG)) }
        assertEquals(RemovalResult.Wait(30_000), remove(WRONG))
        assertEquals(RemovalResult.Wait(30_000), remove(PASSWORD))

        assertTrue(controller.calls.isEmpty())
        assertTrue(controller.owner)
    }
}
