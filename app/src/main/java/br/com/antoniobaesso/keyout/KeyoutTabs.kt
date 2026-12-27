package br.com.antoniobaesso.keyout

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.core.ui.BrandBar
import br.com.antoniobaesso.keyout.core.ui.EnterAnimation
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.AppLimits
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceAppsRoute
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlDialogs
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlViewModel
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceSettingsRoute
import br.com.antoniobaesso.keyout.feature.guardian.ui.PasswordCard
import br.com.antoniobaesso.keyout.feature.history.ui.HistoryRoute
import br.com.antoniobaesso.keyout.feature.history.ui.HistoryViewModel
import br.com.antoniobaesso.keyout.feature.history.ui.TodayCard
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitControls
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitEditor
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitSummary
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsNotice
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
    onChangePassword: () -> Unit,
) {
    val device: DeviceControlViewModel = hiltViewModel()
    val limits: LimitsViewModel = hiltViewModel()
    val history: HistoryViewModel = hiltViewModel()
    val times = limits.state.collectAsStateWithLifecycle().value.status
    val refresh = {
        device.refresh()
        limits.refresh()
        startMonitoring()
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }
    // Também quando a proteção é ligada nesta mesma tela.
    val mode = device.state.collectAsStateWithLifecycle().value.status?.mode
    LaunchedEffect(mode) {
        limits.refresh()
        startMonitoring()
    }
    val saved = rememberSaveableStateHolder()
    Scaffold(
        topBar = { BrandBar() },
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
            EnterAnimation(Modifier.fillMaxSize()) {
                // Aqui a saída pode ser animada: as abas são todas da área do responsável, que some inteira ao bloquear.
                AnimatedContent(tab, Modifier.fillMaxSize(), transitionSpec = { tabTransition() }, label = "aba") { shown ->
                    saved.SaveableStateProvider(shown) {
                        when (shown) {
                            KeyoutTab.Apps -> DeviceAppsRoute(
                                viewModel = device,
                                limits = AppLimits(times.apps.keys, times.blocked, times.freeToday),
                                summary = { limited, suspended ->
                                    TodayCard(history, limited, suspended) { onTab(KeyoutTab.Calendar) }
                                },
                                notice = { LimitsNotice(limits, beforeSettings) },
                                appStatus = { app -> LimitSummary(times.apps[app.packageName], app.suspended) },
                                onOpenApp = { app ->
                                    // Sem acesso ao uso, um limite novo bloquearia o app na hora.
                                    if (app.packageName in times.apps || times.hasUsageAccess) limits.edit(app.packageName)
                                },
                                appControls = { app, manualBlock ->
                                    LimitControls(app.packageName, limits, onChanged = device::refresh, manualBlock)
                                },
                                onRefresh = refresh,
                                onOpenSettings = { onTab(KeyoutTab.Settings) },
                            )
                            KeyoutTab.Calendar -> HistoryRoute(history)
                            KeyoutTab.Settings -> DeviceSettingsRoute(
                                viewModel = device,
                                permissions = { PermissionSettings(limits, beforeSettings) },
                                password = { PasswordCard(onChangePassword) },
                                onRefresh = refresh,
                            )
                        }
                    }
                }
            }
        }
    }
    LimitEditor(limits, onChanged = device::refresh)
    DeviceControlDialogs(device)
}

/** Desliza de leve para o lado da aba escolhida enquanto uma some e a outra aparece. */
private fun AnimatedContentTransitionScope<KeyoutTab>.tabTransition(): ContentTransform {
    val side = if (targetState > initialState) 1 else -1
    val enter = slideInHorizontally(tween(TAB_MS)) { side * it / 6 } + fadeIn(tween(TAB_MS))
    val exit = slideOutHorizontally(tween(TAB_MS)) { -side * it / 6 } + fadeOut(tween(TAB_MS / 2))
    return enter togetherWith exit
}

private const val TAB_MS = 300
