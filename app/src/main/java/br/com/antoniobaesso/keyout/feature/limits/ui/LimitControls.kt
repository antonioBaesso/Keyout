package br.com.antoniobaesso.keyout.feature.limits.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.MinutesPicker
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.feature.limits.domain.AppTime
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer

private val LIMIT_OPTIONS = listOf(15, 30, 60, 120)

/** Aviso de permissão, editor e atualização ao voltar. Fica no topo da lista de apps. */
@Composable
fun LimitsHeader(viewModel: LimitsViewModel, onChanged: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.status.active && !state.status.hasUsageAccess) UsageAccessNotice()
        if (state.failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
    }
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

/** Situação e botões de um app da lista. [manualBlock] só aparece sem limite: com limite, quem bloqueia é ele. */
@Composable
fun LimitControls(packageName: String, viewModel: LimitsViewModel, manualBlock: @Composable () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val app = state.status.apps[packageName]
    Column {
        Text(summary(app), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.edit(packageName) },
                // Sem acesso ao uso ainda é preciso poder remover um limite existente.
                enabled = !state.working && (app != null || state.status.hasUsageAccess),
            ) { Text(stringResource(if (app == null) R.string.set_limit else R.string.change_limit)) }
            if (app == null) manualBlock()
        }
    }
}

@Composable
private fun summary(app: AppTime?): String {
    if (app == null) return stringResource(R.string.no_limit)
    val used = (app.usedMs / 60_000).toInt()
    val allowed = (app.allowedMs / 60_000).toInt()
    return stringResource(if (app.blocked) R.string.limit_blocked else R.string.limit_used, used, allowed)
}

@Composable
private fun UsageAccessNotice() {
    val context = LocalContext.current
    Text(stringResource(R.string.usage_access_text))
    Button({ context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
        Text(stringResource(R.string.usage_access_action))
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
                    TextButton({ onSave(null) }, enabled = enabled) { Text(stringResource(R.string.remove_limit)) }
                }
                if (failed) Text(stringResource(R.string.message_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ onSave(chosen) }, enabled = enabled && chosen != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
