package br.com.antoniobaesso.keyout.feature.devicecontrol.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppIcon
import br.com.antoniobaesso.keyout.core.ui.SecretField
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.core.ui.formatWait
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.matching

private const val SET_OWNER_COMMAND =
    "adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver"

/**
 * Aba com os apps. Os limites de uso são outra funcionalidade e entram por aqui: [header] acima da lista e
 * [appControls] em cada app, recebendo o botão de bloqueio manual.
 */
@Composable
fun DeviceAppsRoute(
    viewModel: DeviceControlViewModel,
    header: @Composable () -> Unit,
    appControls: @Composable (app: ControlledApp, manualBlock: @Composable () -> Unit) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status = state.status
    when {
        status == null -> if (!state.working) StatusUnavailable(onRefresh)
        !status.isDeviceOwner -> Section(stringResource(R.string.apps_need_owner), Modifier.padding(16.dp)) {
            Button(onOpenSettings) { Text(stringResource(R.string.tab_settings)) }
        }
        else -> SearchableApps(status.apps, header) { app ->
            appControls(app) {
                OutlinedButton({ viewModel.setSuspended(app, !app.suspended) }, enabled = !state.working) {
                    Text(stringResource(if (app.suspended) R.string.unsuspend else R.string.suspend))
                }
            }
        }
    }
}

/** A pesquisa e o [header] ficam fora da lista: continuam na tela ao rolar. */
@Composable
private fun SearchableApps(
    apps: List<ControlledApp>,
    header: @Composable () -> Unit,
    controls: @Composable (ControlledApp) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(apps, query) { apps.matching(query) }
    val list = rememberLazyListState()
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
            SearchField(query) {
                query = it
                list.requestScrollToItem(0)
            }
            header()
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (found.isEmpty()) item { Text(stringResource(R.string.no_apps_found), Modifier.animateItem()) }
            items(found, key = { it.packageName }) { app -> AppRow(app, Modifier.animateItem()) { controls(app) } }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton({ onChange("") }) {
                    Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

/** Aba de configurações. [permissions] vem da funcionalidade de limites. */
@Composable
fun DeviceSettingsRoute(viewModel: DeviceControlViewModel, permissions: @Composable () -> Unit, onRefresh: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status = state.status
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        when {
            // Mantém a saída de emergência acessível mesmo se a leitura do estado falhar.
            status == null -> if (!state.working) {
                StatusUnavailable(onRefresh)
                RemoveControl(enabled = true, viewModel::askRemoval)
            }
            !status.isDeviceOwner -> NotOwner(!state.working, onRefresh)
            else -> {
                Section(stringResource(R.string.permissions)) { permissions() }
                Section(stringResource(R.string.protection)) {
                    Text(stringResource(R.string.owner_active))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.block_uninstall), Modifier.weight(1f))
                        Switch(
                            checked = status.uninstallBlocked,
                            onCheckedChange = viewModel::setUninstallBlocked,
                            enabled = !state.working,
                        )
                    }
                }
                RemoveControl(!state.working, viewModel::askRemoval)
            }
        }
    }
}

/** Confirmação da saída de emergência e avisos. Ficam fora das abas para aparecer em qualquer uma. */
@Composable
fun DeviceControlDialogs(viewModel: DeviceControlViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.confirmingRemoval) {
        RemovalDialog(enabled = !state.working, onConfirm = viewModel::confirmRemoval, onCancel = viewModel::cancelRemoval)
    }
    state.message?.let { MessageDialog(it, viewModel::dismissMessage) }
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun RemoveControl(enabled: Boolean, onAskRemoval: () -> Unit) {
    Section(stringResource(R.string.remove_control)) {
        Text(stringResource(R.string.remove_control_text))
        OutlinedButton(onAskRemoval, enabled = enabled) { Text(stringResource(R.string.remove_control)) }
    }
}

@Composable
private fun StatusUnavailable(onRefresh: () -> Unit) {
    Section(stringResource(R.string.status_unavailable), Modifier.padding(16.dp)) {
        Button(onRefresh) { Text(stringResource(R.string.check_again)) }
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
private fun AppRow(app: ControlledApp, modifier: Modifier, controls: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
