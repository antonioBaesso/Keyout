package br.com.antoniobaesso.keyout.feature.devicecontrol.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppIcon
import br.com.antoniobaesso.keyout.core.ui.SecretField
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.core.ui.formatWait
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceControlStatus

private const val SET_OWNER_COMMAND =
    "adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver"

/**
 * Os limites de uso são outra funcionalidade e entram por aqui: [header] acima da lista, recebendo a função
 * que a atualiza, e [appControls] em cada app, recebendo o botão de bloqueio manual.
 */
@Composable
fun DeviceControlRoute(
    header: @Composable (onChanged: () -> Unit) -> Unit,
    appControls: @Composable (app: ControlledApp, manualBlock: @Composable () -> Unit) -> Unit,
    onRefresh: () -> Unit,
    viewModel: DeviceControlViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    DeviceControlScreen(
        state = state,
        onRefresh = {
            viewModel.refresh()
            onRefresh()
        },
        header = { header(viewModel::refresh) },
        appControls = appControls,
        onSetSuspended = viewModel::setSuspended,
        onSetUninstallBlocked = viewModel::setUninstallBlocked,
        onAskRemoval = viewModel::askRemoval,
    )
    if (state.confirmingRemoval) {
        RemovalDialog(enabled = !state.working, onConfirm = viewModel::confirmRemoval, onCancel = viewModel::cancelRemoval)
    }
    state.message?.let { MessageDialog(it, viewModel::dismissMessage) }
}

@Composable
private fun DeviceControlScreen(
    state: DeviceControlUiState,
    onRefresh: () -> Unit,
    header: @Composable () -> Unit,
    appControls: @Composable (ControlledApp, @Composable () -> Unit) -> Unit,
    onSetSuspended: (ControlledApp, Boolean) -> Unit,
    onSetUninstallBlocked: (Boolean) -> Unit,
    onAskRemoval: () -> Unit,
) {
    Scaffold { insets ->
        val status = state.status
        if (status == null) {
            if (!state.working) StatusUnavailable(Modifier.padding(insets), onRefresh, onAskRemoval)
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                if (status.isDeviceOwner) {
                    OwnerControls(status, !state.working, onSetUninstallBlocked, onAskRemoval)
                } else {
                    NotOwner(!state.working, onRefresh)
                }
            }
            if (status.isDeviceOwner) item { header() }
            items(status.apps, key = { it.packageName }) { app ->
                AppRow(app) {
                    appControls(app) {
                        OutlinedButton({ onSetSuspended(app, !app.suspended) }, enabled = !state.working) {
                            Text(stringResource(if (app.suspended) R.string.unsuspend else R.string.suspend))
                        }
                    }
                }
            }
        }
    }
}

/** Mantém a saída de emergência acessível mesmo se a leitura do estado falhar. */
@Composable
private fun StatusUnavailable(modifier: Modifier, onRefresh: () -> Unit, onAskRemoval: () -> Unit) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.status_unavailable), style = MaterialTheme.typography.titleMedium)
        Button(onClick = onRefresh) { Text(stringResource(R.string.check_again)) }
        OutlinedButton(onClick = onAskRemoval) { Text(stringResource(R.string.remove_control)) }
    }
}

@Composable
private fun NotOwner(enabled: Boolean, onRefresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.owner_inactive), style = MaterialTheme.typography.titleMedium)
        SelectionContainer { Text(SET_OWNER_COMMAND, fontFamily = FontFamily.Monospace) }
        Button(onClick = onRefresh, enabled = enabled) { Text(stringResource(R.string.check_again)) }
    }
}

@Composable
private fun OwnerControls(
    status: DeviceControlStatus,
    enabled: Boolean,
    onSetUninstallBlocked: (Boolean) -> Unit,
    onAskRemoval: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.owner_active), style = MaterialTheme.typography.titleMedium)
        Button(onClick = onAskRemoval, enabled = enabled) { Text(stringResource(R.string.remove_control)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.block_uninstall), Modifier.weight(1f))
            Switch(checked = status.uninstallBlocked, onCheckedChange = onSetUninstallBlocked, enabled = enabled)
        }
    }
}

@Composable
private fun AppRow(app: ControlledApp, controls: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppIcon(app.packageName)
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium)
            controls()
        }
    }
}

@Composable
private fun RemovalDialog(enabled: Boolean, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    val password = remember { TextFieldState() }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.remove_control_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.remove_control_text))
                SecretField(password, stringResource(R.string.password))
            }
        },
        confirmButton = {
            TextButton({ onConfirm(password.text.toString()) }, enabled = enabled && password.text.isNotEmpty()) {
                Text(stringResource(R.string.remove_control))
            }
        },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MessageDialog(message: DeviceControlMessage, onDismiss: () -> Unit) {
    val text = when (message) {
        is DeviceControlMessage.Refused -> stringResource(R.string.message_refused, message.app)
        is DeviceControlMessage.ExitBlocked ->
            stringResource(R.string.message_exit_blocked, message.packages.map { appName(it) }.joinToString())
        DeviceControlMessage.ExitUninstallBlocked -> stringResource(R.string.message_exit_uninstall_blocked)
        DeviceControlMessage.UninstallNotConfirmed -> stringResource(R.string.message_uninstall_not_confirmed)
        DeviceControlMessage.WrongPassword -> stringResource(R.string.message_wrong_password)
        is DeviceControlMessage.Wait -> stringResource(R.string.message_wait, formatWait(message.remainingMs))
        DeviceControlMessage.Failed -> stringResource(R.string.message_failed)
        DeviceControlMessage.Removed -> stringResource(R.string.message_removed)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
