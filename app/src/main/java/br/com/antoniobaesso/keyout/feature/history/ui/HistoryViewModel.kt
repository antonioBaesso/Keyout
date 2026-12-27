package br.com.antoniobaesso.keyout.feature.history.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.antoniobaesso.keyout.feature.history.domain.DayUse
import br.com.antoniobaesso.keyout.feature.history.domain.UsageHistory
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update

data class HistoryUiState(
    val today: LocalDate,
    val month: YearMonth,
    val selected: LocalDate,
    val days: Map<LocalDate, DayUse> = emptyMap(),
    val canGoBack: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    val canGoForward: Boolean get() = month < YearMonth.from(today)
}

/** [ms] é null enquanto carrega ou se não foi possível ler. */
data class TodayUse(val ms: Long? = null, val failed: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(private val history: UsageHistory) : ViewModel() {
    /** [attempt] só serve para tentar de novo depois de um erro. */
    private data class Choice(val month: YearMonth, val selected: LocalDate, val attempt: Int = 0)

    private val choice = MutableStateFlow(history.today().let { Choice(YearMonth.from(it), it) })

    val state = choice.flatMapLatest { choice ->
        combine(history.month(choice.month), history.firstDay()) { days, first ->
            initial(choice).copy(
                days = days,
                canGoBack = first != null && YearMonth.from(first) < choice.month,
                loading = false,
            )
        }.catch { emit(initial(choice).copy(loading = false, failed = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), initial(choice.value))

    /** Uso total de hoje, qualquer que seja o dia escolhido. */
    val todayUse = choice.map { it.attempt }.distinctUntilChanged().flatMapLatest {
        totalOfToday().map { TodayUse(it) }.catch { emit(TodayUse(failed = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), TodayUse())

    /** Passa a ler o mês seguinte se ele começar com a tela aberta. */
    private fun totalOfToday() = flow {
        do {
            val month = YearMonth.from(history.today())
            emitAll(
                history.month(month)
                    .takeWhile { YearMonth.from(history.today()) == month }
                    .map { days -> days[history.today()]?.totalMs ?: 0L },
            )
        } while (YearMonth.from(history.today()) != month)
    }

    fun select(day: LocalDate) {
        if (day <= history.today()) choice.update { it.copy(month = YearMonth.from(day), selected = day) }
    }

    fun previousMonth() {
        if (state.value.canGoBack) goTo(choice.value.month.minusMonths(1))
    }

    fun nextMonth() {
        if (state.value.canGoForward) goTo(choice.value.month.plusMonths(1))
    }

    fun retry() = choice.update { it.copy(attempt = it.attempt + 1) }

    /** No mês atual escolhe hoje; nos outros, o último dia. */
    private fun goTo(month: YearMonth) =
        choice.update { it.copy(month = month, selected = minOf(month.atEndOfMonth(), history.today())) }

    private fun initial(choice: Choice) = HistoryUiState(history.today(), choice.month, choice.selected, loading = true)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
