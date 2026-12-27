package br.com.antoniobaesso.keyout.feature.history.data

import br.com.antoniobaesso.keyout.feature.history.domain.AppUse
import br.com.antoniobaesso.keyout.feature.history.domain.DayUse
import br.com.antoniobaesso.keyout.feature.history.domain.UsageHistory
import br.com.antoniobaesso.keyout.feature.limits.data.LimitsDao
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class RoomUsageHistory @Inject constructor(private val dao: LimitsDao) : UsageHistory {
    override fun today(): LocalDate = LocalDate.now()

    override fun firstDay() = dao.firstNamedDay().map { day -> day?.let(LocalDate::parse) }

    // As datas são gravadas no formato ISO, em que a ordem do texto é a ordem do tempo.
    override fun month(month: YearMonth) =
        dao.namedUsage(month.atDay(1).toString(), month.atEndOfMonth().toString()).map { rows ->
            rows.groupBy { LocalDate.parse(it.day) }
                .mapValues { (_, uses) -> DayUse(uses.map { AppUse(it.packageName, it.name, it.usedMs) }) }
        }
}
