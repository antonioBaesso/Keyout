package br.com.antoniobaesso.keyout.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.HeroColors
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.formatDuration

/** Resumo do dia no topo da aba de apps. */
@Composable
fun TodayCard(viewModel: HistoryViewModel, limited: Int, suspended: Int, onOpenHistory: () -> Unit) {
    val today by viewModel.todayUse.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(HeroColors.background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_clock), null, Modifier.size(18.dp), tint = HeroColors.mutedText)
                    Text(
                        stringResource(R.string.today_title),
                        color = HeroColors.mutedText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    when (val ms = today.ms) {
                        null -> stringResource(if (today.failed) R.string.today_unknown else R.string.today_loading)
                        0L -> stringResource(R.string.today_none)
                        else -> formatDuration(ms)
                    },
                    color = HeroColors.text,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            SoftButton(
                onOpenHistory,
                colors = ButtonDefaults.buttonColors(HeroColors.action, HeroColors.onAction),
                contentPadding = PaddingValues(start = 16.dp, end = 10.dp),
            ) {
                Text(stringResource(R.string.see_history))
                Icon(painterResource(R.drawable.ic_next), contentDescription = null, Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = HeroColors.text.copy(alpha = 0.25f))
        Text(
            pluralStringResource(R.plurals.limited_count, limited, limited) + "  ·  " +
                pluralStringResource(R.plurals.suspended_count, suspended, suspended),
            color = HeroColors.text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
