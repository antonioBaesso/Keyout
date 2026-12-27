package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.SoftChip
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Dias em que o limite vale: atalhos e um chip por dia. */
@Composable
fun DaysPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, enabled: Boolean) {
    val locale = LocalLocale.current.platformLocale
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.limit_days), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Limit.EVERY_DAY to R.string.days_every,
                Limit.WEEKDAYS to R.string.days_weekdays,
                Limit.WEEKEND to R.string.days_weekend,
            ).forEach { (preset, name) ->
                SoftChip(days == preset, { onChange(preset) }, { Text(stringResource(name)) }, enabled = enabled)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                SoftChip(
                    selected = day in days,
                    onClick = { onChange(if (day in days) days - day else days + day) },
                    label = { Text(day.shortName(locale)) },
                    enabled = enabled,
                )
            }
        }
        Text(
            stringResource(if (days.isEmpty()) R.string.limit_days_none else R.string.limit_days_text),
            style = MaterialTheme.typography.bodySmall,
            color = if (days.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun daysLabel(days: Set<DayOfWeek>): String = when (days) {
    Limit.EVERY_DAY -> stringResource(R.string.days_every)
    Limit.WEEKDAYS -> stringResource(R.string.days_weekdays)
    Limit.WEEKEND -> stringResource(R.string.days_weekend)
    else -> {
        val locale = LocalLocale.current.platformLocale
        days.sorted().joinToString { it.shortName(locale) }
    }
}

private fun DayOfWeek.shortName(locale: Locale) =
    getDisplayName(TextStyle.SHORT_STANDALONE, locale).removeSuffix(".").replaceFirstChar { it.titlecase(locale) }
