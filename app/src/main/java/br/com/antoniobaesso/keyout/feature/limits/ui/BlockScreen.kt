package br.com.antoniobaesso.keyout.feature.limits.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppIcon
import br.com.antoniobaesso.keyout.core.ui.EnterAnimation
import br.com.antoniobaesso.keyout.core.ui.MinutesPicker
import br.com.antoniobaesso.keyout.core.ui.SecretField
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.SoftOutlinedButton
import br.com.antoniobaesso.keyout.core.ui.appName
import br.com.antoniobaesso.keyout.core.ui.formatWait
import br.com.antoniobaesso.keyout.feature.limits.domain.Limit

private val EXTRA_OPTIONS = listOf(5, 15, 30, 60)
private val BIG_BUTTON = 64.dp

@Composable
fun BlockRoute(viewModel: BlockViewModel, onReleased: (String) -> Unit, onLeave: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val released = state.released
    LaunchedEffect(released) { if (released != null) onReleased(released) }
    BackHandler(onBack = onLeave)
    if (released == null) BlockScreen(state, viewModel::select, viewModel::grant, onLeave)
}

@Composable
private fun BlockScreen(
    state: BlockUiState,
    onSelect: (String) -> Unit,
    onGrant: (String, Int) -> Unit,
    onLeave: () -> Unit,
) {
    val selected = state.selected
    val password = remember(selected) { TextFieldState() }
    var minutes by rememberSaveable { mutableStateOf("15") }
    val chosen = minutes.toIntOrNull()?.takeIf { it in Limit.MINUTES }
    Scaffold { insets ->
        EnterAnimation(Modifier.fillMaxSize().padding(insets)) {
            Column(
                modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                    .animateContentSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                var onContinue: (() -> Unit)? = null
                when {
                    state.suspended != null -> {
                        Title(stringResource(R.string.suspended_title))
                        AppLine(state.suspended)
                        Text(stringResource(R.string.suspended_text))
                    }
                    state.blocked.isEmpty() -> if (!state.working) Title(stringResource(R.string.none_blocked))
                    !state.hasUsageAccess -> Title(stringResource(R.string.blocked_no_access))
                    selected == null -> {
                        Title(stringResource(R.string.choose_blocked))
                        state.blocked.forEach { AppLine(it, Modifier.clickable(role = Role.Button) { onSelect(it) }) }
                    }
                    else -> {
                        Title(stringResource(R.string.time_over))
                        AppLine(selected)
                        Text(stringResource(R.string.grant_text))
                        SecretField(password, stringResource(R.string.password), !state.working)
                        MinutesPicker(minutes, { minutes = it }, EXTRA_OPTIONS, !state.working)
                        onContinue = {
                            if (chosen != null) onGrant(password.text.toString(), chosen)
                            password.clearText()
                        }
                    }
                }
                Actions(state, onLeave, onContinue, canContinue = chosen != null && password.text.isNotEmpty())
            }
        }
    }
}

/** Os dois botões grandes, com o erro da última tentativa logo acima. Sem [onContinue], só há o de sair. */
@Composable
private fun Actions(state: BlockUiState, onLeave: () -> Unit, onContinue: (() -> Unit)?, canContinue: Boolean = false) {
    state.message?.let {
        Text(
            text(it),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SoftOutlinedButton(onLeave, Modifier.weight(1f).heightIn(min = BIG_BUTTON)) {
            Text(stringResource(R.string.leave), style = MaterialTheme.typography.titleMedium)
        }
        if (onContinue != null) {
            SoftButton(onContinue, Modifier.weight(1f).heightIn(min = BIG_BUTTON), enabled = canContinue && !state.working) {
                if (state.working) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                } else {
                    Text(stringResource(R.string.grant_action), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun AppLine(packageName: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName)
        Text(appName(packageName), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
private fun text(message: BlockMessage): String = when (message) {
    BlockMessage.WrongPassword -> stringResource(R.string.wrong_password)
    is BlockMessage.Wait -> stringResource(R.string.wait, formatWait(message.remainingMs))
    BlockMessage.NotPossible -> stringResource(R.string.grant_not_possible)
    BlockMessage.Failed -> stringResource(R.string.message_failed)
}
