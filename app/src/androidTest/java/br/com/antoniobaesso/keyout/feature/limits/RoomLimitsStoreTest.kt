package br.com.antoniobaesso.keyout.feature.limits

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.antoniobaesso.keyout.feature.history.data.RoomUsageHistory
import br.com.antoniobaesso.keyout.feature.history.domain.AppUse
import br.com.antoniobaesso.keyout.feature.history.domain.DayUse
import br.com.antoniobaesso.keyout.feature.limits.data.AppNames
import br.com.antoniobaesso.keyout.feature.limits.data.LauncherAppNames
import br.com.antoniobaesso.keyout.feature.limits.data.LimitsDatabase
import br.com.antoniobaesso.keyout.feature.limits.data.RoomLimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import br.com.antoniobaesso.keyout.feature.limits.domain.SavedUsage
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Banco em memória: não toca nos limites reais do app. */
@RunWith(AndroidJUnit4::class)
class RoomLimitsStoreTest {
    private val installed = mutableMapOf<String, String>()
    private val names = object : AppNames {
        override suspend fun find(packages: Collection<String>) = installed.filterKeys { it in packages }
    }
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        LimitsDatabase::class.java,
    ).build()
    private val store = RoomLimitsStore(database.dao(), names)

    @After
    fun tearDown() = database.close()

    @Test
    fun gravaAlteraERemoveLimites() = runBlocking {
        store.setLimit("a", Limit(10))
        store.setLimit("a", Limit(20, Limit.WEEKDAYS))
        store.setLimit("b", Limit(5))
        store.setLimit("b", null)
        val perDay = Limit(mapOf(DayOfWeek.MONDAY to 120, DayOfWeek.SUNDAY to 30))
        store.setLimit("c", perDay)

        assertEquals(mapOf("a" to Limit(20, Limit.WEEKDAYS), "c" to perDay), store.limits())
    }

    /** Cria um arquivo como o da versão 3, com o esquema de app/schemas, e deixa o Room atualizar. */
    @Test
    fun atualizaOsLimitesDaVersao3() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "teste-migracao.db"
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
            VERSION_3.forEach(old::execSQL)
            old.execSQL("INSERT INTO AppLimit VALUES ('todos', 60, 127), ('uteis', 30, 31)")
            old.version = 3
        }
        val updated = Room.databaseBuilder(context, LimitsDatabase::class.java, name)
            .addMigrations(LimitsDatabase.PER_DAY).build()
        try {
            val limits = RoomLimitsStore(updated.dao(), names).limits()
            assertEquals(mapOf("todos" to Limit(60), "uteis" to Limit(30, Limit.WEEKDAYS)), limits)
        } finally {
            updated.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun tempoExtraSomaNoMesmoDia() = runBlocking {
        store.addExtra("2026-12-26", "a", 1000)
        store.addExtra("2026-12-26", "a", 500)
        store.addExtra("2026-12-27", "a", 7)

        assertEquals(mapOf("a" to 1500L), store.extraMs("2026-12-26"))

        store.setLimit("a", Limit(10))
        assertEquals(mapOf("a" to 1500L), store.extraMs("2026-12-26"))
        store.setLimit("a", Limit(20), dropExtraOn = "2026-12-26")
        assertEquals(emptyMap<String, Long>(), store.extraMs("2026-12-26"))
        assertEquals(mapOf("a" to 7L), store.extraMs("2026-12-27"))
        store.setLimit("a", null, dropExtraOn = "2026-12-27")
        assertEquals(emptyMap<String, Long>(), store.extraMs("2026-12-27"))
        assertEquals(emptyMap<String, Limit>(), store.limits())
    }

    @Test
    fun seOExtraNaoForApagadoOLimiteTambemNaoMuda() = runBlocking {
        store.setLimit("a", Limit(60))
        store.addExtra("2026-12-26", "a", 1000)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER falha BEFORE DELETE ON ExtraTime BEGIN SELECT RAISE(ABORT, 'falha'); END",
        )

        assertTrue(runCatching { store.setLimit("a", Limit(40), dropExtraOn = "2026-12-26") }.isFailure)
        assertEquals(mapOf("a" to Limit(60)), store.limits())
        assertEquals(mapOf("a" to 1000L), store.extraMs("2026-12-26"))
    }

    @Test
    fun usoSubstituiOValorDoDia() = runBlocking {
        store.saveUsage("2026-12-26", SavedUsage(mapOf("a" to 1000L, "b" to 1L), untilMs = 5))
        store.saveUsage("2026-12-26", SavedUsage(mapOf("a" to 3000L), untilMs = 9))

        assertEquals(SavedUsage(mapOf("a" to 3000L, "b" to 1L), untilMs = 9), store.usage("2026-12-26"))
        assertNull(store.usage("2026-12-27"))
    }

    @Test
    fun historicoMostraSoAppsComNomeEContinuaDepoisDeDesinstalar() = runBlocking {
        val history = RoomUsageHistory(database.dao())
        assertNull(history.firstDay().first())
        installed += mapOf("jogo" to "Jogo", "chrome" to "Chrome")
        store.saveUsage("2026-11-30", SavedUsage(mapOf("sistema" to 9L), untilMs = 1))
        store.saveUsage("2026-12-01", SavedUsage(mapOf("jogo" to 5L, "chrome" to 7L, "sistema" to 99L), untilMs = 1))
        store.saveUsage("2027-01-01", SavedUsage(mapOf("jogo" to 1L), untilMs = 1))
        installed.clear()
        store.saveUsage("2026-12-31", SavedUsage(mapOf("jogo" to 2L), untilMs = 1))

        val expected = mapOf(
            LocalDate.of(2026, 12, 1) to DayUse(listOf(AppUse("chrome", "Chrome", 7), AppUse("jogo", "Jogo", 5))),
            LocalDate.of(2026, 12, 31) to DayUse(listOf(AppUse("jogo", "Jogo", 2))),
        )
        assertEquals(expected, history.month(YearMonth.of(2026, 12)).first())
        assertEquals(LocalDate.of(2026, 12, 1), history.firstDay().first())
    }

    @Test
    fun nomesNaoIncluemOLauncherNemOKeyout() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = context.packageManager.resolveActivity(home, 0)!!.activityInfo.packageName

        val found = LauncherAppNames(context).find(listOf(context.packageName, launcher, "com.android.settings", "nao.existe"))

        assertEquals(setOf("com.android.settings"), found.keys)
    }

    private companion object {
        val VERSION_3 = listOf(
            "CREATE TABLE IF NOT EXISTS `AppLimit` (" +
                "`packageName` TEXT NOT NULL, `minutes` INTEGER NOT NULL, `days` INTEGER NOT NULL DEFAULT 127, PRIMARY KEY(`packageName`))",
            "CREATE TABLE IF NOT EXISTS `DailyUsage` (" +
                "`day` TEXT NOT NULL, `packageName` TEXT NOT NULL, `usedMs` INTEGER NOT NULL, PRIMARY KEY(`day`, `packageName`))",
            "CREATE TABLE IF NOT EXISTS `MeasuredDay` (" +
                "`day` TEXT NOT NULL, `untilMs` INTEGER NOT NULL, PRIMARY KEY(`day`))",
            "CREATE TABLE IF NOT EXISTS `ExtraTime` (" +
                "`day` TEXT NOT NULL, `packageName` TEXT NOT NULL, `extraMs` INTEGER NOT NULL, PRIMARY KEY(`day`, `packageName`))",
            "CREATE TABLE IF NOT EXISTS `KnownApp` (" +
                "`packageName` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`packageName`))",
        )
    }
}
