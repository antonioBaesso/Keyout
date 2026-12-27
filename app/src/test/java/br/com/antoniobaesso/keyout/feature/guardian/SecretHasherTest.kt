package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHash
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretHasherTest {
    private val hasher = SecretHasher(iterations = 2, Dispatchers.Unconfined)

    @Test
    fun `confere com o vetor da RFC 7914`() = runTest {
        val hash = "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc"
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        assertTrue(hasher.matches("passwd", SecretHash(1, "salt".toByteArray(), hash)))
    }

    @Test
    fun `aceita so a senha certa`() = runTest {
        val hash = hasher.hash(PASSWORD)

        assertTrue(hasher.matches(PASSWORD, hash))
        assertFalse(hasher.matches(WRONG, hash))
        assertFalse(hasher.matches("", hash))
    }

    @Test
    fun `a mesma senha gera salt e hash diferentes`() = runTest {
        val first = hasher.hash(PASSWORD)
        val second = hasher.hash(PASSWORD)

        assertEquals(16, first.salt.size)
        assertEquals(32, first.hash.size)
        assertFalse(first.salt.contentEquals(second.salt))
        assertFalse(first.hash.contentEquals(second.hash))
    }

    @Test
    fun `gera o mesmo hash que o PBKDF2 da plataforma`() = runTest {
        listOf(PASSWORD, "sênha-ção-€-🔑", "x".repeat(100)).forEach { secret ->
            val hash = SecretHasher(iterations = 1000, Dispatchers.Unconfined).hash(secret)
            val spec = PBEKeySpec(secret.toCharArray(), hash.salt, 1000, 256)

            val expected = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            assertArrayEquals(secret, expected, hash.hash)
        }
    }

    @Test
    fun `cancelar interrompe o calculo`() = runBlocking {
        val endless = launch { SecretHasher(Int.MAX_VALUE, Dispatchers.Default).hash(PASSWORD) }
        delay(50)

        withTimeout(5_000) { endless.cancelAndJoin() }
    }

    @Test
    fun `usa as iteracoes guardadas no hash`() = runTest {
        val old = hasher.hash(PASSWORD)

        assertTrue(SecretHasher(iterations = 5, Dispatchers.Unconfined).matches(PASSWORD, old))
    }
}
