package br.com.antoniobaesso.keyout.feature.guardian

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.antoniobaesso.keyout.feature.guardian.data.PreferencesGuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootTime
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecord
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecordDamagedException
import br.com.antoniobaesso.keyout.feature.guardian.domain.RetryState
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Usa um arquivo próprio: não toca na senha real do app. */
@RunWith(AndroidJUnit4::class)
class PreferencesGuardianStoreTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val file = File(context.dataDir, "shared_prefs/$NAME.xml")
    private val hasher = SecretHasher(SecretHasher.DEFAULT_ITERATIONS, Dispatchers.Default)
    private val store = PreferencesGuardianStore(context, NAME)

    @After
    fun tearDown() {
        context.deleteSharedPreferences(NAME)
    }

    @Test
    fun gravaELeORegistroInteiro() = runBlocking {
        assertNull(store.read())
        val started = SystemClock.elapsedRealtime()
        val password = hasher.hash("teste-123")
        val elapsed = SystemClock.elapsedRealtime() - started
        instrumentation.sendStatus(0, Bundle().apply { putLong("pbkdf2_ms", elapsed) })
        val retry = RetryState(6, 60_000, BootTime(123, 4))

        store.save(GuardianRecord(password, password, passwordRetry = retry))
        val read = store.read()!!

        assertTrue(read.password.sameAs(password))
        assertTrue(hasher.matches("teste-123", read.recovery))
        assertEquals(retry, read.passwordRetry)
        assertEquals(RetryState(), read.recoveryRetry)
        assertTrue(file.readText().contains("password_hash"))
        assertFalse(file.readText().contains("teste-123"))
    }

    @Test
    fun registroIncompletoEErro() {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putInt("password_iterations", 1).commit()

        assertThrows(GuardianRecordDamagedException::class.java) { runBlocking { store.read() } }
    }

    @Test
    fun arquivoDanificadoEErro() {
        file.parentFile!!.mkdirs()
        file.writeText("<map><int name=")

        assertThrows(GuardianRecordDamagedException::class.java) { runBlocking { store.read() } }
    }

    private companion object {
        const val NAME = "guardian_auth_test"
    }
}
