package br.com.antoniobaesso.keyout.feature.history.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppIcon
import br.com.antoniobaesso.keyout.feature.history.domain.AppUse
import br.com.antoniobaesso.keyout.feature.history.domain.DayUse
import br.com.antoniobaesso.keyout.feature.history.domain.weeksOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HistoryRoute(viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryScreen(state, viewModel::select, viewModel::previousMonth, viewModel::nextMonth, viewModel::retry)
}

@Composable
private fun HistoryScreen(
    state: HistoryUiState,
    onSelect: (LocalDate) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val day = state.days[state.selected]
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MonthBar(state, locale, onPrevious, onNext) }
        item { MonthGrid(state, locale, onSelect) }
        if (state.failed) {
            item {
                Text(stringResource(R.string.history_failed), color = MaterialTheme.colorScheme.error)
                Button(onRetry) { Text(stringResource(R.string.check_again)) }
            }
        } else if (!state.loading) {
            item { MonthChart(state, onSelect) }
            item { DayHeader(state.selected, day, locale) }
            val longest = day?.apps.orEmpty().maxOfOrNull { it.usedMs } ?: 0
            items(day?.apps.orEmpty(), key = { it.packageName }) { app ->
                AppUseRow(app, longest, Modifier.animateItem())
            }
        }
    }
}

/** Uma barra por dia. Leitores de tela já têm os mesmos valores no calendário, então o gráfico é só visual. */
@Composable
private fun MonthChart(state: HistoryUiState, onSelect: (LocalDate) -> Unit) {
    val highest = state.days.values.maxOfOrNull { it.totalMs } ?: return
    val days = (1..state.month.lengthOfMonth()).map(state.month::atDay)
    Column(Modifier.clearAndSetSemantics { }) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.chart_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.chart_highest, duration(highest)), style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { date ->
                DayBar(
                    ms = state.days[date]?.totalMs ?: 0,
                    highest = highest,
                    selected = date == state.selected,
                    modifier = Modifier.weight(1f).clickable(enabled = date <= state.today) { onSelect(date) },
                )
            }
        }
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { date ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Uma marca por semana: os números de todos os dias não cabem.
                    if (date.dayOfMonth % 7 == 1) {
                        Text(
                            date.dayOfMonth.toString(),
                            Modifier.wrapContentWidth(unbounded = true),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

/** Separada do gráfico para a animação de uma barra não recompor as outras nem os textos. */
@Composable
private fun DayBar(ms: Long, highest: Long, selected: Boolean, modifier: Modifier) {
    val color by animateColorAsState(barColor(selected), label = "cor do dia")
    val height = barFraction(ms, highest)
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.widthIn(max = 24.dp).fillMaxWidth().fillMaxHeight(height).background(color, COLUMN_SHAPE))
    }
}

@Composable
private fun AppUseRow(app: AppUse, longest: Long, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName, 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(app.name, Modifier.weight(1f))
                Text(duration(app.usedMs), style = MaterialTheme.typography.titleSmall)
            }
            Box(Modifier.fillMaxWidth(barFraction(app.usedMs, longest)).height(8.dp).background(barColor(true), BAR_SHAPE))
        }
    }
}

private val COLUMN_SHAPE = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
private val BAR_SHAPE = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)

@Composable
private fun barColor(selected: Boolean): Color =
    MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 1f else 0.5f)

/** Tamanho da barra em relação à maior, crescendo a partir de zero. Uso pequeno continua visível. */
@Composable
private fun barFraction(ms: Long, highest: Long): Float {
    val target = if (ms <= 0 || highest <= 0) 0f else (ms.toFloat() / highest).coerceAtLeast(0.02f)
    var shown by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(target) { shown = target }
    val fraction by animateFloatAsState(shown, label = "barra")
    return fraction
}

@Composable
private fun MonthBar(state: HistoryUiState, locale: Locale, onPrevious: () -> Unit, onNext: () -> Unit) {
    // LLLL é o nome do mês sozinho, sem a flexão usada dentro de uma data.
    val title = DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(state.month)
        .replaceFirstChar { it.titlecase(locale) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onPrevious, enabled = state.canGoBack) {
            Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.previous_month))
        }
        Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        IconButton(onNext, enabled = state.canGoForward) {
            Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next_month))
        }
    }
}

@Composable
private fun MonthGrid(state: HistoryUiState, locale: Locale, onSelect: (LocalDate) -> Unit) {
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Cada dia já é lido com a data completa.
        Row(Modifier.clearAndSetSemantics { }) {
            repeat(7) {
                Text(
                    firstDay.plus(it.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        weeksOf(state.month, firstDay).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCell(date, state, locale, Modifier.weight(1f)) { onSelect(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, state: HistoryUiState, locale: Locale, modifier: Modifier, onClick: () -> Unit) {
    val use = state.days[date]
    val selected = date == state.selected
    val future = date > state.today
    val description = fullDate(date, locale) + ", " +
        (use?.let { duration(it.totalMs) } ?: stringResource(R.string.no_usage))
    val shape = RoundedCornerShape(12.dp)
    val color by animateColorAsState(
        when {
            selected -> MaterialTheme.colorScheme.primary
            use != null -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        label = "dia",
    )
    Surface(
        modifier = modifier
            .alpha(if (future) 0.4f else 1f)
            .clip(shape)
            .selectable(selected, enabled = !future, onClick = onClick)
            .semantics { contentDescription = description },
        shape = shape,
        color = color,
        // O Surface só deduz a cor do texto de cores exatas do tema, não das intermediárias da animação.
        contentColor = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            use != null -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
    ) {
        Column(
            Modifier.heightIn(min = 52.dp).padding(vertical = 6.dp).clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyLarge)
            if (use != null) Text(shortDuration(use.totalMs), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, use: DayUse?, locale: Locale) {
    Column {
        Text(fullDate(date, locale), style = MaterialTheme.typography.titleMedium)
        Text(
            if (use == null) {
                stringResource(R.string.no_usage)
            } else {
                stringResource(R.string.day_total, duration(use.totalMs))
            },
        )
    }
}

private fun fullDate(date: LocalDate, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)

@Composable
private fun duration(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return when {
        minutes == 0 -> stringResource(R.string.duration_less)
        minutes < 60 -> stringResource(R.string.minutes_short, minutes)
        else -> stringResource(R.string.duration_hours, minutes / 60, minutes % 60)
    }
}

/** Cabe na célula do calendário. */
@Composable
private fun shortDuration(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return if (minutes < 60) {
        stringResource(R.string.cell_minutes, minutes.coerceAtLeast(1))
    } else {
        stringResource(R.string.cell_hours, minutes / 60, minutes % 60)
    }
}
