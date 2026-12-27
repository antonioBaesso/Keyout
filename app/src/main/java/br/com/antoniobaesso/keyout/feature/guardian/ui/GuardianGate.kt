package br.com.antoniobaesso.keyout.feature.guardian.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.AppCard
import br.com.antoniobaesso.keyout.core.ui.BrandBar
import br.com.antoniobaesso.keyout.core.ui.CardTitle
import br.com.antoniobaesso.keyout.core.ui.EnterAnimation
import br.com.antoniobaesso.keyout.core.ui.SecretField
import br.com.antoniobaesso.keyout.core.ui.SoftButton
import br.com.antoniobaesso.keyout.core.ui.SoftOutlinedButton
import br.com.antoniobaesso.keyout.core.ui.SoftTextButton
import br.com.antoniobaesso.keyout.core.ui.formatWait
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianAuth
import br.com.antoniobaesso.keyout.feature.guardian.domain.Secret

/** Só compõe [content] depois de a senha ser criada e informada. */
@Composable
fun GuardianGate(viewModel: GuardianViewModel, content: @Composable () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val screen = state.screen) {
        GuardianScreen.Unlocked -> content()
        GuardianScreen.Loading -> Form { CircularProgressIndicator() }
        GuardianScreen.Create -> CreateScreen(state, viewModel::create)
        is GuardianScreen.ShowCode -> CodeScreen(screen.code, state.working, viewModel::confirmCode)
        GuardianScreen.Locked -> LockedScreen(state, viewModel::unlock, viewModel::openRecovery)
        GuardianScreen.Recover -> RecoverScreen(state, viewModel::recover, viewModel::closeRecovery)
        GuardianScreen.ChangePassword ->
            ChangePasswordScreen(state, viewModel::changePassword, viewModel::closePasswordChange)
        GuardianScreen.PasswordChanged -> PasswordChangedScreen(viewModel::closePasswordChange)
        is GuardianScreen.Failed -> FailedScreen(screen.damaged, viewModel::load)
    }
}

@Composable
private fun CreateScreen(state: GuardianUiState, onCreate: (String, String) -> Unit) {
    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    Form {
        Title(stringResource(R.string.create_title))
        Text(stringResource(R.string.create_text, GuardianAuth.MIN_PASSWORD_LENGTH))
        SecretField(password, stringResource(R.string.password), !state.working)
        SecretField(confirmation, stringResource(R.string.password_repeat), !state.working)
        Feedback(state)
        SoftButton({ onCreate(password.text.toString(), confirmation.text.toString()) }, enabled = !state.working) {
            Text(stringResource(R.string.create_action))
        }
    }
}

@Composable
private fun CodeScreen(code: Secret, working: Boolean, onConfirm: () -> Unit) {
    // Se a tela apagasse, o app sairia do primeiro plano e este código seria descartado.
    Form(Modifier.keepScreenOn()) {
        Title(stringResource(R.string.code_title))
        Text(code.value, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
        Text(stringResource(R.string.code_text))
        SoftButton(onConfirm, enabled = !working) { Text(stringResource(R.string.code_action)) }
    }
}

@Composable
private fun LockedScreen(state: GuardianUiState, onUnlock: (String) -> Unit, onForgot: () -> Unit) {
    val password = remember { TextFieldState() }
    val enabled = !state.working && state.waitMs == 0L
    Form {
        Title(stringResource(R.string.locked_title))
        SecretField(password, stringResource(R.string.password), enabled)
        Feedback(state)
        SoftButton(
            onClick = {
                onUnlock(password.text.toString())
                password.clearText()
            },
            enabled = enabled && password.text.isNotEmpty(),
        ) { Text(stringResource(R.string.unlock)) }
        SoftTextButton(onForgot, enabled = !state.working) { Text(stringResource(R.string.forgot)) }
    }
}

@Composable
private fun RecoverScreen(state: GuardianUiState, onRecover: (String, String, String) -> Unit, onBack: () -> Unit) {
    val code = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    val enabled = !state.working && state.waitMs == 0L
    BackHandler(onBack = onBack)
    Form {
        Title(stringResource(R.string.recover_title))
        SecretField(code, stringResource(R.string.recovery_code), enabled, visible = true)
        SecretField(password, stringResource(R.string.new_password), enabled)
        SecretField(confirmation, stringResource(R.string.password_repeat), enabled)
        Feedback(state)
        SoftButton(
            onClick = { onRecover(code.text.toString(), password.text.toString(), confirmation.text.toString()) },
            enabled = enabled && code.text.isNotEmpty(),
        ) { Text(stringResource(R.string.recover_action)) }
        SoftTextButton(onBack, enabled = !state.working) { Text(stringResource(R.string.cancel)) }
    }
}

/** Cartão da aba Configurações. */
@Composable
fun PasswordCard(onChange: () -> Unit) {
    AppCard {
        CardTitle(stringResource(R.string.password), R.drawable.ic_lock)
        Text(stringResource(R.string.change_password_text))
        SoftOutlinedButton(onChange) { Text(stringResource(R.string.change_password)) }
    }
}

@Composable
private fun ChangePasswordScreen(state: GuardianUiState, onChange: (String, String, String) -> Unit, onBack: () -> Unit) {
    val current = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    val enabled = !state.working && state.waitMs == 0L
    BackHandler(onBack = onBack)
    Form {
        Title(stringResource(R.string.change_password))
        SecretField(current, stringResource(R.string.current_password), enabled)
        SecretField(password, stringResource(R.string.new_password), enabled)
        SecretField(confirmation, stringResource(R.string.password_repeat), enabled)
        Feedback(state)
        SoftButton(
            onClick = { onChange(current.text.toString(), password.text.toString(), confirmation.text.toString()) },
            enabled = enabled && current.text.isNotEmpty(),
        ) { Text(stringResource(R.string.change_password_action)) }
        SoftTextButton(onBack, enabled = !state.working) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun PasswordChangedScreen(onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    Form {
        Title(stringResource(R.string.password_changed))
        Text(stringResource(R.string.password_changed_text))
        SoftButton(onDone) { Text(stringResource(R.string.ok)) }
    }
}

@Composable
private fun FailedScreen(damaged: Boolean, onRetry: () -> Unit) {
    Form {
        Title(stringResource(if (damaged) R.string.guardian_damaged else R.string.guardian_failed))
        SoftButton(onRetry) { Text(stringResource(R.string.check_again)) }
    }
}

@Composable
private fun Form(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Scaffold(topBar = { BrandBar() }) { insets ->
        EnterAnimation(modifier.fillMaxSize().padding(insets).imePadding()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            ) { AppCard(Modifier.animateContentSize()) { content() } }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleLarge)

@Composable
private fun Feedback(state: GuardianUiState) {
    if (state.working) CircularProgressIndicator()
    val message = when {
        state.waitMs > 0 -> stringResource(R.string.wait, formatWait(state.waitMs))
        else -> when (state.error) {
            GuardianError.TooShort -> stringResource(R.string.error_too_short, GuardianAuth.MIN_PASSWORD_LENGTH)
            GuardianError.Mismatch -> stringResource(R.string.error_mismatch)
            GuardianError.WrongPassword -> stringResource(R.string.wrong_password)
            GuardianError.WrongCode -> stringResource(R.string.error_wrong_code)
            null -> return
        }
    }
    Text(message, color = MaterialTheme.colorScheme.error)
}
