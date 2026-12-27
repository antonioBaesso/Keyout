package br.com.antoniobaesso.keyout.feature.guardian.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.xor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class SecretHash(val iterations: Int, val salt: ByteArray, val hash: ByteArray) {
    fun sameAs(other: SecretHash) =
        iterations == other.iterations && salt.contentEquals(other.salt) && hash.contentEquals(other.hash)
}

/** PBKDF2 com salt aleatório. As iterações ficam no hash, para poderem mudar sem invalidar os antigos. */
class SecretHasher(private val iterations: Int, private val dispatcher: CoroutineDispatcher) {
    private val random = SecureRandom()

    suspend fun hash(secret: String): SecretHash {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        return SecretHash(iterations, salt, derive(secret, salt, iterations))
    }

    suspend fun matches(secret: String, expected: SecretHash): Boolean =
        MessageDigest.isEqual(derive(secret, expected.salt, expected.iterations), expected.hash)

    /**
     * Primeiro bloco do PBKDF2 (RFC 8018), que com SHA-256 já tem os 32 bytes do hash. O resultado é o mesmo do
     * SecretKeyFactory, que no Android é feito em Java; o Mac usa código nativo e leva bem menos tempo.
     * Também para assim que é cancelado, em vez de segurar a próxima abertura do app.
     */
    private suspend fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray =
        withContext(dispatcher) {
            // O HMAC completa a chave com zeros, então um zero equivale à senha vazia, que SecretKeySpec recusa.
            val key = if (secret.isEmpty()) ByteArray(1) else secret.toByteArray()
            val mac = Mac.getInstance(ALGORITHM).apply { init(SecretKeySpec(key, ALGORITHM)) }
            key.fill(0)
            mac.update(salt)
            val block = mac.doFinal(FIRST_BLOCK)
            val result = block.copyOf()
            for (iteration in 1 until iterations) {
                if (iteration % CANCEL_CHECK == 0) ensureActive()
                mac.update(block)
                mac.doFinal(block, 0)
                for (i in result.indices) result[i] = result[i] xor block[i]
            }
            result
        }

    companion object {
        /** Recomendação da OWASP para PBKDF2-HMAC-SHA256. */
        const val DEFAULT_ITERATIONS = 600_000
        private const val SALT_BYTES = 16
        private const val ALGORITHM = "HmacSHA256"
        private const val CANCEL_CHECK = 1024
        private val FIRST_BLOCK = byteArrayOf(0, 0, 0, 1)
    }
}
