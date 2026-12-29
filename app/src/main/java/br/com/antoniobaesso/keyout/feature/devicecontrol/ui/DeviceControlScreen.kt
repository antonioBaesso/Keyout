package br.com.antoniobaesso.keyout.feature.devicecontrol.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppCard
import br.com.antoniobaesso.keyout.core.ui.AppIcon
import br.com.antoniobaesso.keyout.core.ui.CardTitle
import br.com.antoniobaesso.keyout.core.ui.HeroColors
import br.com.antoniobaesso.keyout.core.ui.LimitTints
import br.com.antoniobaesso.keyout.core.ui.PageTitle
import br.com.antoniobaesso.keyout.core.ui.SecretField
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.SoftChip
import br.com.antoniobaesso.keyout.core.ui.SoftOutlinedButton
import br.com.antoniobaesso.keyout.core.ui.SoftTextButton
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.core.ui.formatWait
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.AppFilter
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.filteredBy
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.matching

private const val SET_OWNER_COMMAND =
    "adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver"

/** Limites de tempo, que são outra funcionalidade, para filtrar e contar os apps. */
data class AppLimits(val limited: Set<String>, val blocked: Set<String>, val freeToday: Set<String>)

/**
 * Aba com os apps. As outras funcionalidades entram por aqui: [summary] recebe os totais da lista,
 * [notice] fica logo abaixo e, em cada app, [appStatus] diz a situação, [onOpenApp] atende ao toque no ícone ou no nome e [appControls] recebe o botão de
 * bloqueio manual.
 */
@Composable
fun DeviceAppsRoute(
    viewModel: DeviceControlViewModel,
    limits: AppLimits,
    summary: @Composable (limited: Int, suspended: Int) -> Unit,
    notice: @Composable () -> Unit,
    appStatus: @Composable (ControlledApp) -> Unit,
    onOpenApp: (ControlledApp) -> Unit,
    appControls: @Composable (app: ControlledApp, manualBlock: @Composable () -> Unit) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status = state.status
    when {
        status == null -> if (!state.working) Column(Modifier.padding(16.dp)) { StatusUnavailable(onRefresh) }
        status.mode == ControlMode.Off -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PageTitle(stringResource(R.string.apps_title), stringResource(R.string.apps_text))
            AppCard {
                Text(stringResource(R.string.apps_need_owner))
                SoftButton(onOpenSettings) { Text(stringResource(R.string.tab_settings)) }
            }
        }
        else -> AppList(status.apps, limits, summary, notice) { app ->
            val tint = when (app.packageName) {
                in limits.blocked -> LimitTints.exhausted
                in limits.freeToday -> null
                in limits.limited -> LimitTints.withinLimit
                else -> null
            }
            AppCard(tint = tint) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = stringResource(R.string.open_time)) { onOpenApp(app) },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.packageName, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium)
                        appStatus(app)
                    }
                }
                appControls(app) {
                    SoftOutlinedButton({ viewModel.setSuspended(app, !app.suspended) }, enabled = !state.working) {
                        Text(stringResource(if (app.suspended) R.string.unsuspend else R.string.suspend))
                    }
                }
            }
        }
    }
}

/** Os filtros ficam presos no topo ao rolar. A pesquisa flutua embaixo, sempre visível, e a lista passa por trás. */
@Composable
private fun AppList(
    apps: List<ControlledApp>,
    limits: AppLimits,
    summary: @Composable (limited: Int, suspended: Int) -> Unit,
    notice: @Composable () -> Unit,
    card: @Composable (ControlledApp) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.All) }
    val byFilter = remember(apps, limits) {
        AppFilter.entries.associateWith { apps.filteredBy(it, limits.limited, limits.blocked) }
    }
    val found = remember(byFilter, filter, query) { byFilter.getValue(filter).matching(query) }
    val list = rememberLazyListState()
    // Já começa com a altura normal: com zero, voltar ao fim da lista perderia a posição.
    var searchHeight by remember { mutableStateOf(SEARCH_HEIGHT) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(top = 16.dp, bottom = searchHeight),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "summary") {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PageTitle(stringResource(R.string.apps_title), stringResource(R.string.apps_text))
                    summary(byFilter.getValue(AppFilter.Limited).size, byFilter.getValue(AppFilter.Suspended).size)
                    notice()
                }
            }
            stickyHeader(key = "filters") {
                Column(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                        .padding(start = 16.dp, top = 8.dp, end = 16.dp),
                ) {
                    Filters(filter, byFilter.mapValues { it.value.size }) {
                        filter = it
                        if (list.firstVisibleItemIndex >= FILTERS_INDEX) list.requestScrollToItem(FILTERS_INDEX)
                    }
                }
            }
            if (found.isEmpty()) {
                item(key = "empty") {
                    Text(stringResource(R.string.no_apps_found), Modifier.padding(horizontal = 16.dp).animateItem())
                }
            }
            items(found, key = { it.packageName }) { app ->
                Box(Modifier.padding(horizontal = 16.dp).animateItem()) { card(app) }
            }
        }
        SearchField(
            query = query,
            onChange = {
                query = it
                // Volta ao começo do resultado.
                list.requestScrollToItem(FILTERS_INDEX)
            },
            modifier = Modifier.align(Alignment.BottomCenter)
                .onSizeChanged { searchHeight = with(density) { it.height.toDp() } }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private const val FILTERS_INDEX = 1
private val SEARCH_HEIGHT = 80.dp
private val SEARCH_SHAPE = RoundedCornerShape(28.dp)

@Composable
private fun Filters(selected: AppFilter, counts: Map<AppFilter, Int>, onSelect: (AppFilter) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppFilter.entries.forEach { filter ->
            val label = when (filter) {
                AppFilter.All -> R.string.filter_all
                AppFilter.Limited -> R.string.filter_limited
                AppFilter.Suspended -> R.string.filter_suspended
            }
            SoftChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(label, counts.getValue(filter))) },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    val focus = LocalFocusManager.current
    val name = stringResource(R.string.search_apps)
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().shadow(6.dp, SEARCH_SHAPE).semantics { contentDescription = name },
        placeholder = { Text(name) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton({ onChange("") }) {
                    Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        shape = SEARCH_SHAPE,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedBorderColor = HeroColors.action,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

/** Aba de configurações. [permissions] vem da funcionalidade de limites e [password], da de senha. */
@Composable
fun DeviceSettingsRoute(
    viewModel: DeviceControlViewModel,
    permissions: @Composable () -> Unit,
    password: @Composable () -> Unit,
    onRefresh: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status = state.status
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageTitle(stringResource(R.string.settings_title), stringResource(R.string.settings_text))
        when {
            // Mantém a saída de emergência acessível mesmo se a leitura do estado falhar.
            status == null -> if (!state.working) {
                StatusUnavailable(onRefresh)
                RemoveControl(enabled = true, viewModel::askRemoval)
            }
            status.mode == ControlMode.Off -> {
                BasicOffer(!state.working, viewModel::enableBasic)
                OwnerOffer(!state.working, onRefresh)
                password()
            }
            else -> {
                val basic = status.mode == ControlMode.Basic
                AppCard {
                    CardTitle(stringResource(R.string.permissions), R.drawable.ic_settings)
                    permissions()
                }
                AppCard {
                    CardTitle(stringResource(R.string.protection), R.drawable.ic_shield)
                    Text(stringResource(if (basic) R.string.basic_active else R.string.owner_active))
                    Text(stringResource(if (basic) R.string.basic_limits else R.string.uninstall_text))
                    if (!basic) Text(stringResource(R.string.owner_escapes))
                }
                if (basic) OwnerOffer(!state.working, onRefresh)
                password()
                RemoveControl(!state.working, viewModel::askRemoval, basic)
            }
        }
    }
}

/** Confirmação da saída de emergência e avisos. Ficam fora das abas para aparecer em qualquer uma. */
@Composable
fun DeviceControlDialogs(viewModel: DeviceControlViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.confirmingRemoval) {
        RemovalDialog(basic = state.status?.mode == ControlMode.Basic, enabled = !state.working, onConfirm = viewModel::confirmRemoval, onCancel = viewModel::cancelRemoval)
    }
    state.message?.let { MessageDialog(it, viewModel::dismissMessage) }
}

@Composable
private fun RemoveControl(enabled: Boolean, onAskRemoval: () -> Unit, basic: Boolean = false) {
    val action = stringResource(if (basic) R.string.turn_off_basic else R.string.remove_control)
    AppCard {
        CardTitle(action)
        Text(stringResource(if (basic) R.string.turn_off_basic_text else R.string.remove_control_text))
        SoftOutlinedButton(onAskRemoval, enabled = enabled) { Text(action) }
    }
}

@Composable
private fun StatusUnavailable(onRefresh: () -> Unit) {
    AppCard {
        CardTitle(stringResource(R.string.status_unavailable))
        SoftButton(onRefresh) { Text(stringResource(R.string.check_again)) }
    }
}

@Composable
private fun BasicOffer(enabled: Boolean, onEnable: () -> Unit) {
    AppCard {
        CardTitle(stringResource(R.string.basic_title), R.drawable.ic_shield)
        Text(stringResource(R.string.basic_text))
        Text(stringResource(R.string.basic_limits))
        SoftButton(onClick = onEnable, enabled = enabled) { Text(stringResource(R.string.basic_enable)) }
    }
}

@Composable
private fun OwnerOffer(enabled: Boolean, onRefresh: () -> Unit) {
    AppCard {
        CardTitle(stringResource(R.string.owner_title), R.drawable.ic_lock)
        Text(stringResource(R.string.owner_text))
        Text(stringResource(R.string.owner_escapes))
        SelectionContainer { Text(SET_OWNER_COMMAND, fontFamily = FontFamily.Monospace) }
        SoftButton(onClick = onRefresh, enabled = enabled) { Text(stringResource(R.string.check_again)) }
    }
}

@Composable
private fun RemovalDialog(basic: Boolean, enabled: Boolean, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    val password = remember { TextFieldState() }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(if (basic) R.string.turn_off_basic_title else R.string.remove_control_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (basic) R.string.turn_off_basic_text else R.string.remove_control_text))
                SecretField(password, stringResource(R.string.password))
            }
        },
        confirmButton = {
            SoftTextButton({ onConfirm(password.text.toString()) }, enabled = enabled && password.text.isNotEmpty()) {
                Text(stringResource(if (basic) R.string.turn_off_basic else R.string.remove_control))
            }
        },
        dismissButton = { SoftTextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MessageDialog(message: DeviceControlMessage, onDismiss: () -> Unit) {
    val text = when (message) {
        is DeviceControlMessage.Refused -> stringResource(R.string.message_refused, message.app)
        is DeviceControlMessage.ExitBlocked ->
            stringResource(R.string.message_exit_blocked, message.packages.map { appName(it) }.joinToString())
        DeviceControlMessage.ExitUninstallBlocked -> stringResource(R.string.message_exit_uninstall_blocked)
        DeviceControlMessage.WrongPassword -> stringResource(R.string.message_wrong_password)
        is DeviceControlMessage.Wait -> stringResource(R.string.message_wait, formatWait(message.remainingMs))
        DeviceControlMessage.Failed -> stringResource(R.string.message_failed)
        DeviceControlMessage.Removed -> stringResource(R.string.message_removed)
    }
    val removed = message == DeviceControlMessage.Removed
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = {
            SoftTextButton(
                onClick = {
                    onDismiss()
                    if (removed) context.askUninstall()
                },
            ) { Text(stringResource(if (removed) R.string.uninstall else R.string.ok)) }
        },
        dismissButton = if (removed) {
            { SoftTextButton(onDismiss) { Text(stringResource(R.string.not_now)) } }
        } else {
            null
        },
    )
}

/** Só funciona depois de remover o controle: o Android recusa desinstalar o Device Owner. */
private fun Context.askUninstall() = startActivity(Intent(Intent.ACTION_DELETE, "package:$packageName".toUri()))
