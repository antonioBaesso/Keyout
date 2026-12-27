package br.com.antoniobaesso.keyout.feature.limits.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.SoftOutlinedButton
import br.com.antoniobaesso.keyout.core.ui.Tag
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode

/** Situação das permissões que o monitoramento usa, com atalho para as telas do Android. */
@Composable
fun PermissionSettings(viewModel: LimitsViewModel, beforeSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(true) }
    val basic = state.status.mode == ControlMode.Basic
    LifecycleResumeEffect(context) {
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PermissionRow(
            title = stringResource(R.string.permission_usage),
            text = stringResource(if (basic) R.string.permission_usage_basic else R.string.permission_usage_text),
            granted = state.status.hasUsageAccess,
            onOpen = {
                beforeSettings()
                context.openUsageAccess()
            },
        )
        if (basic) {
            PermissionRow(
                title = stringResource(R.string.permission_overlay),
                text = stringResource(R.string.permission_overlay_text),
                granted = canCoverApps(),
                onOpen = {
                    beforeSettings()
                    context.openOverlayAccess()
                },
            )
        }
        PermissionRow(
            title = stringResource(R.string.permission_notifications),
            text = stringResource(R.string.permission_notifications_text),
            granted = notifications,
            onOpen = {
                beforeSettings()
                context.openNotificationSettings()
            },
        )
        Column {
            Text(stringResource(R.string.date_time), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    when {
                        basic -> R.string.date_time_basic
                        state.status.apps.isEmpty() -> R.string.date_time_free
                        else -> R.string.date_time_locked
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PermissionRow(title: String, text: String, granted: Boolean, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Tag(
                stringResource(if (granted) R.string.granted else R.string.not_granted),
                if (granted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                if (granted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        val action = stringResource(if (granted) R.string.open else R.string.allow)
        SoftOutlinedButton(onOpen) { Text(action, Modifier.semantics { contentDescription = "$action: $title" }) }
    }
}

/** Permissão de sobreposição, conferida a cada volta à tela. */
@Composable
internal fun canCoverApps(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(context) {
        allowed = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    return allowed
}

/** No Android 11 ou superior, esta tela mostra a lista de apps, e não direto o Keyout. */
internal fun Context.openOverlayAccess() =
    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))

internal fun Context.openUsageAccess() = startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)
