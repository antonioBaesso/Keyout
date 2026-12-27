package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppCard
import br.com.antoniobaesso.keyout.core.ui.MinutesPicker
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.SoftOutlinedButton
import br.com.antoniobaesso.keyout.core.ui.SoftTextButton
import br.com.antoniobaesso.keyout.core.ui.SoftTonalButton
import br.com.antoniobaesso.keyout.core.ui.UsageBar
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.limits.domain.AppTime
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit

private val LIMIT_OPTIONS = listOf(15, 30, 60, 120, 180)

/** Avisos sobre os limites, acima da lista de apps. */
@Composable
fun LimitsNotice(viewModel: LimitsViewModel, beforeSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val basic = state.status.mode == ControlMode.Basic
    if (state.status.active && !state.status.hasUsageAccess) {
        AccessNotice(
            if (basic) R.string.usage_access_basic else R.string.usage_access_text,
            R.string.usage_access_action,
            beforeSettings,
            context::openUsageAccess,
        )
    }
    if (basic && !canCoverApps()) {
        AccessNotice(R.string.overlay_text, R.string.overlay_action, beforeSettings, context::openOverlayAccess)
    }
    if (state.failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
}

/** Editor do limite. Fica fora da lista, para não sumir com a rolagem. */
@Composable
fun LimitEditor(viewModel: LimitsViewModel, onChanged: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.editing?.let { packageName ->
        LimitDialog(
            packageName = packageName,
            draft = state.draft,
            onDraft = viewModel::changeDraft,
            hasLimit = packageName in state.status.apps,
            enabled = !state.working,
            failed = state.failed,
            onSave = { viewModel.save(it, onChanged) },
            onCancel = viewModel::closeEditor,
        )
    }
}

/** Situação de um app hoje e, se o limite não vale todos os dias, quando ele vale. */
@Composable
fun LimitSummary(app: AppTime?, suspended: Boolean) {
    Text(
        when {
            app?.freeToday == true -> stringResource(R.string.limit_free_today)
            app != null -> stringResource(
                if (app.blocked) R.string.limit_blocked else R.string.limit_used,
                (app.usedMs / 60_000).toInt(),
                (app.allowedMs / 60_000).toInt(),
            )
            suspended -> stringResource(R.string.suspended_by_hand)
            else -> stringResource(R.string.no_limit)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (app?.blocked == true || (app == null && suspended)) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    val extraMinutes = if (app == null || app.freeToday) 0 else (app.extraMs / 60_000).toInt()
    if (extraMinutes > 0) {
        Text(
            pluralStringResource(R.plurals.limit_extra, extraMinutes, extraMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val times = app?.limit?.groups().orEmpty()
    if (times.size > 1 || times.any { (_, days) -> days != Limit.EVERY_DAY }) {
        times.forEach { (minutes, days) ->
            Text(
                stringResource(R.string.limit_schedule, daysLabel(days), minutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Progresso e botões de um app. [manualBlock] só aparece sem limite: com limite, quem bloqueia é ele. */
@Composable
fun LimitControls(
    packageName: String,
    viewModel: LimitsViewModel,
    onChanged: () -> Unit,
    manualBlock: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val app = state.status.apps[packageName]
    if (app != null && !app.freeToday) {
        UsageBar(
            app.usedMs,
            app.allowedMs,
            color = if (app.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton(
            onClick = { viewModel.edit(packageName) },
            // Sem acesso ao uso ainda é preciso poder remover um limite existente.
            enabled = !state.working && (app != null || state.status.hasUsageAccess),
        ) { Text(stringResource(if (app == null) R.string.set_limit else R.string.change_limit)) }
        if (app == null) {
            manualBlock()
        } else {
            SoftTonalButton(
                onClick = { viewModel.remove(packageName, onChanged) },
                enabled = !state.working,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) { Text(stringResource(R.string.remove_limit)) }
        }
    }
}

@Composable
private fun AccessNotice(@StringRes text: Int, @StringRes action: Int, beforeSettings: () -> Unit, onOpen: () -> Unit) {
    AppCard {
        Text(stringResource(text))
        SoftButton(
            onClick = {
                beforeSettings()
                onOpen()
            },
        ) { Text(stringResource(action)) }
    }
}

@Composable
private fun LimitDialog(
    packageName: String,
    draft: LimitDraft,
    onDraft: (LimitDraft) -> Unit,
    hasLimit: Boolean,
    enabled: Boolean,
    failed: Boolean,
    onSave: (Limit?) -> Unit,
    onCancel: () -> Unit,
) {
    val limit = draft.toLimit()
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.limit_title, appName(packageName))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.limit_text))
                draft.times.forEachIndexed { index, time ->
                    if (index == draft.open) {
                        MinutesPicker(time.minutes, { onDraft(draft.withMinutes(it)) }, LIMIT_OPTIONS, enabled)
                        DaysPicker(time.days, { onDraft(draft.withDays(it)) }, enabled)
                        if (draft.times.size > 1) {
                            SoftTextButton({ onDraft(draft.remove(index)) }, enabled = enabled) {
                                Text(stringResource(R.string.remove_time))
                            }
                        }
                    } else {
                        ClosedTime(time, enabled) { onDraft(draft.edit(index)) }
                    }
                }
                Text(
                    if (draft.freeDays.isEmpty()) {
                        stringResource(R.string.limit_no_free_days)
                    } else {
                        stringResource(R.string.limit_free_days, daysLabel(draft.freeDays))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (draft.times.size < Limit.EVERY_DAY.size) {
                    SoftOutlinedButton({ onDraft(draft.add()) }, enabled = enabled) {
                        Text(stringResource(R.string.add_time))
                    }
                }
                if (hasLimit) {
                    SoftTextButton({ onSave(null) }, enabled = enabled) { Text(stringResource(R.string.remove_limit)) }
                }
                if (failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            SoftTextButton(
                onClick = { limit?.let(onSave) },
                enabled = enabled && limit != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { SoftTextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Um tempo que não está sendo editado, em uma linha. */
@Composable
private fun ClosedTime(time: DraftTime, enabled: Boolean, onEdit: () -> Unit) {
    val incomplete = time.validMinutes == null || time.days.isEmpty()
    val text = when {
        time.validMinutes == null -> stringResource(R.string.limit_minutes_missing)
        time.days.isEmpty() -> stringResource(R.string.limit_without_days, time.minutes)
        else -> stringResource(R.string.limit_schedule, daysLabel(time.days), checkNotNull(time.validMinutes))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (incomplete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        SoftTextButton(onEdit, enabled = enabled) { Text(stringResource(R.string.edit_time)) }
    }
}
