package br.com.antoniobaesso.keyout

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import br.com.antoniobaesso.keyout.core.ui.EnterAnimation
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceAppsRoute
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlDialogs
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlViewModel
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceSettingsRoute
import br.com.antoniobaesso.keyout.feature.history.ui.HistoryRoute
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitControls
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsHeader
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsViewModel
import br.com.antoniobaesso.keyout.feature.limits.ui.PermissionSettings

enum class KeyoutTab(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    Apps(R.string.tab_apps, R.drawable.ic_apps),
    Calendar(R.string.tab_calendar, R.drawable.ic_calendar),
    Settings(R.string.tab_settings, R.drawable.ic_settings),
}

/**
 * Área do responsável. [startMonitoring] é chamado ao conferir o estado, caso o controle tenha sido ativado, e
 * [beforeSettings] logo antes de abrir uma tela de configurações do Android.
 */
@Composable
fun KeyoutTabs(
    tab: KeyoutTab,
    onTab: (KeyoutTab) -> Unit,
    startMonitoring: () -> Unit,
    beforeSettings: () -> Unit,
) {
    val device: DeviceControlViewModel = hiltViewModel()
    val limits: LimitsViewModel = hiltViewModel()
    val refresh = {
        device.refresh()
        limits.refresh()
        startMonitoring()
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }
    val saved = rememberSaveableStateHolder()
    Scaffold(
        bottomBar = {
            NavigationBar {
                KeyoutTab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab,
                        onClick = { onTab(it) },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(stringResource(it.title)) },
                    )
                }
            }
        },
    ) { insets ->
        Box(Modifier.padding(insets).consumeWindowInsets(insets)) {
            saved.SaveableStateProvider(tab) {
                EnterAnimation(Modifier.fillMaxSize()) {
                    when (tab) {
                        KeyoutTab.Apps -> DeviceAppsRoute(
                            viewModel = device,
                            header = { LimitsHeader(limits, beforeSettings, onChanged = device::refresh) },
                            appControls = { app, manualBlock -> LimitControls(app.packageName, limits, manualBlock) },
                            onRefresh = refresh,
                            onOpenSettings = { onTab(KeyoutTab.Settings) },
                        )
                        KeyoutTab.Calendar -> HistoryRoute()
                        KeyoutTab.Settings -> DeviceSettingsRoute(
                            viewModel = device,
                            permissions = { PermissionSettings(limits, beforeSettings) },
                            onRefresh = refresh,
                        )
                    }
                }
            }
        }
    }
    DeviceControlDialogs(device)
}
