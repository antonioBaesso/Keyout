package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHash
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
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
    fun `usa as iteracoes guardadas no hash`() = runTest {
        val old = hasher.hash(PASSWORD)

        assertTrue(SecretHasher(iterations = 5, Dispatchers.Unconfined).matches(PASSWORD, old))
    }
}
