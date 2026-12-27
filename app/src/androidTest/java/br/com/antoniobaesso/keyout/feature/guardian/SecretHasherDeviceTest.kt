package br.com.antoniobaesso.keyout.feature.guardian

import android.os.Bundle
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHash
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@RunWith(AndroidJUnit4::class)
class SecretHasherDeviceTest {
    /** Senhas criadas antes, com o SecretKeyFactory do Android, precisam continuar valendo. */
    @Test
    fun aceitaHashFeitoPelaPlataforma() = runBlocking {
        val salt = ByteArray(16) { it.toByte() }
        val iterations = SecretHasher.DEFAULT_ITERATIONS
        val status = Bundle()

        listOf("teste-123", "sênha-ção-€-🔑").forEach { secret ->
            var started = SystemClock.elapsedRealtime()
            val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, 256)
            val platform = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            status.putLong("platform_ms", SystemClock.elapsedRealtime() - started)

            started = SystemClock.elapsedRealtime()
            val matches = SecretHasher(iterations, Dispatchers.Default).matches(secret, SecretHash(iterations, salt, platform))
            status.putLong("keyout_ms", SystemClock.elapsedRealtime() - started)
            assertTrue(secret, matches)
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
    }
}
