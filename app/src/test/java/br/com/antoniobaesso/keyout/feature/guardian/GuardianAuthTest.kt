package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.AuthResult
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecord
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStoreException
import br.com.antoniobaesso.keyout.feature.guardian.domain.RecoveryCode
import br.com.antoniobaesso.keyout.feature.guardian.domain.ResetResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianAuthTest {
    private val store = FakeGuardianStore()
    private val clock = FakeBootClock()
    private val auth = testAuth(store, clock)

    @Test
    fun `so grava a senha depois da confirmacao`() = runTest {
        val pending = auth.prepareSetup(PASSWORD)
        assertNull(store.record)
        assertFalse(auth.isConfigured())

        auth.confirm(pending)

        assertEquals(1, store.saves)
        assertTrue(auth.isConfigured())
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `nao cria outra senha por cima da existente`() = runTest {
        val late = auth.prepareSetup(WRONG)
        auth.setUp()

        assertTrue(runCatching { auth.prepareSetup(WRONG) }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { auth.confirm(late) }.exceptionOrNull() is IllegalStateException)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
    }

    @Test
    fun `recusa senha curta`() {
        assertThrows(IllegalArgumentException::class.java) { runTest { auth.prepareSetup("12345") } }
    }

    @Test
    fun `na espera recusa ate a senha certa`() = runTest {
        auth.setUp()
        repeat(4) { assertEquals(AuthResult.Wrong, auth.verify(WRONG)) }
        assertEquals(AuthResult.Wait(30_000), auth.verify(WRONG))

        clock.set(29_999)
        assertEquals(AuthResult.Wait(1), auth.verify(PASSWORD))
        assertEquals(5, store.record!!.passwordRetry.failures)

        clock.set(30_000)
        assertEquals(AuthResult.Ok, auth.verify(PASSWORD))
        assertEquals(0, store.record!!.passwordRetry.failures)
    }

    @Test
    fun `a espera continua com o processo novo e depois de reiniciar`() = runTest {
        auth.setUp()
        clock.set(100_000)
        repeat(5) { auth.verify(WRONG) }

        assertEquals(AuthResult.Wait(30_000), testAuth(store, clock).verify(PASSWORD))
        clock.set(2_000, bootCount = 2)
        assertEquals(AuthResult.Wait(28_000), testAuth(store, clock).verify(PASSWORD))
    }

    @Test
    fun `espera cumprida nao volta ao reiniciar mas o proximo erro espera mais`() = runTest {
        auth.setUp()
        repeat(5) { auth.verify(WRONG) }
        clock.set(30_000)
        assertEquals(0, auth.passwordWaitMs())

        clock.set(0, bootCount = 2)
        assertEquals(0, auth.passwordWaitMs())
        assertEquals(AuthResult.Wait(60_000), auth.verify(WRONG))
    }

    @Test
    fun `tentativas simultaneas contam todas`() = runTest {
        auth.setUp()

        List(5) { async { auth.verify(WRONG) } }.awaitAll()

        assertEquals(5, store.record!!.passwordRetry.failures)
    }

    @Test
    fun `errar a senha nao trava a recuperacao e vice-versa`() = runTest {
        val code = auth.setUp()
        repeat(5) { auth.verify(WRONG) }
        assertEquals(0, auth.recoveryWaitMs())
        assertTrue(auth.prepareReset(code, "novasenha") is ResetResult.Ready)

        repeat(4) { assertEquals(ResetResult.WrongCode, auth.prepareReset(WRONG_CODE, "novasenha")) }
        assertEquals(ResetResult.Wait(30_000), auth.prepareReset(WRONG_CODE, "novasenha"))
        assertEquals(ResetResult.Wait(30_000), auth.prepareReset(code, "novasenha"))
    }

    @Test
    fun `o codigo usado e trocado e deixa de valer`() = runTest {
        val code = auth.setUp()
        repeat(5) { auth.verify(WRONG) }
        val typed = code.lowercase().replace("-", " ")
        val pending = (auth.prepareReset(typed, "novasenha") as ResetResult.Ready).pending

        // Até confirmar, tudo continua como estava.
        assertTrue(auth.prepareReset(code, "novasenha") is ResetResult.Ready)
        auth.confirm(pending)

        assertEquals(AuthResult.Ok, auth.verify("novasenha"))
        assertEquals(AuthResult.Wrong, auth.verify(PASSWORD))
        assertNotEquals(code, pending.recoveryCode.value)
        assertEquals(ResetResult.WrongCode, auth.prepareReset(code, "outrasenha"))
        assertTrue(auth.prepareReset(pending.recoveryCode.value, "outrasenha") is ResetResult.Ready)
    }

    @Test
    fun `uma autorizacao antiga nao vale depois da troca do codigo`() = runTest {
        val code = auth.setUp()
        val first = (auth.prepareReset(code, "novasenha") as ResetResult.Ready).pending
        val second = (auth.prepareReset(code, "outrasenha") as ResetResult.Ready).pending
        auth.confirm(first)

        assertTrue(runCatching { auth.confirm(second) }.exceptionOrNull() is IllegalStateException)
        assertEquals(AuthResult.Ok, auth.verify("novasenha"))
    }

    @Test
    fun `sem poder gravar a tentativa nem a senha certa desbloqueia`() = runTest {
        val code = auth.setUp()
        store.saveFails = true

        listOf(PASSWORD, WRONG).forEach {
            assertTrue(runCatching { auth.verify(it) }.exceptionOrNull() is GuardianStoreException)
        }
        assertTrue(runCatching { auth.prepareReset(code, "novasenha") }.exceptionOrNull() is GuardianStoreException)
    }

    @Test
    fun `tentativa interrompida durante a comparacao ja foi contada`() = runTest {
        auth.setUp()
        val interrupted = object : GuardianStore by store {
            override suspend fun save(record: GuardianRecord) {
                store.save(record)
                throw CancellationException()
            }
        }

        assertTrue(runCatching { testAuth(interrupted, clock).verify(PASSWORD) }.isFailure)
        assertEquals(1, store.record!!.passwordRetry.failures)
    }

    @Test
    fun `codigo incompleto e recusado sem gastar tentativa`() = runTest {
        auth.setUp()

        listOf("", "-", "ABCD").forEach { assertEquals(ResetResult.WrongCode, auth.prepareReset(it, "novasenha")) }
        assertEquals(0, store.record!!.recoveryRetry.failures)
    }

    @Test
    fun `falha ao zerar os erros nao desbloqueia`() = runTest {
        auth.setUp()
        store.saveFailsAfter = store.saves + 1

        assertTrue(runCatching { auth.verify(PASSWORD) }.exceptionOrNull() is GuardianStoreException)
    }

    @Test
    fun `o codigo tem 16 simbolos do alfabeto e nao se repete`() {
        val codes = List(50) { RecoveryCode.generate().value }

        assertEquals(50, codes.toSet().size)
        codes.forEach { code ->
            assertTrue(code, Regex("(\\w{4}-){3}\\w{4}").matches(code))
            assertTrue(RecoveryCode.normalize(code).all { it in RecoveryCode.ALPHABET })
        }
    }

    @Test
    fun `o registro nao contem a senha nem o codigo`() = runTest {
        val code = RecoveryCode.normalize(auth.setUp())
        val record = store.record!!

        listOf(record.password, record.recovery).forEach { stored ->
            listOf(PASSWORD, code).forEach { secret ->
                assertFalse(stored.hash.decodeToString().contains(secret))
                assertFalse(stored.salt.decodeToString().contains(secret))
            }
        }
    }
}
