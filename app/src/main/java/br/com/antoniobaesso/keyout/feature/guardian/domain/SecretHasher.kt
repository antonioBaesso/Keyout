package br.com.antoniobaesso.keyout.feature.guardian.domain

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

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

    private suspend fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray =
        withContext(dispatcher) {
            val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, HASH_BITS)
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

    companion object {
        /** Recomendação da OWASP para PBKDF2-HMAC-SHA256. */
        const val DEFAULT_ITERATIONS = 600_000
        private const val SALT_BYTES = 16
        private const val HASH_BITS = 256
    }
}
