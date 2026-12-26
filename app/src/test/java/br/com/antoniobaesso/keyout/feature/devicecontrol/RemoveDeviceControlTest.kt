package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemovalResult
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.RemoveDeviceControl
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoveDeviceControlTest {
    @Test
    fun `desfaz as politicas antes de remover o controle`() = runTest {
        val controller = FakeDeviceController(blocked = true, suspended = mutableSetOf("a", "oculto"))

        assertEquals(RemovalResult.Removed, RemoveDeviceControl(controller)())

        assertEquals(listOf("unsuspend", "unblock", "clear"), controller.calls)
        assertTrue(controller.suspended.isEmpty())
    }

    @Test
    fun `nao remove se um app continuar suspenso`() = runTest {
        val controller = FakeDeviceController(suspended = mutableSetOf("a", "b")).apply { refuses = setOf("b") }

        assertEquals(RemovalResult.AppsStillSuspended(setOf("b")), RemoveDeviceControl(controller)())

        assertTrue(controller.owner)
    }

    @Test
    fun `app suspenso por terceiros nao impede a remocao`() = runTest {
        val controller = FakeDeviceController(suspended = mutableSetOf("a")).apply { suspendedByOthers = setOf("b") }

        assertEquals(RemovalResult.Removed, RemoveDeviceControl(controller)())
    }

    @Test
    fun `nao remove se a desinstalacao continuar bloqueada`() = runTest {
        val controller = FakeDeviceController(blocked = true).apply { ignoresUnblock = true }

        assertEquals(RemovalResult.UninstallStillBlocked, RemoveDeviceControl(controller)())

        assertTrue(controller.owner)
    }

    @Test
    fun `nao remove se o sistema lancar erro`() {
        val controller = FakeDeviceController(suspended = mutableSetOf("a")).apply { failure = SecurityException() }

        assertThrows(SecurityException::class.java) { runTest { RemoveDeviceControl(controller)() } }

        assertTrue(controller.owner)
    }
}
