package br.com.antoniobaesso.keyout.feature.history

import br.com.antoniobaesso.keyout.feature.history.domain.AppUse
import br.com.antoniobaesso.keyout.feature.history.domain.DayUse
import br.com.antoniobaesso.keyout.feature.history.domain.UsageHistory
import br.com.antoniobaesso.keyout.feature.history.ui.HistoryViewModel
import br.com.antoniobaesso.keyout.feature.history.ui.TodayUse
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeHistory : UsageHistory {
    val days = MutableStateFlow(emptyMap<LocalDate, DayUse>())
    var fails = false

    var now: LocalDate = LocalDate.of(2026, 12, 26)

    override fun today() = now

    override fun firstDay(): Flow<LocalDate?> = days.map { it.keys.minOrNull() }

    override fun month(month: YearMonth) = days.map { all ->
        check(!fails) { "banco" }
        all.filterKeys { YearMonth.from(it) == month }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val history = FakeHistory()
    private val viewModel by lazy { HistoryViewModel(history) }
    private val state get() = viewModel.state.value
    private val today = history.today()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun use(ms: Long) = DayUse(listOf(AppUse("chrome", "Chrome", ms)))

    /** Como a tela aberta: mantém o estado sendo coletado. */
    private fun TestScope.show() = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

    @Test
    fun `abre no dia de hoje e atualiza enquanto o uso cresce`() = runTest {
        history.days.value = mapOf(today to use(1000))
        assertTrue(state.loading)
        show()
        assertFalse(state.loading)
        assertEquals(today, state.selected)
        assertEquals(1000L, state.days[state.selected]!!.totalMs)

        history.days.value = mapOf(today to use(5000))
        assertEquals(5000L, state.days[state.selected]!!.totalMs)
    }

    @Test
    fun `navega so entre o primeiro mes com registro e o atual`() = runTest {
        history.days.value = mapOf(LocalDate.of(2026, 11, 3) to use(1000))
        show()
        viewModel.nextMonth()
        assertEquals(YearMonth.of(2026, 12), state.month)

        assertTrue(state.canGoBack)
        viewModel.previousMonth()
        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(LocalDate.of(2026, 11, 30), state.selected)
        viewModel.previousMonth()
        assertEquals(YearMonth.of(2026, 11), state.month)

        viewModel.nextMonth()
        assertEquals(today, state.selected)
    }

    @Test
    fun `escolhe um dia passado mas nao um futuro`() = runTest {
        show()
        viewModel.select(today.minusDays(3))
        assertEquals(today.minusDays(3), state.selected)
        viewModel.select(today.plusDays(1))
        assertEquals(today.minusDays(3), state.selected)
    }

    @Test
    fun `o total de hoje nao depende do dia escolhido`() = runTest {
        history.days.value = mapOf(today to use(1000), today.minusDays(1) to use(9000))
        show()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.todayUse.collect {} }
        viewModel.select(today.minusDays(1))
        assertEquals(1000L, viewModel.todayUse.value.ms)

        history.days.value = emptyMap()
        assertEquals(0L, viewModel.todayUse.value.ms)
    }

    @Test
    fun `falha ao ler o total de hoje nao vira zero`() = runTest {
        history.fails = true
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.todayUse.collect {} }
        assertEquals(TodayUse(failed = true), viewModel.todayUse.value)

        history.fails = false
        history.days.value = mapOf(today to use(1000))
        viewModel.retry()
        assertEquals(TodayUse(1000), viewModel.todayUse.value)
    }

    @Test
    fun `o total de hoje acompanha a virada do mes`() = runTest {
        history.days.value = mapOf(today to use(1000))
        assertEquals(TodayUse(), viewModel.todayUse.value) // carregando não é zero
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.todayUse.collect {} }
        assertEquals(1000L, viewModel.todayUse.value.ms)

        history.now = LocalDate.of(2027, 1, 1)
        history.days.value = mapOf(today to use(1000), history.now to use(50))
        assertEquals(50L, viewModel.todayUse.value.ms)
    }

    @Test
    fun `erro de leitura aparece e permite tentar de novo`() = runTest {
        history.fails = true
        history.days.value = mapOf(today to use(1000))
        show()
        assertTrue(state.failed)
        assertFalse(state.loading)

        history.fails = false
        viewModel.retry()
        assertFalse(state.failed)
        assertEquals(1000L, state.days[today]!!.totalMs)
    }
}
