package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppCard
import br.com.antoniobaesso.keyout.core.ui.MinutesPicker
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.SoftTextButton
import br.com.antoniobaesso.keyout.core.ui.SoftTonalButton
import br.com.antoniobaesso.keyout.core.ui.UsageBar
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.feature.limits.domain.AppTime
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer

private val LIMIT_OPTIONS = listOf(15, 30, 60, 120)

/** Avisos sobre os limites, acima da lista de apps. */
@Composable
fun LimitsNotice(viewModel: LimitsViewModel, beforeSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.status.active && !state.status.hasUsageAccess) UsageAccessNotice(beforeSettings)
    if (state.failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
}

/** Editor do limite. Fica fora da lista, para não sumir com a rolagem. */
@Composable
fun LimitEditor(viewModel: LimitsViewModel, onChanged: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.editing?.let { packageName ->
        LimitDialog(
            packageName = packageName,
            current = state.status.apps[packageName]?.limitMinutes,
            enabled = !state.working,
            failed = state.failed,
            onSave = { viewModel.save(it, onChanged) },
            onCancel = viewModel::closeEditor,
        )
    }
}

/** Situação de um app em uma linha. */
@Composable
fun LimitSummary(app: AppTime?, suspended: Boolean) {
    Text(
        when {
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
    if (app != null) {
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
private fun UsageAccessNotice(beforeSettings: () -> Unit) {
    val context = LocalContext.current
    AppCard {
        Text(stringResource(R.string.usage_access_text))
        SoftButton(
            onClick = {
                beforeSettings()
                context.openUsageAccess()
            },
        ) { Text(stringResource(R.string.usage_access_action)) }
    }
}

@Composable
private fun LimitDialog(
    packageName: String,
    current: Int?,
    enabled: Boolean,
    failed: Boolean,
    onSave: (Int?) -> Unit,
    onCancel: () -> Unit,
) {
    var minutes by rememberSaveable(packageName) { mutableStateOf(current?.toString().orEmpty()) }
    val chosen = minutes.toIntOrNull()?.takeIf { it in LimitEnforcer.MINUTES }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.limit_title, appName(packageName))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.limit_text))
                MinutesPicker(minutes, { minutes = it }, LIMIT_OPTIONS, enabled)
                if (current != null) {
                    SoftTextButton({ onSave(null) }, enabled = enabled) { Text(stringResource(R.string.remove_limit)) }
                }
                if (failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            SoftTextButton({ onSave(chosen) }, enabled = enabled && chosen != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { SoftTextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
