package br.com.antoniobaesso.keyout.feature.limits

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.antoniobaesso.keyout.feature.limits.data.LimitsDatabase
import br.com.antoniobaesso.keyout.feature.limits.data.RoomLimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.SavedUsage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Banco em memória: não toca nos limites reais do app. */
@RunWith(AndroidJUnit4::class)
class RoomLimitsStoreTest {
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        LimitsDatabase::class.java,
    ).build()
    private val store = RoomLimitsStore(database.dao())

    @After
    fun tearDown() = database.close()

    @Test
    fun gravaAlteraERemoveLimites() = runBlocking {
        store.setLimit("a", 10)
        store.setLimit("a", 20)
        store.setLimit("b", 5)
        store.setLimit("b", null)

        assertEquals(mapOf("a" to 20), store.limits())
    }

    @Test
    fun tempoExtraSomaNoMesmoDia() = runBlocking {
        store.addExtra("2026-12-26", "a", 1000)
        store.addExtra("2026-12-26", "a", 500)
        store.addExtra("2026-12-27", "a", 7)

        assertEquals(mapOf("a" to 1500L), store.extraMs("2026-12-26"))
    }

    @Test
    fun usoSubstituiOValorDoDia() = runBlocking {
        store.saveUsage("2026-12-26", SavedUsage(mapOf("a" to 1000L, "b" to 1L), untilMs = 5))
        store.saveUsage("2026-12-26", SavedUsage(mapOf("a" to 3000L), untilMs = 9))

        assertEquals(SavedUsage(mapOf("a" to 3000L, "b" to 1L), untilMs = 9), store.usage("2026-12-26"))
        assertNull(store.usage("2026-12-27"))
    }
}
